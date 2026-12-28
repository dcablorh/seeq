package com.example.locallens.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import com.example.locallens.ui.theme.glass
import com.example.locallens.ui.theme.paperGrid
import com.example.locallens.ui.theme.PaperMotion
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Size
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.locallens.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.locallens.cleanup.CleanupScreen
import com.example.locallens.cleanup.decodeReviewLedger
import com.example.locallens.cleanup.encode
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.uri
import com.example.locallens.ui.BackgroundAccessPrompt
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.hasPhotoAccess
import com.example.locallens.ui.theme.ActionBlue
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.Canvas as NotebookPaper
import com.example.locallens.ui.theme.Graphite
import com.example.locallens.ui.theme.SkyTint
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.PillShape
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.EyeMark
import com.example.locallens.ui.theme.EyeMode
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.PillSearchBar
import com.example.locallens.ui.theme.motionEnabled
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LocalLensScreen(modifier: Modifier = Modifier, viewModel: MainViewModel = viewModel()) {
  val context = LocalContext.current
  var hasAccess by remember { mutableStateOf(hasPhotoAccess(context)) }
  var showCleanup by rememberSaveable { mutableStateOf(false) }
  val focus = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  val panes = rememberSaveableStateHolder()
  val thumbnails = remember(context) { PhotoThumbnailCache() }
  fun refreshAccess() {
    hasAccess = hasPhotoAccess(context)
    if (hasAccess) viewModel.startTextIndexing()
  }
  // Re-check on every return to the app: access can be revoked in Settings.
  LifecycleResumeEffect(Unit) {
    refreshAccess()
    viewModel.refreshSearchScope()
    onPauseOrDispose { thumbnails.evictAll() }
  }

  // First run goes through onboarding. Anyone who already has access and the model skips it.
  val prefs = remember { context.getSharedPreferences("seeq", Context.MODE_PRIVATE) }
  val ledgerPrefsKey = "cleanup-review"
  var ledger by remember(prefs) {
    mutableStateOf(decodeReviewLedger(prefs.getString(ledgerPrefsKey, null)))
  }
  var onboarded by remember {
    mutableStateOf(prefs.getBoolean("onboarded", false) || (hasAccess && viewModel.model.value == ModelState.Ready))
  }

  if (!onboarded) {
    OnboardingFlow(
      hasAccess = hasAccess,
      onAccessGranted = ::refreshAccess,
      onFinished = { openCleanup ->
        showCleanup = openCleanup
        prefs.edit().putBoolean("onboarded", true).apply()
        onboarded = true
      },
      modifier = modifier.paperGrid(),
    )
    return
  }

  Scaffold(
    modifier = modifier.paperGrid(),
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = { TopBar() },
    bottomBar = {
      if (hasAccess) WorkspaceTabs(showCleanup = showCleanup, onSelect = { selected ->
        focus.clearFocus()
        keyboard?.hide()
        showCleanup = selected
      })
    },
  ) { innerPadding ->
    Box(Modifier.padding(innerPadding).fillMaxSize()) {
      if (!hasAccess) {
        PhotoPermissionScreen(onResult = ::refreshAccess)
      } else {
        PaperArrival(showCleanup, if (showCleanup) 14.dp else (-14).dp, Modifier.fillMaxSize().clipToBounds(), horizontal = true) {
          panes.SaveableStateProvider(showCleanup) {
            if (showCleanup) CleanupScreen(
              ledger = ledger,
              onLedger = { transform ->
                val updated = transform(ledger)
                if (updated !== ledger) {
                  ledger = updated
                  prefs.edit().putString(ledgerPrefsKey, updated.encode()).apply()
                }
              },
              onPhotosDeleted = { thumbnails.evictAll(); viewModel.onPhotosDeleted(it) },
            ) else SearchContent(viewModel, thumbnails)
          }
        }
      }
    }
  }
}

