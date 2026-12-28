package com.example.locallens.cleanup

import android.os.CancellationSignal
import android.os.Build
import android.text.format.Formatter
import android.view.HapticFeedbackConstants
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.locallens.ui.hasSelectedPhotoAccess
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.Graphite
import com.example.locallens.ui.theme.PeachNote
import com.example.locallens.ui.theme.SkyTint
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.glass
import com.example.locallens.ui.theme.ActionBlue
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.EyeMark
import com.example.locallens.ui.theme.EyeMode
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.QuietButton
import com.example.locallens.ui.theme.Label
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.PaperMotion
import com.example.locallens.ui.theme.motionEnabled
import java.text.DateFormat
import java.util.Date
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private val BinRowPlacement = spring<IntOffset>(
  dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium,
)

private sealed interface CleanupLoad {
  data object Loading : CleanupLoad
  data class Available(val photos: List<CleanupPhoto>) : CleanupLoad
  data object Unavailable : CleanupLoad
}

private suspend fun readCleanupPhotos(source: CleanupMediaSource): List<CleanupPhoto> = coroutineScope {
  suspendCancellableCoroutine { continuation ->
    val signal = CancellationSignal()
    val worker = launch(Dispatchers.IO) {
      try {
        continuation.resume(source.list(signal))
      } catch (e: Exception) {
        continuation.resumeWithException(e)
      }
    }
    continuation.invokeOnCancellation {
      signal.cancel()
      worker.cancel()
    }
  }
}

