package com.example.locallens.ui.main

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.ImageDecoder
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import com.example.locallens.ui.theme.EyeMark
import com.example.locallens.ui.theme.EyeMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.glass
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import com.example.locallens.ui.theme.PillShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.uri
import com.example.locallens.ui.theme.QuietButton
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperMotion
import com.example.locallens.ui.theme.motionEnabled
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface PreviewImage {
  data object Loading : PreviewImage
  data object Unavailable : PreviewImage
  data class Ready(val bitmap: ImageBitmap) : PreviewImage
}

@Composable
internal fun PhotoPreview(
  record: PhotoRecord, onDismiss: () -> Unit,
  positionLabel: String? = null, onPrevious: (() -> Unit)? = null, onNext: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val image by produceState<PreviewImage>(PreviewImage.Loading, record.id) {
    value = withContext(Dispatchers.IO) {
      try {
        val source = ImageDecoder.createSource(context.contentResolver, record.uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          val size = info.size
          val scale = (1920f / maxOf(size.width, size.height)).coerceAtMost(1f)
          decoder.setTargetSize(
            (size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1),
          )
        }
        PreviewImage.Ready(bitmap.asImageBitmap())
      } catch (_: IOException) {
        PreviewImage.Unavailable
      } catch (_: SecurityException) {
        PreviewImage.Unavailable
      }
    }
  }
  var failed by remember(record.id) { mutableStateOf(false) }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Surface(Modifier.fillMaxSize(), color = Color(0xFF08111E), contentColor = Paper) {
      Column(Modifier.fillMaxSize().safeDrawingPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).glass(PillShape).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          EyeMark(Modifier.size(30.dp))
          Text(
            DateFormat.getDateInstance().format(Date(record.takenMs)),
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            modifier = Modifier.weight(1f).semantics { heading() },
          )
          QuietButton("Close", onClick = onDismiss)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(CardShape), contentAlignment = Alignment.Center) {
          when (val loaded = image) {
            is PreviewImage.Ready -> PaperArrival(record.id, 12.dp, Modifier.fillMaxSize()) {
              ZoomablePhoto(
                bitmap = loaded.bitmap,
                contentDescription = "Photo from ${DateFormat.getDateInstance().format(Date(record.takenMs))}",
                modifier = Modifier.fillMaxSize(),
                )
            }
            PreviewImage.Loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
              EyeMark(Modifier.size(76.dp), EyeMode.Searching)
              Text("Loading photo", color = Paper, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            PreviewImage.Unavailable -> Text("Photo preview unavailable", color = Paper, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
          }
        }
        record.searchEvidence?.let {
          Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).glass(CardShape).padding(14.dp))
        }
        if (failed) {
          Text(
            "Couldn't open the photo in another app.",
            modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
          )
        }
        if (positionLabel != null) {
          Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onPrevious?.invoke() }, enabled = onPrevious != null) { Text("Previous", color = if (onPrevious != null) Paper else Paper.copy(alpha = .4f)) }
            Text(positionLabel, color = Paper, style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { onNext?.invoke() }, enabled = onNext != null) { Text("Next", color = if (onNext != null) Paper else Paper.copy(alpha = .4f)) }
          }
        }
        QuietButton(
          text = "Open in gallery",
          onClick = {
            val intent = Intent(Intent.ACTION_VIEW)
              .setDataAndType(record.uri, "image/*")
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            failed = try {
              context.startActivity(intent)
              false
            } catch (_: ActivityNotFoundException) {
              true
            } catch (_: SecurityException) {
              true
            }
          },
          modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun ZoomablePhoto(bitmap: ImageBitmap, contentDescription: String, modifier: Modifier = Modifier) {
  val scope = rememberCoroutineScope()
  val animateMotion = motionEnabled()
  var viewport by remember { mutableStateOf(IntSize.Zero) }
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var zoomAnimation by remember { mutableStateOf<Job?>(null) }

  fun limit(offset: Offset, zoom: Float): Offset {
    val fitted = minOf(viewport.width.toFloat() / bitmap.width, viewport.height.toFloat() / bitmap.height)
    val maxX = ((bitmap.width * fitted * zoom - viewport.width) / 2f).coerceAtLeast(0f)
    val maxY = ((bitmap.height * fitted * zoom - viewport.height) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
  }

  fun toggleZoom(at: Offset) {
    zoomAnimation?.cancel()
    val fromScale = scale
    val fromOffset = offset
    val targetScale = if (scale > 1.01f) 1f else 2.5f
    val targetOffset = limit(fromOffset + (fromOffset - at) * (targetScale / fromScale - 1f), targetScale)
    if (!animateMotion) {
      scale = targetScale
      offset = targetOffset
      return
    }
    zoomAnimation = scope.launch {
      animate(0f, 1f, animationSpec = PaperMotion.arrive) { fraction, _ ->
        scale = fromScale + (targetScale - fromScale) * fraction
        offset = limit(fromOffset + (targetOffset - fromOffset) * fraction, scale)
      }
    }
  }

  Box(
    modifier.clipToBounds().onSizeChanged { size ->
      viewport = size
      offset = limit(offset, scale)
    }.pointerInput(bitmap) {
      detectTransformGestures(panZoomLock = true) { centroid, pan, zoom, _ ->
        if (zoom != 1f || scale > 1f) {
          zoomAnimation?.cancel()
          val next = (scale * zoom).coerceIn(1f, 4f)
          val at = centroid - Offset(size.width / 2f, size.height / 2f)
          offset = limit(offset + pan + (offset - at) * (next / scale - 1f), next)
          scale = next
        }
      }
    }.pointerInput(bitmap, animateMotion) {
      detectTapGestures(onDoubleTap = { tap ->
        toggleZoom(tap - Offset(size.width / 2f, size.height / 2f))
      })
    }.semantics(mergeDescendants = true) {
      customActions = listOf(CustomAccessibilityAction(if (scale > 1.01f) "Reset zoom" else "Zoom in") {
        toggleZoom(Offset.Zero)
        true
      })
    },
  ) {
    Image(
      bitmap = bitmap,
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      modifier = Modifier.matchParentSize().graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationX = offset.x
        translationY = offset.y
      },
    )
  }
}