@Composable
private fun WorkspaceTabs(showCleanup: Boolean, onSelect: (Boolean) -> Unit) {
  val view = LocalView.current
  val position by animateFloatAsState(
    if (showCleanup) 1f else 0f, if (motionEnabled()) PaperMotion.settle else snap(), label = "Selected page",
  )
  Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
    Row(
      Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
        .glass(PillShape).padding(5.dp).selectableGroup().drawBehind {
          val gap = 4.dp.toPx()
          val width = (size.width - gap) / 2f
          val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) 1f - position else position
          drawRoundRect(SkyTint, Offset(x * (width + gap), 0f),
            androidx.compose.ui.geometry.Size(width, size.height), CornerRadius(size.height / 2f))
        },
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf(false to "Search", true to "Clean up").forEach { (isCleanup, label) ->
        val selected = showCleanup == isCleanup
        val foreground = if (selected) ActionBlue else Graphite
        Row(
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(ButtonShape)
            .selectable(selected = selected, role = Role.Tab, onClick = {
              if (!selected) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSelect(isCleanup)
              }
            }).padding(horizontal = 8.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Canvas(Modifier.size(18.dp)) {
            val stroke = 1.6.dp.toPx()
            if (isCleanup) {
              for (fraction in listOf(.25f, .5f, .75f)) {
                val y = size.height * fraction
                drawLine(foreground, Offset(size.width * .18f, y), Offset(size.width * .82f, y), stroke, StrokeCap.Round)
              }
            } else {
              drawCircle(foreground, size.width * .27f, Offset(size.width * .43f, size.height * .43f), style = Stroke(stroke))
              drawLine(foreground, Offset(size.width * .64f, size.height * .64f),
                Offset(size.width * .87f, size.height * .87f), stroke, StrokeCap.Round)
            }
          }
          Text(label, style = MaterialTheme.typography.labelLarge, color = foreground)
        }
      }
    }
  }
}

@Composable
private fun TopBar() {
  Row(
    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      EyeMark(Modifier.size(38.dp))
      Text("Seeq", style = MaterialTheme.typography.headlineSmall, color = Ink)
    }
    Text("On device", color = ActionBlue, style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.glass(PillShape).padding(horizontal = 10.dp, vertical = 5.dp))
  }
}

@Composable
private fun SearchContent(viewModel: MainViewModel, thumbnails: PhotoThumbnailCache) {
  val model by viewModel.model.collectAsStateWithLifecycle()
  val textSearch by viewModel.textSearch.collectAsStateWithLifecycle()
  if (model == ModelState.Ready || textSearch.enabled) {
    LaunchedEffect(model) { viewModel.startIndexing() }
    ReadyContent(viewModel, model, thumbnails)
  } else {
    ModelSetupScreen(viewModel, model, onOpenText = viewModel::toggleTextSearch)
  }
}

