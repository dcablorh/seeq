package com.example.locallens.data

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class OcrIndexDeviceTest {
  @Test fun failuresSurviveReopenAndOptOutInvalidatesPendingWrites() {
    val target = ApplicationProvider.getApplicationContext<Context>()
    val name = "ocr-test-" + UUID.randomUUID()
    val directory = File(target.cacheDir, name).apply { mkdirs() }
    val context = object : ContextWrapper(target) {
      override fun getNoBackupFilesDir() = directory
      override fun getSharedPreferences(key: String, mode: Int) =
        target.getSharedPreferences(name, mode)
    }
    val first = OcrIndex(context)
    val photos = (1L..251L).map { PhotoRecord(it, 0, 1000) }
    assertTrue(first.enabled())
    try {
      val token = first.session()!!
      for (photo in photos.take(250)) first.record(token, photo, null) { true }
      val reopened = OcrIndex(context)
      try {
        val active = reopened.session()!!
        assertEquals(listOf(photos.last()), reopened.pending(active, photos))
        reopened.record(active, photos.last(), "marigold") { true }
        val visible = photos.associateBy { it.id }
        assertEquals(listOf(photos.last()), reopened.search("marigold", visible, 10))
        reopened.record(active, photos.last(), "marigold") { false }
        assertTrue(reopened.search("marigold", visible, 10).isEmpty())
        reopened.setEnabled(false)
        assertFalse(OcrIndex(context).enabled())
        reopened.setEnabled(true)
        reopened.record(active, photos.last(), "stale") { true }
        assertTrue(reopened.search("stale", visible, 10).isEmpty())
        assertEquals(photos, reopened.pending(reopened.session()!!, photos))
      } finally { reopened.setEnabled(false) }
    } finally {
      first.setEnabled(false)
      target.deleteSharedPreferences(name)
      directory.deleteRecursively()
    }
  }
}
