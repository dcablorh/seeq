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
      val pending = graph.ocr.pending(token, accessible)
      if (pending.isEmpty()) return@withContext Result.success()
      val budget = IndexBudget(applicationContext)
      val initial = budget.read()
      if (initial.pause) return@withContext Result.retry()
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      var processed = 0
      val deadline = android.os.SystemClock.elapsedRealtime() + 120_000L
      try {
        for (photo in pending) {
          ensureActive()
          if (graph.ocr.session() != token) return@withContext Result.success()
          val limits = budget.read()
          if (limits.pause || processed >= minOf(initial.batch, limits.batch) ||
            android.os.SystemClock.elapsedRealtime() >= deadline) break
          val bitmap = decode(photo)
          val recognized = if (bitmap != null) {
            try {
              // Wait for ML Kit to finish with its bitmap before recycling it, even on cancellation.
              val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
              result.text
            } catch (canceled: CancellationException) {
              throw canceled
            } catch (_: java.util.concurrent.ExecutionException) {
              null
            } finally { bitmap.recycle() }
          } else null
          ensureActive()
          graph.ocr.record(token, photo, recognized) { graph.gallery.isCurrent(photo) }
          processed++
        }
      } finally { recognizer.close() }
      if (processed < pending.size) Result.retry() else Result.success()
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
  }
}
