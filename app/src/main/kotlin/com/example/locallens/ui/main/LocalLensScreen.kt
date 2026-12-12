package com.example.locallens.ui.main

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.locallens.cleanup.CleanupScreen
import com.example.locallens.cleanup.ReviewLedger
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.uri
import com.example.locallens.ui.BackgroundAccessPrompt
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.hasPhotoAccess
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.Display
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.FinderMark
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.PaperMotion
import com.example.locallens.ui.theme.PillSearchBar
import com.example.locallens.ui.theme.motionEnabled
import com.example.locallens.ui.theme.paperGrid
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LocalLensScreen(modifier: Modifier = Modifier, viewModel: MainViewModel = viewModel()) {
  val context = LocalContext.current
  var hasAccess by remember { mutableStateOf(hasPhotoAccess(context)) }
  var showCleanup by rememberSaveable { mutableStateOf(false) }
  var ledger by remember { mutableStateOf(ReviewLedger()) }
  val focus = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  val panes = rememberSaveableStateHolder()
  fun refreshAccess() {
    hasAccess = hasPhotoAccess(context)
    if (!hasAccess) ledger = ReviewLedger()
  }
  // Re-check on every return to the app: access can be revoked in Settings.
  LifecycleResumeEffect(Unit) {
    refreshAccess()
    onPauseOrDispose {}
  }

  // First run goes through onboarding. Anyone who already has access and the model skips it.
  val prefs = remember { context.getSharedPreferences("seeq", Context.MODE_PRIVATE) }
  var onboarded by remember {
    mutableStateOf(prefs.getBoolean("onboarded", false) || (hasAccess && viewModel.model.value == ModelState.Ready))
  }

  if (!onboarded) {
    OnboardingFlow(
      viewModel = viewModel,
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
    containerColor = Color.Transparent,
    topBar = {
      Column {
        TopBar()
        if (hasAccess) WorkspaceTabs(showCleanup = showCleanup, onSelect = { selected ->
          if (selected && !showCleanup) {
            focus.clearFocus()
            keyboard?.hide()
          }
          showCleanup = selected
        })
      }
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
              onLedger = { transform -> ledger = transform(ledger) },
            ) else SearchContent(viewModel)
          }
        }
      }
    }
  }
}

@Composable
private fun WorkspaceTabs(showCleanup: Boolean, onSelect: (Boolean) -> Unit) {
  val enabled = motionEnabled()
  val view = LocalView.current
  val target = if (showCleanup) 1f else 0f
  val marker by animateFloatAsState(target, PaperMotion.settle, label = "Workspace marker")
  val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
  val gap = 5.dp
  BoxWithConstraints(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
      .background(Paper, CardShape).border(1.dp, Hairline, CardShape).padding(4.dp).selectableGroup(),
  ) {
    val tabWidth = (maxWidth - gap) / 2
    val slide = with(LocalDensity.current) { (tabWidth + gap).toPx() } * direction
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
      listOf(false to "Search", true to "Clean up").forEach { (isCleanup, label) ->
        val selected = showCleanup == isCleanup
        Box(
          modifier = Modifier.weight(1f).height(48.dp).clip(ButtonShape)
            .background(if (selected) Mist else Paper)
            .selectable(selected = selected, role = Role.Tab, onClick = {
              if (!selected) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSelect(isCleanup)
              }
            }),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, style = MaterialTheme.typography.labelLarge, color = Ink)
        }
      }
    }
    Box(
      Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 4.dp)
        .width((tabWidth - 20.dp).coerceAtLeast(0.dp)).height(2.dp)
        .graphicsLayer { translationX = slide * (if (enabled) marker else target) }
        .background(Ink, ButtonShape),
    )
  }
}

/** Oversized wordmark. */
@Composable
private fun TopBar() {
  Row(
    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("seeq", style = Display, color = Ink)
  }
}

@Composable
private fun SearchContent(viewModel: MainViewModel) {
  val model by viewModel.model.collectAsStateWithLifecycle()
  when (val state = model) {
    ModelState.Ready -> {
      LaunchedEffect(Unit) { viewModel.startIndexing() }
      ReadyContent(viewModel)
    }
    else -> ModelSetupScreen(viewModel, state)
  }
}

