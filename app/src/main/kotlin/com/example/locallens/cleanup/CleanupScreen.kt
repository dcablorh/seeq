package com.example.locallens.cleanup

import android.os.CancellationSignal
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.locallens.ui.hasSelectedPhotoAccess
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.FinderMark
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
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

private val StackBlue = Color(0xFFDCE8FF)
private val StackLime = Color(0xFFE0F2AD)
private val StackPeach = Color(0xFFF9DEC8)
private val PaperMotionQueuePlacement = spring<IntOffset>(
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
) {
  val context = LocalContext.current
  val view = LocalView.current
  val source = remember(context) { CleanupMediaSource(context.contentResolver) }
  var reload by remember { mutableIntStateOf(0) }
  var group by remember { mutableStateOf<CleanupGroup?>(null) }
  var queueOpen by remember { mutableStateOf(false) }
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
    if (queueOpen) queueOpen = false else group = null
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
  BackHandler(enabled = group != null || queueOpen, onBack = ::back)
  val page = if (queueOpen) "queue" else group?.name ?: "desk"
  val photosFromQuery = (loaded as? CleanupLoad.Available)?.photos
  val decks = remember(photosFromQuery) {
    photosFromQuery?.let { photos -> CleanupGroup.entries.associateWith { cleanupGroup(photos, it) } }.orEmpty()
  }
  fun describeBytes(bytes: Long) = if (bytes > 0L) Formatter.formatFileSize(context, bytes) else "—"

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    PaperArrival(page, 10.dp) {
      key(page) {
        LazyColumn(
          modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
          contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "header") {
            val title = when {
              queueOpen -> "Review queue"
              group != null -> group!!.label
              else -> "Review desk"
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              if (queueOpen || group != null) {
                TextButton(onClick = ::back) { Text("Back") }
              }
              EyebrowText("Seeq / Tool 02")
              Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink)
              Text(
                when {
                  queueOpen -> "A temporary list, not Trash. Your photos are unchanged."
                  group != null -> "Swipe right to keep or left to queue. Nothing is deleted."
                  else -> "Tidy at your pace. Only photos you’ve allowed are shown."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
              )
              // Keep the live region present so a new message can be spoken without moving focus.
              Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                lastMessage?.let { message ->
                  PaperArrival(message, 5.dp, Modifier.fillMaxWidth()) {
                    Text(message, color = Ink, style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.background(StackBlue, ButtonShape).padding(horizontal = 10.dp, vertical = 6.dp))
                  }
                }
              }
            }
          }

          if (selectedOnly) item(key = "selected_photos") {
            DeskPanel {
              EyebrowText("Selected photos only")
              Text("Android is showing Seeq only the photos you’ve shared. You can change access in Android settings.", color = Ink)
            }
          }

          when (val data = loaded) {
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
              val photos = data.photos
              val queued = ledger.queued(photos)
              when {
                queueOpen -> {
                  item(key = "queue_summary") {
                    DesktopReceipt(
                      eyebrow = "Staged only",
                      title = queued.size.toString() + " queued",
                      supporting = if (queued.isEmpty()) "Queue photos from a deck to review them here."
                        else "Listed size: " + describeBytes(totalKnownBytes(queued)) + ". No storage has been reclaimed.",
                    )
                  }
                  items(queued, key = { it.key.volume + ":" + it.key.id }) { photo ->
                    DeskPanel(
                      modifier = if (animateMotion) Modifier.animateItem(
                        fadeInSpec = null, placementSpec = PaperMotionQueuePlacement, fadeOutSpec = null,
                      ) else Modifier,
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReviewPhoto(
                          photo, modifier = Modifier.size(52.dp).clip(ButtonShape).background(Mist),
                          previewSize = 160, scale = ContentScale.Crop, announceFallback = false,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                          EyebrowText("Queued photo")
                          Text(photo.name ?: "Unnamed photo", color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                          Text(photoDetails(photo, describeBytes(photo.estimatedBytes)), style = MaterialTheme.typography.bodySmall, color = Ink)
                        }
                      }
                      TextButton(onClick = {
                        onLedger { previous ->
                          previous.removeQueued(photo.key).also { if (it !== previous) lastMessage = "Removed from queue." }
                        }
                      }) { Text("Remove from queue") }
                    }
                  }
                  if (ledger.marks.isNotEmpty()) item(key = "queue_undo") {
                    DeskButton("Undo last choice", onClick = ::undo)
                  }
                }
                group != null -> {
                  val selectedGroup = group!!
                  val all = decks[selectedGroup].orEmpty()
                  val remaining = ledger.remaining(all)
                  val busy = remaining.firstOrNull()?.key?.let { it == settlingCard } == true
                  if (remaining.isEmpty()) {
                    item(key = "end") {
                      DesktopReceipt(
                        eyebrow = "Review desk",
                        title = if (all.isEmpty()) "No photos in this deck" else "Deck complete",
                        supporting = when {
                          all.isNotEmpty() -> "Your choices are temporary. No files were changed."
                          selectedOnly -> "None of the photos you’ve shared match this deck."
                          else -> "This deck only uses MediaStore details from photos currently available to Seeq."
                        },
                      )
                    }
                  } else {
                    val current = remaining.first()
                    item(key = current.key.volume + ":" + current.key.id) {
                      ReviewDeck(
                        photo = current,
                        caption = photoDetails(current, describeBytes(current.estimatedBytes)),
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
                                  ReviewChoice.Queue -> "Added to review queue."
                                  ReviewChoice.Skip -> "Skipped for this pass."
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
                      DeskButton("Queue (" + queued.size + ")", enabled = !busy, modifier = Modifier.weight(1f),
                        onClick = { lastMessage = null; queueOpen = true })
                    }
                  }
                }
                else -> {
                  item(key = "desk_intro") {
                    DesktopReceipt(
                      eyebrow = "On-device / Read only",
                      title = "Make room for the good stuff.",
                      supporting = "Sort accessible photos into a temporary review queue. No uploads, no deletion.",
                    )
                  }
                  val screens = ledger.remaining(decks[CleanupGroup.Screenshots].orEmpty())
                  val large = ledger.remaining(decks[CleanupGroup.LargePhotos].orEmpty())
                  item(key = "screens") {
                    DeckTile("01 / Saved screens", "Screenshots", screens.size.toString() + " to review", StackBlue) {
                      group = CleanupGroup.Screenshots
                    }
                  }
                  item(key = "large") {
                    DeckTile("02 / 8 MB and up", "Large photos",
                      large.size.toString() + " to review · " + describeBytes(totalKnownBytes(large)), StackLime) {
                      group = CleanupGroup.LargePhotos
                    }
                  }
                  item(key = "queue_entry") {
                    DeckTile("03 / Nothing deleted", "Review queue", queued.size.toString() + " queued this session", StackPeach) {
                      queueOpen = true
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeskPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Column(
    modifier = modifier.fillMaxWidth().background(Paper, CardShape).border(1.dp, Hairline, CardShape).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) { content() }
}

@Composable
private fun DesktopReceipt(eyebrow: String, title: String, supporting: String, complete: Boolean = false) {
  if (complete) {
    PaperArrival(title, 9.dp, cue = MotionCue.Receipt) {
      DeskPanel {
        FinderMark(tint = StackLime, checked = true)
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
private fun DeckTile(eyebrow: String, title: String, supporting: String, color: Color, onClick: () -> Unit) {
  Button(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Ink),
    shape = CardShape,
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      EyebrowText(eyebrow)
      Text(title, style = MaterialTheme.typography.titleLarge)
      Text(supporting, style = MaterialTheme.typography.bodySmall)
    }
    Text("↗", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
  }
}

@Composable
private fun DeskButton(
  label: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp),
    enabled = enabled,
    shape = ButtonShape,
    contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink, containerColor = Paper),
  ) { Text(label) }
}

@Composable
private fun ReviewDeck(
  photo: CleanupPhoto,
  caption: String,
  remaining: Int,
  total: Int,
  onSettling: (Boolean) -> Unit,
  onChoice: (ReviewChoice) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val reduced = !motionEnabled()
  Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    EyebrowText("Remaining / " + remaining + " of " + total)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().aspectRatio(1.08f).clipToBounds()) {
      val width = with(LocalDensity.current) { maxWidth.toPx() }
      var offset by remember(photo.key) { mutableFloatStateOf(0f) }
      var moving by remember(photo.key) { mutableStateOf(false) }

      suspend fun settle(choice: ReviewChoice?) {
        if (moving) return
        moving = true
        onSettling(true)
        try {
          if (!reduced) {
            val target = when (choice) {
              ReviewChoice.Keep -> width * 1.16f
              ReviewChoice.Queue -> -width * 1.16f
              else -> 0f
            }
            val spec = if (choice == ReviewChoice.Keep || choice == ReviewChoice.Queue)
              tween<Float>(PaperMotion.CardMs, easing = FastOutLinearInEasing)
            else PaperMotion.settle
            animate(initialValue = offset, targetValue = target, animationSpec = spec) { value, _ -> offset = value }
          }
          offset = 0f
          if (choice != null) onChoice(choice)
        } finally {
          moving = false
          onSettling(false)
        }
      }

      Box(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 7.dp).background(StackBlue, CardShape))
      Box(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 12.dp).graphicsLayer {
        val lift = if (reduced || width <= 0f) 0f else (abs(offset) / width).coerceIn(0f, 1f)
        scaleX = 1f + 0.025f * lift
        translationY = -4.dp.toPx() * lift
      }.background(StackLime, CardShape))
      PaperArrival(photo.key, 7.dp, Modifier.fillMaxSize()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(top = 19.dp, bottom = 1.dp)
            .graphicsLayer {
              translationX = if (reduced) 0f else offset
              rotationZ = if (reduced || width <= 0f) 0f else (offset / width * 11f).coerceIn(-11f, 11f)
            }
            .clip(CardShape)
            .background(Mist)
            .border(1.dp, Hairline, CardShape)
            .draggable(
              state = rememberDraggableState { delta ->
                if (!moving && width > 0f) offset = (offset + delta).coerceIn(-width, width)
              },
              orientation = Orientation.Horizontal,
              onDragStopped = { settle(swipeDecision(offset, width)) },
            ),
        ) {
          key(photo.key) {
            ReviewPhoto(photo, modifier = Modifier.fillMaxSize().padding(bottom = 56.dp).padding(8.dp))
          }
          if (width > 0f && abs(offset) > width * 0.1f) {
            val willKeep = offset > 0f
            Text(
              if (willKeep) "KEEP" else "QUEUE",
              style = Label,
              color = Ink,
              modifier = Modifier.align(if (willKeep) Alignment.TopStart else Alignment.TopEnd)
                .padding(12.dp).background(if (willKeep) StackLime else StackPeach, ButtonShape).padding(10.dp),
            )
          }
        }
      }
      // A fixed action rail keeps all gestures optional and does not move with the photo.
      Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DeskButton("Queue", modifier = Modifier.weight(1f), enabled = !moving,
          onClick = { scope.launch { settle(ReviewChoice.Queue) } })
        DeskButton("Skip", modifier = Modifier.weight(1f), enabled = !moving,
          onClick = { scope.launch { settle(ReviewChoice.Skip) } })
        DeskButton("Keep", modifier = Modifier.weight(1f), enabled = !moving,
          onClick = { scope.launch { settle(ReviewChoice.Keep) } })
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