@Composable
private fun ReadyContent(viewModel: MainViewModel, model: ModelState, thumbnails: PhotoThumbnailCache) {
  val search by viewModel.search.collectAsStateWithLifecycle()
  val textSearch by viewModel.textSearch.collectAsStateWithLifecycle()
  val textIndexing by viewModel.textIndexing.collectAsStateWithLifecycle()
  val progress by viewModel.indexProgress.collectAsStateWithLifecycle()
  val indexed by viewModel.indexed.collectAsStateWithLifecycle()
  val libraryLoaded by viewModel.libraryLoaded.collectAsStateWithLifecycle()
  val keyboard = LocalSoftwareKeyboardController.current
  val focus = LocalFocusManager.current
  val searchFocus = remember { FocusRequester() }
  var settingsOpen by remember { mutableStateOf(false) }
  var recentQueries by remember { mutableStateOf(listOf<String>()) }
  var preview by remember { mutableStateOf<PhotoRecord?>(null) }
  fun runQuery(query: String) {
    if (query.isNotBlank()) {
      val trimmed = query.trim()
      recentQueries = (listOf(trimmed) + recentQueries.filterNot { it.equals(trimmed, ignoreCase = true) }).take(4)
    }
    if (query != search.query) viewModel.onQueryChange(query)
    viewModel.submitSearch()
    focus.clearFocus()
    keyboard?.hide()
  }
  val submit: () -> Unit = { runQuery(search.query) }
  preview?.let { selected ->
    val photos = if (search.query.isBlank() || search.awaitingMoreInput) indexed else search.results
    val position = photos.indexOfFirst { it.id == selected.id }
    key(selected.id, selected.modifiedMs) {
      PhotoPreview(
        record = selected,
        onDismiss = { preview = null },
        positionLabel = if (position >= 0) "${position + 1} of ${photos.size}" else null,
        onPrevious = if (position > 0) ({ preview = photos[position - 1] }) else null,
        onNext = if (position >= 0 && position + 1 < photos.size) ({ preview = photos[position + 1] }) else null,
      )
    }
  }

  // Indexing is fastest while the app is in front, so keep the screen awake for as long as it runs.
  val view = LocalView.current
  DisposableEffect(progress.running) {
    view.keepScreenOn = progress.running
    onDispose { view.keepScreenOn = false }
  }

  Column(Modifier.fillMaxSize()) {
    if (search.query.isBlank()) {
      Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Find a memory.", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Text("Search by what you remember, not when you took it.", style = MaterialTheme.typography.bodyMedium, color = Graphite)
      }
    }
    PillSearchBar(
      value = search.query,
      onValueChange = viewModel::onQueryChange,
      placeholder = if (model == ModelState.Ready) "Describe a photo…" else "Find text in photos",
      onSearch = submit,
      focusRequester = searchFocus,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    // Out of the way while searching, so the results get the room.
    if (search.query.isBlank()) {
      Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TextButton(onClick = { settingsOpen = !settingsOpen }) {
          Text(if (settingsOpen) "Hide settings" else "Search settings")
        }
        val examples = buildList {
          recentQueries.forEach { add(it to it) }
          if (model == ModelState.Ready) add("Beach at sunset" to "beach at sunset")
          if (textSearch.enabled) {
            add("Over GHS 500" to "receipts above GHS 500")
            add("Invoice" to "text: invoice")
          }
        }
        for ((label, query) in examples.distinctBy { it.second.lowercase() }) {
          TextButton(onClick = { runQuery(query) }, modifier = Modifier.background(SkyTint.copy(alpha = .68f), PillShape)) {
            Text(label)
          }
        }
      }
      androidx.compose.animation.AnimatedVisibility(visible = settingsOpen) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(max = 250.dp)
          .glass().verticalScroll(rememberScrollState()).padding(16.dp)) {
          BackgroundAccessPrompt(Modifier.padding(bottom = 12.dp))
          Text(if (textSearch.enabled) "Try text: invoice 104. Text in your photos stays on this phone."
            else "Text search is off. You can enable it to find words in screenshots and receipts.",
            color = Ink, style = MaterialTheme.typography.bodySmall)
          TextButton(onClick = viewModel::toggleTextSearch, enabled = !textSearch.changing) {
            Text(if (textSearch.enabled) "Turn off and clear text index" else "Turn on Text in photos")
          }
        }
      }
      Column(Modifier.padding(horizontal = 20.dp)) {
        if (model == ModelState.Missing || model is ModelState.Failed) {
          TextButton(onClick = viewModel::downloadModel) { Text("Set up visual search") }
        }
        if (model is ModelState.Downloading) {
          Text("Setting up visual search. Text search is still available.", color = Ink)
        }
        textSearch.notice?.let { Text(it, color = Ink, style = MaterialTheme.typography.bodySmall) }
      }
    }
    if (progress.running && progress.total > 0) {
      val fraction by animateFloatAsState(progress.done.toFloat() / progress.total,
        if (motionEnabled()) tween(200) else snap(), label = "Library progress")
      Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).glass(CardShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EyeMark(Modifier.size(30.dp), EyeMode.Indexing)
            Text("Preparing your library", style = MaterialTheme.typography.labelLarge, color = Ink)
          }
          Text("${(fraction * 100).toInt().coerceIn(0, 100)}%", style = MaterialTheme.typography.labelLarge, color = ActionBlue)
        }
        Text("${progress.done} of ${progress.total} photos indexed", style = MaterialTheme.typography.bodySmall, color = Graphite)
        LinearProgressIndicator(
          progress = { fraction },
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          color = ActionBlue,
          trackColor = Mist,
        )
      }
    }
    val surface = when {
      (search.query.isBlank() || search.awaitingMoreInput) && !libraryLoaded -> SearchSurface.LoadingLibrary
      search.awaitingMoreInput -> if (indexed.isEmpty()) SearchSurface.Intro else SearchSurface.Library
      search.error != null -> SearchSurface.Error
      search.query.isBlank() && indexed.isEmpty() -> SearchSurface.Intro
      search.query.isBlank() -> SearchSurface.Library
      search.searching -> SearchSurface.Searching
      search.results.isEmpty() -> SearchSurface.Empty
      else -> SearchSurface.Results
    }
    val cue = when (surface) {
      SearchSurface.Results -> MotionCue.Receipt
      SearchSurface.Searching, SearchSurface.Error, SearchSurface.Empty -> MotionCue.Focus
      else -> MotionCue.Navigate
    }
    PaperArrival(surface, 10.dp, Modifier.weight(1f).fillMaxWidth().clipToBounds(), cue = cue) {
      when (surface) {
        SearchSurface.Error -> SearchFeedback(
          "Search couldn’t finish", search.error.orEmpty(), "Try again", submit, error = true,
        )
        SearchSurface.Intro -> if (model == ModelState.Ready) {
          SearchFeedback(
            "Find a photo by what you remember",
            "Try a color, a place, or something in the frame.",
            "Try “blue car at night”",
            { runQuery("blue car at night") },
          )
        } else {
          SearchFeedback(
            "Find words in your photos",
            if (textIndexing) "Seeq is reading text on this device. Results appear as photos are indexed."
            else "Try a word from a screenshot, receipt, or sign.",
            "Search your photos",
            { searchFocus.requestFocus(); keyboard?.show() },
          )
        }
        SearchSurface.LoadingLibrary -> SearchPending("Opening your photo library…")
        SearchSurface.Library -> PhotoGrid(indexed, thumbnails, modifier = Modifier.fillMaxSize(), header = {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (search.awaitingMoreInput) Text("Type another character or tap Search.", style = MaterialTheme.typography.bodyMedium, color = Graphite)
            Text("Your photos", style = MaterialTheme.typography.titleMedium, color = Ink)
          }
        }) { preview = it }
        SearchSurface.Searching -> SearchPending()
        SearchSurface.Empty -> SearchFeedback(
          "No matches yet",
          when {
            progress.running || textIndexing -> "Seeq is still indexing. More matches may appear when it's done."
            model != ModelState.Ready -> "Try fewer words from the photo."
            else -> "Try fewer words, or describe one thing you remember."
          },
          "Edit search",
          { searchFocus.requestFocus(); keyboard?.show() },
        )
        SearchSurface.Results -> key(search.query) { SearchResultsContent(search.results, thumbnails) { preview = it } }
      }
    }
  }
}

