package com.example.locallens.search

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.locallens.data.OcrIndex
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.VectorIndex
import com.example.locallens.ml.Embedder
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CompoundSearchDeviceTest {
  @Test fun visualRankingCannotOverrideMissingPrintedWords() = runBlocking {
    val target = ApplicationProvider.getApplicationContext<Context>()
    val name = "compound-test-" + UUID.randomUUID()
    val directory = File(target.cacheDir, name).apply { mkdirs() }
    val context = object : ContextWrapper(target) {
      override fun getNoBackupFilesDir() = directory
      override fun getSharedPreferences(key: String, mode: Int) =
        target.getSharedPreferences(name, mode)
    }
    val ocr = OcrIndex(context)
    try {
      val records = (1L..3L).map { PhotoRecord(it, it, 100) }
      val token = ocr.session()!!
      ocr.record(token, records[0], "algorithm complexity") { true }
      ocr.record(token, records[1], "algorithm") { true }
      ocr.record(token, records[2], "other text") { true }
      val index = VectorIndex.load(File(directory, "fixture.bin"), 2)
      index.add(records[0], floatArrayOf(0.7f, 0.714f))
      index.add(records[1], floatArrayOf(0.8f, 0.6f))
      index.add(records[2], floatArrayOf(1f, 0f))
      val model = object : Embedder {
        override suspend fun embedText(query: String) = floatArrayOf(1f, 0f)
        override suspend fun embedImage(bitmap: Bitmap): FloatArray = error("fixture")
        override fun close() = Unit
      }
      val engine = SearchEngine(index, ocr) { model }
      val visible = records.associateBy { it.id }
      assertEquals(listOf(2L), engine.search("a flowchart with \"algorithm\"", accessible = visible).map { it.id })
      assertEquals(listOf(1L), engine.search("\"algorithm\" and \"complexity\"", accessible = visible, visualReady = false).map { it.id })
      assertTrue(engine.search("\"algorithm\" and \"complexity\"", accessible = visible - 1L).isEmpty())
      // Capture timestamps in these fixtures are not in November. Only printed fields count.
      ocr.record(token, records[0], "MoMo receipt\nAmount: GHS 600\nTransaction Date: 15/11/2026") { true }
      ocr.record(token, records[1], "MoMo receipt\nAmount: GHS 200\nBalance: GHS 800\nTransaction Date: 15/11/2026") { true }
      ocr.record(token, records[2], "MoMo receipt\nAmount: GHS 900\nTransaction Date: 15/12/2026") { true }
      val query = "MoMo receipts above 500 cedis from November 2026"
      assertEquals(listOf(1L), engine.search(query, accessible = visible, visualReady = false).map { it.id })
      assertTrue(engine.search(query, accessible = visible - 1L, visualReady = false).isEmpty())
    } finally {
      ocr.setEnabled(false)
      target.deleteSharedPreferences(name)
      directory.deleteRecursively()
    }
  }
}