@Composable
private fun ReadyContent(viewModel: MainViewModel) {
  val search by viewModel.search.collectAsStateWithLifecycle()
  val progress by viewModel.indexProgress.collectAsStateWithLifecycle()
  val indexed by viewModel.indexed.collectAsStateWithLifecycle()
  val keyboard = LocalSoftwareKeyboardController.current
  val focus = LocalFocusManager.current
  val searchFocus = remember { FocusRequester() }
  var preview by remember { mutableStateOf<PhotoRecord?>(null) }
  val submit: () -> Unit = {
    viewModel.submitSearch()
    focus.clearFocus()
    keyboard?.hide()
  }
  preview?.let { PhotoPreview(it) { preview = null } }

  // Indexing is fastest while the app is in front, so keep the screen awake for as long as it runs.
  val view = LocalView.current
  DisposableEffect(progress.running) {
    view.keepScreenOn = progress.running
    onDispose { view.keepScreenOn = false }
  }

  Column(Modifier.fillMaxSize()) {
    PillSearchBar(
      value = search.query,
      onValueChange = viewModel::onQueryChange,
      placeholder = "Search your photos",
      onSearch = submit,
      focusRequester = searchFocus,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    // Out of the way while searching, so the results get the room.
    if (search.query.isBlank()) BackgroundAccessPrompt(Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    if (progress.running && progress.total > 0) {
      Column(Modifier.padding(horizontal = 24.dp)) {
        EyebrowText("Indexing photos ${progress.done} of ${progress.total}")
        LinearProgressIndicator(
          progress = { progress.done.toFloat() / progress.total },
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          color = Ink,
          trackColor = Mist,
        )
      }
    }
    val surface = when {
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
          "Search interrupted", search.error.orEmpty(), "Try again", submit, error = true,
        )
        SearchSurface.Intro -> SearchFeedback(
          "Find it by memory",
          "Try a color, a place, or something in the frame. Search stays on this phone.",
          "Try “blue car at night”",
          { viewModel.onQueryChange("blue car at night"); submit() },
        )
        SearchSurface.Library -> Column(Modifier.fillMaxSize()) {
          EyebrowText("${indexed.size} photos indexed", modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
          PhotoGrid(indexed, modifier = Modifier.fillMaxSize()) { preview = it }
        }
        SearchSurface.Searching -> SearchPending()
        SearchSurface.Empty -> SearchFeedback(
          "No matches yet",
          if (progress.running) "Seeq is still indexing. More photos may appear after it's done."
          else "Try fewer words, or describe one thing you remember.",
          "Change search",
          { searchFocus.requestFocus(); keyboard?.show() },
        )
        SearchSurface.Results -> key(search.query) { SearchResultsContent(search.results) { preview = it } }
      }
    }
  }
}

private enum class SearchSurface { Error, Intro, Library, Searching, Empty, Results }

@Composable
private fun SearchPending() {
  Column(
    Modifier.fillMaxWidth().padding(24.dp).semantics { liveRegion = LiveRegionMode.Polite },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      FinderMark()
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EyebrowText("On-device search")
        Text("Looking for matches…", color = Ink)
      }
    }
    if (motionEnabled()) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = Mist)
    }
  }
}

/**
 * The top matches sit in a header that collapses as you scroll the grid forward and comes straight back as soon as
 * you scroll the other way. The grid gets the whole screen while you browse, and the carousel is one swipe away.
 */