private enum class SearchSurface { Error, Intro, LoadingLibrary, Library, Searching, Empty, Results }

@Composable
private fun SearchPending(message: String = "Looking for matches…") {
  Column(
    Modifier.fillMaxWidth().padding(24.dp).semantics { liveRegion = LiveRegionMode.Polite },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      EyeMark(Modifier.size(48.dp), EyeMode.Searching)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EyebrowText("On-device search")
        Text(message, color = Ink)
      }
    }
    if (motionEnabled()) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ActionBlue, trackColor = Mist)
    }
  }
}

@Composable
private fun SearchResultsContent(results: List<PhotoRecord>, thumbnails: PhotoThumbnailCache, onPreview: (PhotoRecord) -> Unit) {
  var focusView by rememberSaveable { mutableStateOf(false) }
  PhotoGrid(
    records = results,
    thumbnails = thumbnails,
    modifier = Modifier.fillMaxSize(),
    header = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Best matches", style = MaterialTheme.typography.titleLarge, color = Ink)
          Text("${results.size} results", style = MaterialTheme.typography.labelLarge, color = Graphite)
        }
        TextButton(onClick = { focusView = !focusView }) {
          Text(if (focusView) "Hide focus view" else "Focus view")
        }
        androidx.compose.animation.AnimatedVisibility(visible = focusView) {
          CircularCarousel(photos = results.take(20), onPhotoClick = onPreview)
        }
      }
    },
    onClick = onPreview,
  )
}

