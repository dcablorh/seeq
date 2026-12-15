package com.example.locallens.index

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.uri
import com.example.locallens.graph
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Separate from the visual index: existing CLIP embeddings are unaffected. */
class OcrWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
    val graph = applicationContext.graph
    val token = graph.ocr.session() ?: return@withContext Result.success()
    try {
      val accessible = graph.gallery.listImages()
      val revisions = graph.ocr.revisions(token, accessible.mapTo(HashSet()) { it.id })
      val pending = accessible.filter { revisions[it.id] != it.modifiedMs }
      if (pending.isEmpty()) return@withContext Result.success()
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      var processed = 0
      var wrote = false
      val deadline = android.os.SystemClock.elapsedRealtime() + 120_000L
      try {
        for (photo in pending) {
          ensureActive()
          if (graph.ocr.session() != token) return@withContext Result.success()
          if (processed >= MAX_BATCH || android.os.SystemClock.elapsedRealtime() >= deadline) break
          val bitmap = decode(photo)
          if (bitmap != null) {
            try {
              // Wait for ML Kit to finish with its bitmap before recycling it, even on cancellation.
              val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
              ensureActive()
              graph.ocr.add(token, photo, result.text)
              wrote = true
            } catch (canceled: CancellationException) {
              throw canceled
            } catch (_: java.util.concurrent.ExecutionException) {
              // Per-photo failure is left unindexed, never recorded as "no text".
            } finally { bitmap.recycle() }
          }
          processed++
        }
      } finally { recognizer.close() }
      // Continue only after making progress; a consistently unreadable batch won't retry forever.
      if (processed < pending.size && wrote) Result.retry() else Result.success()
    } catch (canceled: CancellationException) {
      throw canceled
    } catch (_: Exception) {
      Result.failure()
    }
  }

  private fun decode(photo: PhotoRecord): Bitmap? = try {
    val source = ImageDecoder.createSource(applicationContext.contentResolver, photo.uri)
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
      val width = info.size.width
      val height = info.size.height
      val scale = (MAX_EDGE.toFloat() / maxOf(width, height)).coerceAtMost(1f)
      decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
      decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
  } catch (_: java.io.IOException) {
    null
  } catch (_: SecurityException) {
    null
  }

  private companion object {
    const val MAX_EDGE = 1536
    const val MAX_BATCH = 250
  }
}