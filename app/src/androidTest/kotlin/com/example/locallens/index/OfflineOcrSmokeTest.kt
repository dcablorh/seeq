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
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.locallens.graph
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class OfflineOcrSmokeTest {
  @Test fun findsSyntheticScreenshotWithRadiosOff() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    check(context.packageName == "com.example.locallens.offlinereview")
    val graph = context.graph
    check(!graph.ocr.enabled() && graph.gallery.listImages().isEmpty())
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
      graph.ocr.setEnabled(true)
      val work = OneTimeWorkRequestBuilder<OcrWorker>().build()
      val manager = WorkManager.getInstance(context)
      manager.enqueue(work).result.get(15, TimeUnit.SECONDS)
      val deadline = android.os.SystemClock.elapsedRealtime() + 90_000L
      while (true) {
        val state = requireNotNull(manager.getWorkInfoById(work.id).get(5, TimeUnit.SECONDS)).state
        if (state.isFinished) {
          assertEquals(WorkInfo.State.SUCCEEDED, state)
          break
        }
        check(android.os.SystemClock.elapsedRealtime() < deadline) { "OCR worker timed out in $state" }
        Thread.sleep(250)
      }
      val visible = graph.gallery.listImages().associateBy { it.id }
      val hits = graph.ocr.search("marigold notebook", visible, 10)
      assertEquals(listOf(ContentUris.parseId(uri)), hits.map { it.id })
      assertOffline()
    } finally {
      graph.ocr.setEnabled(false)
      resolver.delete(uri, null, null)
    }
  }
}
