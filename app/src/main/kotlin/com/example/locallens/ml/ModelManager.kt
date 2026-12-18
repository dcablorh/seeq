package com.example.locallens.ml

import android.content.res.AssetManager
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Makes the APK's CLIP weights available as files for ONNX Runtime. */
class ModelManager(private val dir: File, private val assets: AssetManager) {
  val visionFile = File(dir, "clip-vit-b32-vision-q8.onnx")
  val textFile = File(dir, "clip-vit-b32-text-q8.onnx")

  fun isReady(): Boolean = visionFile.length() == VISION_BYTES && textFile.length() == TEXT_BYTES

  suspend fun install(onProgress: suspend (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create model storage")
    val total = VISION_BYTES + TEXT_BYTES
    var finished = 0L
    for ((target, expected) in listOf(visionFile to VISION_BYTES, textFile to TEXT_BYTES)) {
      if (target.length() == expected) {
        finished += expected
        continue
      }
      val part = File(dir, "${target.name}.installing")
      try {
        assets.open("clip/${target.name}").use { input ->
          part.outputStream().use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
              coroutineContext.ensureActive()
              val count = input.read(buffer)
              if (count < 0) break
              output.write(buffer, 0, count)
              finished += count
              onProgress(finished, total)
            }
          }
        }
        if (part.length() != expected) throw IOException("Could not read the bundled ${target.name}")
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
      } finally {
        part.delete()
      }
    }
    onProgress(total, total)
  }

  private companion object {
    const val VISION_BYTES = 89_117_001L
    const val TEXT_BYTES = 64_504_507L
  }
}
