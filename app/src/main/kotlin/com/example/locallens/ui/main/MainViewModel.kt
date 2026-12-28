package com.example.locallens.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.locallens.IndexProgress
import com.example.locallens.data.PhotoRecord
import com.example.locallens.graph
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.locallens.index.IndexScheduler
import com.example.locallens.ml.ModelDownloadWorker
import com.example.locallens.search.SearchEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ModelState {
  data object Missing : ModelState

  data class Downloading(val fraction: Float?) : ModelState

  data class Failed(val message: String) : ModelState

  data object Ready : ModelState
}

data class TextSearchControl(val enabled: Boolean, val changing: Boolean = false, val notice: String? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val graph = application.graph

  private val _model = MutableStateFlow<ModelState>(if (graph.models.isReady()) ModelState.Ready else ModelState.Missing)
  val model: StateFlow<ModelState> = _model

  private val _search = MutableStateFlow(SearchState())
  val search: StateFlow<SearchState> = _search
  private val _textSearch = MutableStateFlow(TextSearchControl(graph.ocr.enabled()))
  val textSearch: StateFlow<TextSearchControl> = _textSearch
  private val _textIndexing = MutableStateFlow(false)
  val textIndexing: StateFlow<Boolean> = _textIndexing

  val indexProgress: StateFlow<IndexProgress> = graph.progress

  private var deletedIds = emptySet<Long>()

  private val _indexed = MutableStateFlow<List<PhotoRecord>>(emptyList())

  /** Photos already in the index, newest first. Refreshes as the background job adds more. */
  val indexed: StateFlow<List<PhotoRecord>> = _indexed
  private val _libraryLoaded = MutableStateFlow(false)
  val libraryLoaded: StateFlow<Boolean> = _libraryLoaded

  init {
    observeDownload()
    if (!graph.models.isReady()) downloadModel()
    viewModelScope.launch {
      WorkManager.getInstance(application).getWorkInfosForUniqueWorkFlow(IndexScheduler.TEXT_NOW)
        .map { history -> history.any { !it.state.isFinished } }.distinctUntilChanged()
        .collect { active ->
          val finished = _textIndexing.value && !active
          _textIndexing.value = active
          if (finished) refreshSearchScope()
        }
    }
    viewModelScope.launch {
      graph.progress.collectLatest {
        val records = withContext(Dispatchers.IO) { graph.index.newestFirst() }
        _indexed.value = records.filterNot { it.id in deletedIds }
        _libraryLoaded.value = true
      }
    }
    // Cancel on every edit, not after the debounce: the previous query must not write into the new one.
    viewModelScope.launch {
      _search.map { it.request }.distinctUntilChanged().collectLatest { request ->
        if (request.text.trim().length == 1 && !request.immediate) return@collectLatest
        if (request.text.isNotBlank() && !request.immediate) delay(450)
        runSearch(request)
      }
    }
  }

  fun onQueryChange(value: String) {
    _search.update { it.edit(value) }
  }

  fun refreshSearchScope() {
    if (_search.value.query.isNotBlank() && !_search.value.awaitingMoreInput) _search.update { it.restart() }
  }

  fun submitSearch() {
    _search.update { it.submit() }
  }

  fun toggleTextSearch() {
    val current = _textSearch.value
    if (current.changing) return
    _textSearch.value = current.copy(changing = true, notice = null)
    _search.update { it.restart() }
    viewModelScope.launch {
      val app = getApplication<Application>()
      val desired = !current.enabled
      try {
        withContext(Dispatchers.IO) { graph.ocr.setEnabled(desired) }
        if (desired) {
          IndexScheduler.scanText(app)
          IndexScheduler.scheduleTextPeriodic(app)
        } else IndexScheduler.stopText(app)
        _textSearch.value = TextSearchControl(desired)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        val active = graph.ocr.enabled()
        if (!active) IndexScheduler.stopText(app)
        _textSearch.value = TextSearchControl(active, notice = "Could not update the text index. Please try again.")
      } finally {
        _search.update { it.restart() }
      }
    }
  }

  internal fun onPhotosDeleted(ids: Set<Long>) {
    deletedIds = deletedIds + ids
    _indexed.update { photos -> photos.filterNot { it.id in ids } }
    _search.update { current -> current.copy(results = current.results.filterNot { it.id in ids }) }
    viewModelScope.launch(Dispatchers.IO) {
      val index = graph.index
      if (index.remove(ids) > 0) runCatching { index.save() }
    }
  }

  fun startIndexing() {
    // An existing job keeps its checkpoint and retry schedule.
    if (_model.value == ModelState.Ready && !graph.progress.value.running) IndexScheduler.runNow(getApplication())
  }

  fun startTextIndexing() {
    if (graph.ocr.enabled()) IndexScheduler.scanText(getApplication())
  }

  fun downloadModel() {
    _model.value = ModelState.Downloading(null)
    IndexScheduler.downloadModel(getApplication())
  }

  /** Mirrors the background model setup state across activity restarts. */
  private fun observeDownload() {
    viewModelScope.launch {
      WorkManager.getInstance(getApplication<Application>())
        .getWorkInfosForUniqueWorkFlow(ModelDownloadWorker.UNIQUE_NAME)
        .collect { infos ->
          if (graph.models.isReady()) {
            _model.value = ModelState.Ready
            return@collect
          }
          val info = infos.firstOrNull() ?: return@collect
          _model.value = when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> {
              val percent = info.progress.getInt(ModelDownloadWorker.KEY_PERCENT, -1)
              ModelState.Downloading(if (percent >= 0) percent / 100f else null)
            }
            WorkInfo.State.FAILED ->
              ModelState.Failed(info.outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Visual model setup failed")
            WorkInfo.State.CANCELLED, WorkInfo.State.SUCCEEDED -> ModelState.Missing
          }
        }
    }
  }

  private suspend fun runSearch(request: SearchRequest) {
    if (request.text.isBlank()) {
      _search.update { it.complete(request) }
      return
    }
    try {
      val index = withContext(Dispatchers.IO) { graph.index }
      val accessible = withContext(Dispatchers.IO) { graph.gallery.listImages().associateBy { it.id } }
      val results = withContext(Dispatchers.Default) {
        SearchEngine(index, graph.ocr) { graph.embedder() }.search(
          request.text, accessible = accessible, visualReady = _model.value == ModelState.Ready,
        )
      }
      _search.update { it.complete(request, results.filterNot { photo -> photo.id in deletedIds }) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      _search.update { it.complete(request, error = e.message ?: "Search failed") }
    }
  }
}