@Composable
internal fun CleanupScreen(
  ledger: ReviewLedger,
  onLedger: ((ReviewLedger) -> ReviewLedger) -> Unit,
  onPhotosDeleted: (Set<Long>) -> Unit,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val source = remember(context) { CleanupMediaSource(context.contentResolver) }
  var reload by remember { mutableIntStateOf(0) }
  var reviewing by rememberSaveable { mutableStateOf(false) }
  var binOpen by rememberSaveable { mutableStateOf(false) }
  var lastMessage by remember { mutableStateOf<String?>(null) }
  var selectedOnly by remember(context) { mutableStateOf(hasSelectedPhotoAccess(context)) }
  val animateMotion = motionEnabled()
  LifecycleResumeEffect(source) {
    selectedOnly = hasSelectedPhotoAccess(context)
    reload += 1
    onPauseOrDispose {}
  }
  fun undo() {
    onLedger { previous ->
      previous.undo().also { if (it !== previous) lastMessage = "Last choice undone." }
    }
  }
  fun back() {
    lastMessage = null
    if (binOpen) binOpen = false else reviewing = false
  }

  // The state is keyed by the query generation so stale rows disappear as soon as access is rechecked.
  val loaded = key(source, reload) {
    val state by produceState<CleanupLoad>(CleanupLoad.Loading) {
      value = try {
        val photos = readCleanupPhotos(source)
        onLedger { it.retainVisible(photos) }
        CleanupLoad.Available(photos)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        CleanupLoad.Unavailable
      }
    }
    state
  }
  BackHandler(enabled = reviewing || binOpen, onBack = ::back)
  val page = if (binOpen) "bin" else if (reviewing) "review" else "desk"
  val photosFromQuery = (loaded as? CleanupLoad.Available)?.photos
  val reviewPhotos = remember(photosFromQuery) { cleanupReviewPhotos(photosFromQuery.orEmpty()) }
  val binPhotos = remember(ledger, photosFromQuery) { ledger.binPhotos(photosFromQuery.orEmpty()) }
  val batch = if (binOpen && Build.VERSION.SDK_INT >= 30) binPhotos.take(DeleteBatchLimit) else emptyList()
  val requestDeletion = rememberBinDeletion(
    source = source,
    onDeleted = { deleted ->
      onLedger { it.removeDeleted(deleted) }
      onPhotosDeleted(deleted.mapTo(HashSet()) { it.id })
      lastMessage = if (deleted.size == 1) "Photo deleted." else "${deleted.size} photos deleted."
      reload += 1
    },
    onFailure = { message -> lastMessage = message; reload += 1 },
  )
  fun describeBytes(bytes: Long) = if (bytes > 0L) Formatter.formatFileSize(context, bytes) else "—"

  BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    PaperArrival(page, 10.dp) {
      key(page) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
          if (reviewing && !binOpen && loaded is CleanupLoad.Available) {
            val all = reviewPhotos
            val remaining = ledger.remaining(all)
            ReviewWorkspace(
              modifier = Modifier.fillMaxSize(), remaining = remaining, total = all.size,
              binCount = binPhotos.size, canUndo = ledger.marks.isNotEmpty(),
              caption = { photo -> photoDetails(photo, describeBytes(photo.estimatedBytes)) },
              onBack = ::back, onUndo = ::undo, onOpenBin = { lastMessage = null; binOpen = true },
              message = lastMessage,
              onChoice = { current, choice ->
                var accepted = false
                onLedger { previous ->
                  previous.decideTop(all, current.key, choice).also { updated ->
                    if (updated !== previous) {
                      accepted = true
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                      lastMessage = if (choice == ReviewChoice.Keep) "Marked to keep." else "Moved to the Recycle Bin."
                    }
                  }
                }
                if (!accepted) lastMessage = "Photo changed. Please try again."
                accepted
              },
            )
          } else LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item(key = "header") {
              val title = when {
                binOpen -> "Recycle Bin"
                reviewing -> "Review photos"
                else -> "Clean up"
              }
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (binOpen || reviewing) {
                    TextButton(onClick = ::back) { Text("Back") }
                  }
                  Text(
                    title, style = MaterialTheme.typography.headlineMedium, color = Ink,
                    modifier = Modifier.semantics {
                      if (reviewing && !binOpen) {
                        liveRegion = LiveRegionMode.Polite
                        lastMessage?.let { stateDescription = it }
                      }
                    },
                  )
                }
                // Keep the live region present so a new message can be spoken without moving focus.
                Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                  lastMessage?.takeIf { !reviewing || binOpen }?.let { message ->
                    PaperArrival(message, 5.dp, Modifier.fillMaxWidth()) {
                      Text(message, color = Ink, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.background(SkyTint, ButtonShape).padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                  }
                }
              }
            }

            if (selectedOnly && !reviewing && !binOpen) item(key = "selected_photos") {
              DeskPanel {
                Text("Reviewing the photos you shared with Seeq.", color = Ink)
              }
            }

            when (loaded) {
              CleanupLoad.Loading -> item(key = "loading") {
                DeskPanel {
                  if (animateMotion) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = Mist)
                  Text("Reading available photo details…", color = Ink)
                }
              }
              CleanupLoad.Unavailable -> item(key = "error") {
                DeskPanel {
                  Text("Couldn’t read the available photos.", color = Ink)
                  OutlinedButton(onClick = { reload += 1 }) { Text("Try again") }
                }
              }
              is CleanupLoad.Available -> {
                when {
                  binOpen -> {
                    item(key = "bin_summary") {
                      DeskPanel {
                        Text(
                          if (binPhotos.isEmpty()) "Recycle Bin is empty" else "${binPhotos.size} ready to review",
                          style = MaterialTheme.typography.titleLarge,
                          color = Ink,
                        )
                        Text(
                          if (binPhotos.isEmpty()) "Photos you clear during review appear here."
                          else "${describeBytes(totalKnownBytes(binPhotos))} selected. Photos stay in your library until you delete them.",
                          color = Ink,
                        )

                      }
                    }
                    items(binPhotos, key = { it.key.volume + ":" + it.key.id }) { photo ->
                      DeskPanel(
                        modifier = if (animateMotion) Modifier.animateItem(
                          fadeInSpec = null, placementSpec = BinRowPlacement, fadeOutSpec = null,
                        ) else Modifier,
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                          ReviewPhoto(
                            photo, modifier = Modifier.size(60.dp).clip(ButtonShape).background(Mist),
                            previewSize = 160, scale = ContentScale.Crop, announceFallback = false,
                          )
                          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(photo.name ?: "Unnamed photo", color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(photoDetails(photo, describeBytes(photo.estimatedBytes)), style = MaterialTheme.typography.bodySmall, color = Ink)
                          }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          TextButton(onClick = {
                            onLedger { previous ->
                              previous.restore(photo.key).also { if (it !== previous) lastMessage = "Photo restored to review." }
                            }
                          }) { Text("Restore") }
                          if (Build.VERSION.SDK_INT < 30) {
                            TextButton(onClick = { requestDeletion(listOf(photo)) }) { Text("Delete permanently") }
                          }
                        }
                      }
                    }
                  }
                  else -> {
                    val remaining = ledger.remaining(reviewPhotos)
                    item(key = "review") {
                      DeskPanel {
                        Text(
                          if (remaining.isEmpty()) "You're caught up" else "${remaining.size} photos to review",
                          style = MaterialTheme.typography.titleLarge,
                          color = Ink,
                        )
                        Text("Keep what matters. Move the rest to the Recycle Bin, where you can still restore it.", color = Graphite)
                        if (remaining.isNotEmpty()) {
                          InkButton("Start review", modifier = Modifier.fillMaxWidth(), onClick = {
                            lastMessage = null
                            reviewing = true
                          })
                        }
                        DeskButton("Recycle Bin (${binPhotos.size})", modifier = Modifier.fillMaxWidth(), onClick = {
                          lastMessage = null
                          binOpen = true
                        })
                        if (remaining.isEmpty() && ledger.marks.isNotEmpty()) {
                          TextButton(onClick = ::undo) { Text("Undo last choice") }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
          if (batch.isNotEmpty()) {
            InkButton(
              text = "Delete ${batch.size} permanently",
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
              onClick = { requestDeletion(batch) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DeskPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Column(
    modifier = modifier.fillMaxWidth().glass().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) { content() }
}

@Composable
private fun DesktopReceipt(eyebrow: String, title: String, supporting: String, complete: Boolean = false) {
  if (complete) {
    PaperArrival(title, 9.dp, cue = MotionCue.Receipt) {
      DeskPanel {
        EyeMark(Modifier.size(48.dp), EyeMode.Success)
        EyebrowText(eyebrow)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Ink,
          modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(supporting, style = MaterialTheme.typography.bodyMedium, color = Ink)
      }
    }
  } else {
    DeskPanel {
      EyebrowText(eyebrow)
      Text(title, style = MaterialTheme.typography.headlineSmall, color = Ink)
      Text(supporting, style = MaterialTheme.typography.bodyMedium, color = Ink)
    }
  }
}

@Composable
private fun DeskButton(
  label: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  primary: Boolean = false,
  onClick: () -> Unit,
) {
  if (primary) InkButton(label, onClick, modifier, enabled)
  else QuietButton(label, onClick, modifier, enabled)
}

/** Review actions and the back affordance remain on-screen; the deck consumes only remaining height. */
@Composable
internal fun ReviewWorkspace(
  modifier: Modifier, remaining: List<CleanupPhoto>, total: Int, binCount: Int,
  canUndo: Boolean, caption: (CleanupPhoto) -> String, message: String?,
  onBack: () -> Unit, onUndo: () -> Unit, onOpenBin: () -> Unit,
  onChoice: (CleanupPhoto, ReviewChoice) -> Boolean,
) {
  Column(modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      TextButton(onClick = onBack) { Text("Back") }
      Text("Review photos", style = MaterialTheme.typography.headlineSmall, color = Ink,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val reviewed = (total - remaining.size).coerceAtLeast(0)
    val fraction by androidx.compose.animation.core.animateFloatAsState(
      reviewed.toFloat() / total.coerceAtLeast(1),
      if (motionEnabled()) PaperMotion.settle else androidx.compose.animation.core.snap(),
      label = "Photos reviewed",
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically) {
      Text("$reviewed of $total reviewed", style = MaterialTheme.typography.labelLarge, color = Ink,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
      Text("$binCount in bin", style = MaterialTheme.typography.labelMedium, color = Graphite)
    }
    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = ActionBlue, trackColor = Mist)
    if (remaining.isEmpty()) {
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        DesktopReceipt("Review desk", if (total == 0) "No photos to review" else "Review complete",
          if (binCount > 0) "Open the Recycle Bin to review the photos you cleared." else "You’re all caught up.",
          complete = total > 0)
      }
    } else {
      val photo = remaining.first()
      key(photo.key) {
        ReviewDeck(photo, caption(photo), Modifier.weight(1f).fillMaxWidth(),
          onChoice = { onChoice(photo, it) })
      }
    }
    // The footer stays outside the gesture region, even on short screens.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      DeskButton("Undo", enabled = canUndo, modifier = Modifier.weight(1f), onClick = onUndo)
      DeskButton("Recycle Bin ($binCount)", modifier = Modifier.weight(1f),
        primary = remaining.isEmpty() && binCount > 0, onClick = onOpenBin)
    }
    // Keep acknowledgement accessible without changing the height of the controls.
    Text(message ?: "Swipe left to bin · right to keep", style = MaterialTheme.typography.bodySmall, color = Graphite,
      maxLines = 1, overflow = TextOverflow.Ellipsis,
      modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
  }
}

@Composable
private fun ReviewDeck(
  photo: CleanupPhoto,
  caption: String,
  modifier: Modifier = Modifier,
  onChoice: (ReviewChoice) -> Boolean,
) {
  val scope = rememberCoroutineScope()
  val reduced = !motionEnabled()
  val view = LocalView.current
  var committing by remember(photo.key) { mutableStateOf(false) }
  fun commit(choice: ReviewChoice) {
    if (committing) return
    committing = true
    if (!onChoice(choice)) committing = false
  }
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().testTag("review-deck")) {
      val width = with(LocalDensity.current) { maxWidth.toPx() }
      var offset by remember(photo.key) { mutableFloatStateOf(0f) }
      var armed by remember(photo.key) { mutableStateOf<ReviewChoice?>(null) }
      var rebound by remember(photo.key) { mutableStateOf<kotlinx.coroutines.Job?>(null) }

      fun release(velocity: Float) {
        if (committing) return
        val choice = releaseDecision(offset, width, velocity)
        if (choice != null) {
          commit(choice)
        } else {
          armed = null
          rebound?.cancel()
          if (reduced) offset = 0f
          else rebound = scope.launch {
            animate(offset, 0f, animationSpec = PaperMotion.settle) { value, _ -> offset = value }
          }
        }
      }
      Box(Modifier.fillMaxSize().clipToBounds()) {
        Box(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 3.dp).glass())
        Box(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 7.dp).glass())
        PaperArrival(photo.key, 7.dp, Modifier.fillMaxSize()) {
          Box(
            Modifier.fillMaxSize().padding(top = 12.dp, bottom = 1.dp)
              .graphicsLayer {
                translationX = if (reduced) 0f else offset
                rotationZ = if (reduced || width <= 0f) 0f else (offset / width * 9f).coerceIn(-9f, 9f)
              }.clip(CardShape).background(Mist).border(1.dp, Hairline, CardShape)
              .draggable(
                state = rememberDraggableState { delta ->
                  if (!committing && width > 0f) {
                    rebound?.cancel()
                    offset = (offset + delta).coerceIn(-width, width)
                    val eligible = swipeDecision(offset, width)
                    if (eligible != null && eligible != armed)
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    armed = eligible
                  }
                },
                orientation = Orientation.Horizontal,
                enabled = !committing,
                onDragStarted = { rebound?.cancel() },
                onDragStopped = { velocity -> release(velocity) },
              ),
          ) {
            ReviewPhoto(photo, Modifier.fillMaxSize().padding(2.dp), previewSize = 1280)
            if (width > 0f && abs(offset) > width * .08f) {
              val choice = if (offset > 0f) "keep" else "move to bin"
              Text(if (armed != null) "Release to $choice" else "Swipe to $choice",
                style = Label, color = Paper,
                modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
                  .background(if (armed != null) ActionBlue else Ink.copy(alpha = .85f), ButtonShape)
                  .padding(horizontal = 12.dp, vertical = 8.dp))
            }
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      DeskButton("Move to bin", modifier = Modifier.weight(1f), enabled = !committing, onClick = { commit(ReviewChoice.Clear) })
      DeskButton("Keep", modifier = Modifier.weight(1f), enabled = !committing, primary = true, onClick = { commit(ReviewChoice.Keep) })
    }
    Text(photo.name ?: "Unnamed photo", style = MaterialTheme.typography.titleMedium, color = Ink,
      maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(caption, style = MaterialTheme.typography.bodySmall, color = Graphite, maxLines = 1,
      overflow = TextOverflow.Ellipsis)
  }
}

private sealed interface ThumbnailLoad {
  data object Loading : ThumbnailLoad
  data object Unavailable : ThumbnailLoad
  data class ImageReady(val bitmap: ImageBitmap) : ThumbnailLoad
}

@Composable
private fun ReviewPhoto(
  photo: CleanupPhoto,
  modifier: Modifier,
  previewSize: Int = 720,
  scale: ContentScale = ContentScale.Fit,
  announceFallback: Boolean = true,
) {
  val context = LocalContext.current
  val thumb by produceState<ThumbnailLoad>(ThumbnailLoad.Loading, photo.key) {
    value = try {
      val bitmap = withContext(Dispatchers.IO) {
        context.contentResolver.loadThumbnail(photo.uri, Size(previewSize, previewSize), null).asImageBitmap()
      }
      ThumbnailLoad.ImageReady(bitmap)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      ThumbnailLoad.Unavailable
    }
  }
  Box(modifier, contentAlignment = Alignment.Center) {
    when (val image = thumb) {
      ThumbnailLoad.Loading -> { if (announceFallback) Text("Loading preview…", color = Ink) }
      ThumbnailLoad.Unavailable -> { if (announceFallback) Text("Preview unavailable", color = Ink) }
      is ThumbnailLoad.ImageReady -> Image(
        image.bitmap,
        contentDescription = if (announceFallback) "Photo preview" else null,
        contentScale = scale,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

private fun photoDetails(photo: CleanupPhoto, size: String): String {
  val date = if (photo.takenMs > 0L) DateFormat.getDateInstance().format(Date(photo.takenMs)) else "Unknown date"
  return date + " · " + size
}
