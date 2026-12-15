package com.example.locallens.cleanup

import android.app.Activity
import android.app.RecoverableSecurityException
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val DeleteBatchLimit = 2000

/** Launch the platform's delete confirmation only for the photos explicitly chosen in Seeq's bin. */
@Composable
internal fun rememberBinDeletion(
  source: CleanupMediaSource,
  onDeleted: (Set<CleanupPhotoKey>) -> Unit,
  onFailure: (String) -> Unit,
): (List<CleanupPhoto>) -> Unit {
  val resolver = LocalContext.current.contentResolver
  val scope = rememberCoroutineScope()
  var confirmation by remember { mutableStateOf<List<CleanupPhoto>>(emptyList()) }
  var pending by rememberSaveable { mutableStateOf<String?>(null) }
  var busy by remember { mutableStateOf(false) }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
    val request = pending
    pending = null
    if (result.resultCode != Activity.RESULT_OK || request == null) return@rememberLauncherForActivityResult

    val marks = decodeReviewLedger(request).marks
    if (marks.isEmpty()) return@rememberLauncherForActivityResult
    if (Build.VERSION.SDK_INT >= 30) {
      onDeleted(marks.mapTo(HashSet()) { it.key })
    } else {
      val photo = marks.singleOrNull()?.snapshot ?: return@rememberLauncherForActivityResult
      busy = true
      scope.launch {
        try {
          val deleted = withContext(Dispatchers.IO) {
            source.find(photo.uri) == photo && resolver.delete(photo.uri, null, null) > 0
          }
          if (deleted) onDeleted(setOf(photo.key)) else onFailure("This photo changed or is no longer available.")
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          onFailure("The photo could not be deleted.")
        } finally {
          busy = false
        }
      }
    }
  }

  fun beginDeletion(photos: List<CleanupPhoto>) {
    busy = true
    scope.launch {
      try {
        val unchanged = withContext(Dispatchers.IO) { photos.all { source.find(it.uri) == it } }
        if (!unchanged) {
          onFailure("Some photos changed or are no longer available. Review the bin again.")
          return@launch
        }
        if (Build.VERSION.SDK_INT >= 30) {
          val request = withContext(Dispatchers.IO) {
            MediaStore.createDeleteRequest(resolver, photos.map { it.uri })
          }
          pending = ReviewLedger(photos.map { ReviewMark(it.key, ReviewChoice.Clear) }).encode()
          launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } else {
          val photo = photos.single()
          try {
            val deleted = withContext(Dispatchers.IO) { resolver.delete(photo.uri, null, null) > 0 }
            if (deleted) onDeleted(setOf(photo.key)) else onFailure("The photo could not be deleted.")
          } catch (e: RecoverableSecurityException) {
            pending = ReviewLedger(listOf(ReviewMark(photo.key, ReviewChoice.Clear, photo))).encode()
            launcher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        pending = null
        onFailure("The photo deletion request could not be completed.")
      } finally {
        busy = false
      }
    }
  }

  if (confirmation.isNotEmpty()) {
    val photos = confirmation
    AlertDialog(
      onDismissRequest = { confirmation = emptyList() },
      title = { Text("Delete this photo?") },
      text = { Text("This permanently removes the photo from your device.") },
      dismissButton = { TextButton(onClick = { confirmation = emptyList() }) { Text("Cancel") } },
      confirmButton = {
        TextButton(onClick = {
          confirmation = emptyList()
          beginDeletion(photos)
        }) { Text("Delete permanently") }
      },
    )
  }
  return { photos ->
    if (!busy && pending == null && photos.isNotEmpty()) {
      if (Build.VERSION.SDK_INT >= 30) beginDeletion(photos.take(DeleteBatchLimit))
      else confirmation = photos.take(1)
    }
  }
}