@Composable
private fun PhotoGrid(
  records: List<PhotoRecord>,
  thumbnails: PhotoThumbnailCache,
  modifier: Modifier = Modifier,
  header: (@Composable () -> Unit)? = null,
  onClick: (PhotoRecord) -> Unit,
) {
  LazyVerticalStaggeredGrid(
    columns = StaggeredGridCells.Adaptive(144.dp),
    modifier = modifier,
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalItemSpacing = 6.dp,
  ) {
    if (header != null) item(key = "photo_grid_header", span = StaggeredGridItemSpan.FullLine) { header() }
    items(records, key = { it.id }) { record ->
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        key(record.modifiedMs) { Thumbnail(record, thumbnails, onClick = { onClick(record) }) }
        record.searchEvidence?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = Ink) }
      }
    }
  }
}

@Composable
private fun SearchFeedback(
  title: String, detail: String, action: String, onAction: () -> Unit, error: Boolean = false,
) {
  Column(
    Modifier.padding(20.dp).fillMaxWidth().glass()
      .padding(16.dp).semantics { liveRegion = if (error) LiveRegionMode.Assertive else LiveRegionMode.Polite },
    verticalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    EyeMark(Modifier.size(42.dp))
    Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
    Text(detail, color = if (error) MaterialTheme.colorScheme.error else Ink)
    InkButton(action, onClick = onAction)
  }
}

// Preserve the loaded thumbnail’s proportions within readable masonry bounds.
private val ThumbnailShape = RoundedCornerShape(12.dp)

// Small, session-only LRU; modified photos cannot reuse an outdated decoded image.
private data class ThumbKey(val id: Long, val modifiedMs: Long)
private class PhotoThumbnailCache : LruCache<ThumbKey, ImageBitmap>(12 * 1024 * 1024) {
  override fun sizeOf(key: ThumbKey, value: ImageBitmap): Int = value.width * value.height * 4
}

private sealed interface GridThumbnail {
  data object Loading : GridThumbnail
  data object Unavailable : GridThumbnail
  data class Ready(val bitmap: ImageBitmap) : GridThumbnail
}

@Composable
private fun Thumbnail(record: PhotoRecord, thumbnails: PhotoThumbnailCache, onClick: () -> Unit) {
  val context = LocalContext.current
  val cacheKey = ThumbKey(record.id, record.modifiedMs)
  val initial = remember(cacheKey, thumbnails) { thumbnails.get(cacheKey)?.let { GridThumbnail.Ready(it) } ?: GridThumbnail.Loading }
  val loaded by produceState<GridThumbnail>(initial, cacheKey, thumbnails) {
    val cached = thumbnails.get(cacheKey)
    value = if (cached != null) GridThumbnail.Ready(cached) else {
      try {
        val bitmap = withContext(Dispatchers.IO) {
          context.contentResolver.loadThumbnail(record.uri, Size(320, 320), null).asImageBitmap()
        }
        thumbnails.put(cacheKey, bitmap)
        GridThumbnail.Ready(bitmap)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        GridThumbnail.Unavailable
      }
    }
  }
  val bitmap = (loaded as? GridThumbnail.Ready)?.bitmap
  Box(
    Modifier.aspectRatio(bitmap?.let { (it.width.toFloat() / it.height.coerceAtLeast(1)).coerceIn(.62f, 1.6f) } ?: 1f)
      .clip(ThumbnailShape).background(Mist)
      .clickable(enabled = bitmap != null, role = Role.Button, onClickLabel = "Preview photo", onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    when (val state = loaded) {
      is GridThumbnail.Ready -> Image(
        bitmap = state.bitmap,
        contentDescription = "Photo from ${DateFormat.getDateInstance().format(Date(record.takenMs))}",
        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
      )
      GridThumbnail.Loading -> EyeMark(Modifier.size(34.dp))
      GridThumbnail.Unavailable -> Text("Unavailable", style = MaterialTheme.typography.labelSmall, color = Graphite)
    }
  }
}
