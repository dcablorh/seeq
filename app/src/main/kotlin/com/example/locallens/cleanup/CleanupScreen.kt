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
  var settlingCard by remember { mutableStateOf<CleanupPhotoKey?>(null) }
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
    settlingCard = null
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
    val photoHeight = (maxHeight - 150.dp).coerceIn(150.dp, 560.dp)
    PaperArrival(page, 10.dp) {
      key(page) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
          LazyColumn(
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
                  reviewing -> {
                    val all = reviewPhotos
                    val remaining = ledger.remaining(all)
                    val busy = remaining.firstOrNull()?.key?.let { it == settlingCard } == true
                    if (remaining.isEmpty()) {
                      item(key = "end") {
                        DesktopReceipt(
                          eyebrow = "Review desk",
                          title = if (all.isEmpty()) "No photos to review" else "Review complete",
                          supporting = when {
                            binPhotos.isNotEmpty() -> "Open the Recycle Bin to review the photos you cleared."
                            all.isNotEmpty() -> "You’re all caught up."
                            selectedOnly -> "None of the photos you’ve shared match this deck."
                            else -> "No screenshots or large photos were found."
                          },
                        )
                      }
                    } else {
                      val current = remaining.first()
                      item(key = current.key.volume + ":" + current.key.id) {
                        ReviewDeck(
                          photo = current,
                          caption = photoDetails(current, describeBytes(current.estimatedBytes)),
                          maxPhotoHeight = photoHeight,
                          remaining = remaining.size,
                          total = all.size,
                          onSettling = { active ->
                            if (active) settlingCard = current.key
                            else if (settlingCard == current.key) settlingCard = null
                          },
                          onChoice = { choice ->
                            onLedger { previous ->
                              previous.decideTop(all, current.key, choice).also { updated ->
                                if (updated !== previous) {
                                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                  lastMessage = when (choice) {
                                    ReviewChoice.Keep -> "Marked to keep."
                                    ReviewChoice.Clear -> "Moved to the Recycle Bin."
                                  }
                                }
                              }
                            }
                          },
                        )
                      }
                    }
                    item(key = "deck_footer") {
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DeskButton("Undo", enabled = !busy && ledger.marks.isNotEmpty(), modifier = Modifier.weight(1f),
                          onClick = ::undo)
                        DeskButton("Recycle Bin (${binPhotos.size})", enabled = !busy, modifier = Modifier.weight(1f),
                          primary = remaining.isEmpty() && binPhotos.isNotEmpty(), onClick = { lastMessage = null; binOpen = true })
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

@Composable
private fun ReviewDeck(
  photo: CleanupPhoto,
  caption: String,
  maxPhotoHeight: Dp,
  remaining: Int,
  total: Int,
  onSettling: (Boolean) -> Unit,
  onChoice: (ReviewChoice) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val reduced = !motionEnabled()
  val view = LocalView.current
  Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    val reviewed = (total - remaining).coerceAtLeast(0)
    val fraction by androidx.compose.animation.core.animateFloatAsState(
      reviewed.toFloat() / total.coerceAtLeast(1),
      if (reduced) androidx.compose.animation.core.snap() else PaperMotion.settle,
      label = "Photos reviewed",
    )
    Text("$reviewed of $total reviewed", style = MaterialTheme.typography.labelLarge, color = Ink)
    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = ActionBlue, trackColor = Mist)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val width = with(LocalDensity.current) { maxWidth.toPx() }
      var offset by remember(photo.key) { mutableFloatStateOf(0f) }
      var moving by remember(photo.key) { mutableStateOf(false) }
      var armed by remember(photo.key) { mutableStateOf<ReviewChoice?>(null) }

      suspend fun settle(choice: ReviewChoice?, velocity: Float = 0f) {
        if (moving) return
        moving = true
        onSettling(true)
        try {
          if (!reduced) {
            val target = when (choice) {
              ReviewChoice.Keep -> width * 1.16f
              ReviewChoice.Clear -> -width * 1.16f
              else -> 0f
            }
            val spec = if (choice == ReviewChoice.Keep || choice == ReviewChoice.Clear)
              tween<Float>(PaperMotion.CardMs, easing = FastOutLinearInEasing)
            else PaperMotion.settle
            animate(
              initialValue = offset, targetValue = target,
              initialVelocity = if (choice == null) velocity.coerceIn(-width * 4, width * 4) else 0f,
              animationSpec = spec,
            ) { value, _ -> offset = value }
          }
          offset = 0f
          if (choice != null) onChoice(choice)
        } finally {
          armed = null
          moving = false
          onSettling(false)
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(max = maxPhotoHeight).aspectRatio(.78f).clipToBounds()) {
          Box(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 7.dp).glass())
          Box(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 12.dp).graphicsLayer {
            val lift = if (reduced || width <= 0f) 0f else (abs(offset) / width).coerceIn(0f, 1f)
            scaleX = 1f + 0.025f * lift
            translationY = -4.dp.toPx() * lift
          }.glass())
          PaperArrival(photo.key, 7.dp, Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(top = 19.dp, bottom = 1.dp)
                .graphicsLayer {
                  translationX = if (reduced) 0f else offset
                  scaleX = if (reduced || width <= 0f) 1f else 1f - .06f * (abs(offset) / width).coerceAtMost(1f)
                  scaleY = scaleX
                  rotationZ = if (reduced || width <= 0f) 0f else (offset / width * 11f).coerceIn(-11f, 11f)
                }
                .clip(CardShape)
                .background(Mist)
                .border(1.dp, Hairline, CardShape)
                .draggable(
                  state = rememberDraggableState { delta ->
                    if (!moving && width > 0f) {
                      offset = (offset + delta).coerceIn(-width, width)
                      val current = swipeDecision(offset, width)
                      if (current != null && current != armed) {
                        armed = current
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                      } else if (abs(offset) < width * .18f) {
                        armed = null
                      }
                    }
                  },
                  orientation = Orientation.Horizontal,
                  onDragStopped = { velocity -> settle(swipeDecision(offset, width), velocity) },
                ),
            ) {
              key(photo.key) {
                ReviewPhoto(photo, modifier = Modifier.fillMaxSize().padding(2.dp), previewSize = 1280)
              }
              if (width > 0f && abs(offset) > width * 0.1f) {
                val willKeep = offset > 0f
                Text(
                  if (willKeep) "Keep" else "Move to bin",
                  style = Label,
                  color = Ink,
                  modifier = Modifier.align(if (willKeep) Alignment.TopStart else Alignment.TopEnd)
                    .padding(12.dp).graphicsLayer {
                      val pull = (abs(offset) / width * 4f).coerceIn(0f, 1f)
                      alpha = if (reduced) 1f else pull
                      scaleX = if (reduced) 1f else .82f + .18f * pull
                      scaleY = scaleX
                    }.glass(ButtonShape).padding(horizontal = 16.dp, vertical = 12.dp),
                )
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DeskButton("Move to bin", modifier = Modifier.weight(1f), enabled = !moving,
            onClick = { scope.launch { settle(ReviewChoice.Clear) } })
          DeskButton("Keep", modifier = Modifier.weight(1f), enabled = !moving, primary = true,
            onClick = { scope.launch { settle(ReviewChoice.Keep) } })
        }
      }
    }
    Text(photo.name ?: "Unnamed photo", style = MaterialTheme.typography.titleMedium, color = Ink,
      maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(caption, style = MaterialTheme.typography.bodySmall, color = Ink,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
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
