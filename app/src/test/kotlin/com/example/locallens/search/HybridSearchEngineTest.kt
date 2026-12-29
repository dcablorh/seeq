package com.example.locallens.search

import android.graphics.Bitmap
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.VectorIndex
import com.example.locallens.ml.Embedder
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HybridSearchEngineTest {
  @get:Rule val temporary = TemporaryFolder()
  private val model = object : Embedder {
    override suspend fun embedText(query: String) = floatArrayOf(1f, 0f)
    override suspend fun embedImage(bitmap: Bitmap): FloatArray = error("Fixture vectors only")
    override fun close() = Unit
  }

  private class FixtureOcr(
    private val words: Map<Long, String>,
    private val receipts: Map<Long, ReceiptFields> = emptyMap(),
    private val active: Boolean = true,
    private val failSearch: Boolean = false,
  ) : SearchOcrSource {
    override fun enabled() = active
    override fun search(phrase: String, visible: Map<Long, PhotoRecord>, limit: Int): List<PhotoRecord> {
      if (failSearch) error("OCR unavailable")
      return visible.values.filter {
        it.modifiedMs == 1L && OcrWords.containsPhrase(words[it.id].orEmpty(), phrase)
      }.sortedWith(compareByDescending<PhotoRecord> { it.takenMs }.thenByDescending { it.id }).take(limit)
    }
    override fun filterReceipts(query: ReceiptQuery, visible: Map<Long, PhotoRecord>) =
      visible.filterValues { photo ->
        val field = receipts[photo.id]
        photo.modifiedMs == 1L && field != null && query.matches(field.pesewas, field.date)
      }
  }

  @Test fun ordinarySearchFusesActualChannelsAndRespectsScopeAndLimit() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 2)
    val visible = listOf(PhotoRecord(1, 10, 1), PhotoRecord(2, 20, 1), PhotoRecord(3, 30, 1),
      PhotoRecord(4, 40, 1), PhotoRecord(5, 25, 1)).associateBy { it.id }
    index.add(visible.getValue(1), floatArrayOf(0.95f, 0.0f))
    index.add(visible.getValue(2), floatArrayOf(0.94f, 0.0f))
    index.add(visible.getValue(3), floatArrayOf(0.93f, 0.0f))
    val ocr = FixtureOcr(mapOf(3L to "café sign", 4L to "café sign", 5L to "café sign"))
    val engine = SearchEngine(index, ocr) { model }
    assertEquals(listOf(3L, 1L, 4L, 2L, 5L), engine.search("café sign", accessible = visible).map { it.id })
    assertEquals(listOf(1L, 4L), engine.search("café sign", 2, accessible = visible).map { it.id })
    val revoked = visible - 3L
    assertFalse(engine.search("café sign", accessible = revoked).any { it.id == 3L })
    val modified = visible + (3L to PhotoRecord(3, 30, 2))
    assertFalse(engine.search("café sign", accessible = modified).any { it.id == 3L })
  }

  @Test fun compoundGatesAllPhrasesAndReordersOnlyEligibleCurrentVisuals() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 2)
    val photos = listOf(PhotoRecord(1, 10, 1), PhotoRecord(2, 20, 1), PhotoRecord(3, 50, 1),
      PhotoRecord(4, 40, 1), PhotoRecord(5, 30, 1), PhotoRecord(6, 60, 1))
    val visible = photos.associateBy { it.id }
    index.add(photos[0], floatArrayOf(.98f, 0f)) // best eligible visual
    index.add(photos[1], floatArrayOf(1f, 0f)) // strongest overall but missing exact text
    index.add(photos[2], floatArrayOf(.97f, 0f)) // newest eligible visually indexed
    index.add(photos[3], floatArrayOf(.99f, 0f)) // only one mandatory phrase
    index.add(photos[4], floatArrayOf(.94f, 0f))
    // Photo 6 has both phrases but is not visually indexed yet.
    val ocr = FixtureOcr(mapOf(1L to "café sign welcome", 3L to "café sign welcome",
      4L to "café sign", 5L to "café sign welcome", 6L to "café sign welcome"))
    val query = "storefront with words \"café sign\" and \"welcome\""
    val engine = SearchEngine(index, ocr) { model }
    val sameGateBaseline = index.search(floatArrayOf(1f, 0f), 10) { it.id in setOf(1L, 3L, 5L) }
    assertEquals(listOf(1L, 3L, 5L), sameGateBaseline.map { it.record.id })
    assertEquals(listOf(3L, 1L, 5L), engine.search(query, accessible = visible).map { it.id })
    assertEquals(listOf(3L), engine.search(query, 1, accessible = visible).map { it.id })
    val swapped = visible + (1L to PhotoRecord(1, 50, 1)) + (3L to PhotoRecord(3, 10, 1))
    assertEquals(1L, engine.search(query, accessible = swapped).first().id)
    assertEquals(setOf(1L, 5L), engine.search(query, accessible = visible - 3L).map { it.id }.toSet())
    assertEquals(setOf(1L, 5L), engine.search(query, accessible = visible + (3L to PhotoRecord(3, 50, 2))).map { it.id }.toSet())
  }

  @Test fun literalsAndPartialIndexFallbackNeverInventPrintedMatches() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 2)
    val visible = mapOf(1L to PhotoRecord(1, 10, 1), 2L to PhotoRecord(2, 20, 1))
    index.add(visible.getValue(1), floatArrayOf(1f, 0f))
    val ocr = FixtureOcr(mapOf(2L to "invoice 104"))
    val noModel = SearchEngine(index, ocr) { error("Visual model unavailable") }
    assertEquals(listOf(2L), noModel.search("text: invoice 104", accessible = visible).map { it.id })
    assertEquals(listOf(2L), noModel.search("\"invoice 104\"", accessible = visible).map { it.id })
    assertEquals(listOf(2L), noModel.search("invoice 104", accessible = visible, visualReady = false).map { it.id })
    assertEquals(listOf(2L), noModel.search("invoice 104", accessible = visible).map { it.id })
    assertTrue(noModel.search("text: invoice 10", accessible = visible).isEmpty())
    val failedOcr = SearchEngine(index, FixtureOcr(emptyMap(), failSearch = true)) { model }
    assertEquals(listOf(1L), failedOcr.search("scene", accessible = visible).map { it.id })
    try {
      failedOcr.search("text: scene", accessible = visible)
      fail("Strict OCR errors must not produce visual results")
    } catch (_: IllegalStateException) {}
    val cancelled = SearchEngine(index, ocr) { throw CancellationException("new search") }
    try {
      cancelled.search("invoice 104", accessible = visible)
      fail("Cancellation must not become an OCR fallback")
    } catch (_: CancellationException) {}
    try {
      noModel.search("scene containing \"invoice 104\"", accessible = visible, visualReady = false)
      fail("Compound query requires both channels")
    } catch (_: IllegalStateException) {}
  }

  @Test fun structuredReceiptAndCaptureDateFiltersKeepTheirExistingBehavior() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 2)
    fun time(month: Int) = LocalDate.of(2026, month, 7).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val visible = mapOf(1L to PhotoRecord(1, time(8), 1), 2L to PhotoRecord(2, time(9), 1),
      3L to PhotoRecord(3, time(8), 1))
    val receiptFields = mapOf(1L to ReceiptFields(50001, LocalDate.of(2025,11,1)),
      2L to ReceiptFields(50000, LocalDate.of(2025,11,1)),
      3L to ReceiptFields(60000, LocalDate.of(2025,12,1)))
    val engine = SearchEngine(index, FixtureOcr(mapOf(1L to "invoice 104", 2L to "invoice 104"), receiptFields)) {
      error("Exact filter should not need visual model")
    }
    assertEquals(listOf(1L), engine.search("mobile money receipts above GHS 500 from November", accessible = visible, visualReady = false).map { it.id })
    assertEquals(listOf(1L), engine.search("\"invoice 104\" from August", accessible = visible).map { it.id })
    assertEquals(listOf(1L,3L).toSet(), engine.search("in August", accessible = visible).map { it.id }.toSet())
  }
}
