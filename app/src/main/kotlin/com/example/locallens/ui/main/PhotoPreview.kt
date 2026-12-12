package com.example.locallens.ui.main

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.uri
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.FinderMark
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperArrival
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface PreviewImage {
  data object Loading : PreviewImage
  data object Unavailable : PreviewImage
  data class Ready(val bitmap: ImageBitmap) : PreviewImage
}

/** Opens one locally accessible preview; leaving the app is a separate, explicit action. */
@Composable
internal fun PhotoPreview(record: PhotoRecord, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val image by produceState<PreviewImage>(PreviewImage.Loading, record.id) {
    value = withContext(Dispatchers.IO) {
      try {
        PreviewImage.Ready(context.contentResolver.loadThumbnail(record.uri, Size(720, 720), null).asImageBitmap())
      } catch (_: IOException) {
        PreviewImage.Unavailable
      } catch (_: SecurityException) {
        PreviewImage.Unavailable
      }
    }
  }
  var failed by remember(record.id) { mutableStateOf(false) }
  Dialog(onDismissRequest = onDismiss) {
    PaperArrival(record.id, 14.dp, cue = MotionCue.Focus) {
      Surface(Modifier.widthIn(max = 500.dp).fillMaxWidth(), shape = CardShape, color = Paper) {
        Column(
          Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FinderMark()
            Text("Photo preview", style = MaterialTheme.typography.titleLarge, color = Ink,
              modifier = Modifier.semantics { heading() })
          }
          Box(
            Modifier.fillMaxWidth().heightIn(max = 390.dp).aspectRatio(1f).clip(CardShape).background(Mist),
            contentAlignment = Alignment.Center,
          ) {
            when (val loaded = image) {
              is PreviewImage.Ready -> Image(
                bitmap = loaded.bitmap,
                contentDescription = "Photo from ${DateFormat.getDateInstance().format(Date(record.takenMs))}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize(),
              )
              PreviewImage.Loading -> Text("Loading photo…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
              PreviewImage.Unavailable -> Text("Photo preview unavailable", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
          }
          if (failed) Text("Couldn't open the photo in another app.", color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
          InkButton("Open in gallery", modifier = Modifier.fillMaxWidth(), onClick = {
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
          })
          OutlinedButton(onClick = onDismiss, shape = ButtonShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Close", color = Ink) }
        }
      }
    }
  }
}
