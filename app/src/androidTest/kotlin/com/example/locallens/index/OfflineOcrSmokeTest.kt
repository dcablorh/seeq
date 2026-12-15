package com.example.locallens.index

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.ConnectivityManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.locallens.graph
import com.example.locallens.search.SearchEngine
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OfflineOcrSmokeTest {
  @Test fun findsSyntheticScreenshotWithRadiosOff() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    check(context.packageName == "com.example.locallens.offlinereview")
    val graph = context.graph
    assertTrue("Bundled text search must be on for a fresh install", graph.ocr.enabled())
    assertFalse("Visual model should not be installed", graph.models.isReady())
    check(graph.gallery.listImages().isEmpty())
    val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
    fun assertOffline() {
      assertEquals(1, Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON))
      assertNull("The emulator has an active network", connectivity.activeNetwork)
    }
    assertOffline()
    val resolver = context.contentResolver
    val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, "seeq-test.png")
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }))
    try {
      val bitmap = Bitmap.createBitmap(960, 300, Bitmap.Config.ARGB_8888)
      try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 76f }
        canvas.drawText("Marigold notebook", 60f, 170f, paint)
        requireNotNull(resolver.openOutputStream(uri)).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
      } finally { bitmap.recycle() }
      assertEquals(1, resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null))
      val manager = WorkManager.getInstance(context)
      IndexScheduler.scanText(context)
      val deadline = android.os.SystemClock.elapsedRealtime() + 90_000L
      while (true) {
        val state = manager.getWorkInfosForUniqueWork(IndexScheduler.TEXT_NOW).get(5, TimeUnit.SECONDS)
          .singleOrNull()?.state
        if (state == WorkInfo.State.SUCCEEDED) break
        check(state != WorkInfo.State.FAILED && state != WorkInfo.State.CANCELLED) { "OCR failed in $state" }
        check(android.os.SystemClock.elapsedRealtime() < deadline) { "OCR worker timed out in $state" }
        Thread.sleep(250)
      }
      val visible = graph.gallery.listImages().associateBy { it.id }
      val hits = runBlocking {
        SearchEngine(graph.index, graph.ocr) { error("Offline text search started the visual model") }
          .search("text: marigold notebook", topK = 10, accessible = visible, visualReady = false)
      }
      assertEquals(listOf(ContentUris.parseId(uri)), hits.map { it.id })
      assertOffline()
    } finally {
      graph.ocr.setEnabled(false)
      resolver.delete(uri, null, null)
    }
  }
}