@Composable
private fun SearchResultsContent(results: List<PhotoRecord>, onPreview: (PhotoRecord) -> Unit) {
  val topResults = results.take(20)
  val enabled = motionEnabled()
  var headerHeight by remember { mutableIntStateOf(0) }
  // 0 while the header is fully shown, down to -headerHeight once it is hidden.
  var headerOffset by remember { mutableFloatStateOf(0f) }

  // A new set of results always starts with the carousel showing.
  LaunchedEffect(results) {
    headerOffset = 0f
    if (results.isEmpty()) headerHeight = 0
  }

  val connection = remember(enabled) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val height = headerHeight.toFloat()
        if (height <= 0f || available.y == 0f) return Offset.Zero
        // Scrolling forward (finger up) hides the header first, scrolling back (finger down) shows it first.
        val target = (headerOffset + available.y).coerceIn(-height, 0f)
        val used = target - headerOffset
        headerOffset = target
        return Offset(0f, used)
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // Never leave the header half-way: settle on whichever end is nearer.
        val height = headerHeight.toFloat()
        if (height > 0f) {
          val target = if (headerOffset < -height / 2f) -height else 0f
          if (enabled) animate(headerOffset, target, animationSpec = PaperMotion.settle) { value, _ -> headerOffset = value }
          else headerOffset = target
        }
        return Velocity.Zero
      }
    }
  }

  Column(Modifier.fillMaxSize().nestedScroll(connection)) {
    // --- Carousel (top 20 results) ---
    if (topResults.isNotEmpty()) {
      Box(
        Modifier
          .clipToBounds()
          .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val offset = headerOffset.roundToInt()
            layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) { placeable.place(0, offset) }
          }
          .graphicsLayer { alpha = if (enabled && headerHeight > 0) (1f + headerOffset / headerHeight).coerceIn(0f, 1f) else 1f },
      ) {
        Column(Modifier.onSizeChanged { headerHeight = it.height }) {
          Spacer(Modifier.height(8.dp))
          Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
          ) {
            FinderMark(checked = true)
            Column {
              EyebrowText("Best matches first")
              Text("Tap a photo for a closer look", color = Ink, style = MaterialTheme.typography.bodyMedium)
            }
          }
          CircularCarousel(
            photos = topResults,
            onPhotoClick = onPreview,
            modifier = Modifier.padding(vertical = 6.dp),
          )
        }
      }
    }

    // --- All results grid ---
    if (results.isNotEmpty()) {
      Spacer(Modifier.height(8.dp))
      EyebrowText(
        "${results.size} results",
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
      )
      PhotoGrid(results, modifier = Modifier.weight(1f), onClick = onPreview)
    }
  }
}

@Composable
private fun PhotoGrid(records: List<PhotoRecord>, modifier: Modifier = Modifier, onClick: (PhotoRecord) -> Unit) {
  LazyVerticalStaggeredGrid(
    columns = StaggeredGridCells.Fixed(2),
    modifier = modifier,
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalItemSpacing = 12.dp,
  ) {
    items(records, key = { it.id }) { record -> Thumbnail(record, onClick = { onClick(record) }) }
  }
}

@Composable
private fun SearchFeedback(
  title: String, detail: String, action: String, onAction: () -> Unit, error: Boolean = false,
) {
  Column(
    Modifier.padding(20.dp).fillMaxWidth().background(Paper, CardShape).border(1.dp, Hairline, CardShape)
      .padding(16.dp).semantics { liveRegion = if (error) LiveRegionMode.Assertive else LiveRegionMode.Polite },
    verticalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    FinderMark(tint = if (error) Mist else com.example.locallens.ui.theme.HighlightYellow)
    Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
    Text(detail, color = if (error) MaterialTheme.colorScheme.error else Ink)
    InkButton(action, onClick = onAction)
  }
}

// Stable per-photo ratios give the loose, uneven polaroid layout.
private val ThumbnailRatios = floatArrayOf(1f, 0.8f, 1.25f, 0.9f, 1.1f)

@Composable
private fun Thumbnail(record: PhotoRecord, onClick: () -> Unit) {
  val context = LocalContext.current
  val bitmap by produceState<ImageBitmap?>(null, record.id) {
    value = withContext(Dispatchers.IO) {
      try {
        context.contentResolver.loadThumbnail(record.uri, Size(256, 256), null).asImageBitmap()
      } catch (e: Exception) {
        null // the photo may have been deleted since it was indexed
      }
    }
  }
  Box(
    Modifier
      .aspectRatio(ThumbnailRatios[(record.id.hashCode() and Int.MAX_VALUE) % ThumbnailRatios.size])
      .clip(CardShape)
      .background(Mist)
      .border(1.dp, Hairline, CardShape)
      .clickable(role = Role.Button, onClickLabel = "Preview photo", onClick = onClick),
  ) {
    bitmap?.let {
      Image(
        bitmap = it,
        contentDescription = "Photo from ${DateFormat.getDateInstance().format(Date(record.takenMs))}",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
