package com.example.locallens.search

import android.graphics.Bitmap
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.ScoredPhoto
import com.example.locallens.data.VectorIndex
import com.example.locallens.ml.Embedder
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CancellationException
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VisualSearchTest {
  @get:Rule val temporary = TemporaryFolder()

  @Test fun watchUsesVisualContextAndPrunesMoreThanSixtyWeakDistractors() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 3)
    fun add(id: Long, x: Float, y: Float) {
      index.add(PhotoRecord(id, id), floatArrayOf(x, y, sqrt(1f - x * x - y * y)))
    }
    add(1, 0.55f, 0.64f) // synthetic watch on wrist
    add(2, 0.53f, 0.63f) // synthetic watch on desk
    for (id in 3L..72L) {  // synthetic room and social screenshot distractors
      add(id, 0.62f + ((id % 5) * 0.01f), 0.08f)
    }

    val baseline = index.search(floatArrayOf(1f, 0f, 0f), 60)
    assertEquals(60, baseline.size)
    assertTrue(baseline.none { it.record.id == 1L || it.record.id == 2L })

    val embedder = SampleEmbedder(mapOf("watch" to floatArrayOf(1f, 0f, 0f),
      "a photo of a watch." to floatArrayOf(0f, 1f, 0f)))
    assertEquals(listOf(1L, 2L), SearchEngine(index) { embedder }.search("watch").map { it.id })
    assertEquals(listOf("watch", "a photo of a watch."), embedder.requests)
  }

  @Test fun flatRankingsAreBoundedWhileClearMatchesRemain() {
    val nearTies = (1L..60L).map { ScoredPhoto(PhotoRecord(it, it), 0.24f - it / 10_000f) }
    assertEquals(8, strongestVisualMatches(nearTies).size)
    val isolated = listOf(ScoredPhoto(PhotoRecord(1, 1), 0.25f), ScoredPhoto(PhotoRecord(2, 2), 0.15f))
    assertEquals(listOf(1L), strongestVisualMatches(isolated).map { it.record.id })
    assertTrue(strongestVisualMatches(listOf(ScoredPhoto(PhotoRecord(9, 9), -0.1f))).isEmpty())
  }

  @Test fun doesNotRewriteQuotedLongAlreadyContextualOrUnsupportedPhrases() = runBlocking {
    assertNull(visualPrompt("\"Blue Watch\" on a receipt"))
    assertNull(visualPrompt("photo of a watch"))
    assertNull(visualPrompt("montre à la plage"))
    assertNull(visualPrompt("a wide shot from across the park with a lamp and a dog"))
    assertEquals("a photo of blue car at night.", visualPrompt("blue car at night"))
    val calls = mutableListOf<String>()
    val raw = "\"August 5\""
    val v = visualQueryVector(raw) { calls += it; floatArrayOf(1f, 0f) }
    assertArrayEquals(floatArrayOf(1f, 0f), v, 0f)
    assertEquals(listOf(raw), calls)
  }

  @Test fun quotedDateTextIsNotMistakenForTheDateThePhotoWasTaken() {
    val literal = QueryParser.parse("a sign reading “August 5”")
    assertFalse(literal.hasDateFilter)
    assertEquals("a sign reading “August 5”", literal.text)
    assertFalse(QueryParser.parse("receipt says 'March 21'").hasDateFilter)
    val mixed = QueryParser.parse("a sign reading \"August 5\" from July 18 2025")
    assertEquals("a sign reading \"August 5\"", mixed.text)
    assertEquals(7, mixed.month)
    assertEquals(18, mixed.day)
    assertEquals(2025, mixed.year)
  }

  @Test fun dateOnlyNeverRequiresTheModelAndRespectsDatesAndLimit() = runBlocking {
    val index = VectorIndex.load(temporary.newFile(), 2)
    fun date(year: Int, month: Int, day: Int) =
      LocalDate.of(year, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    index.add(PhotoRecord(1, date(2026, 8, 7)), floatArrayOf(1f, 0f))
    index.add(PhotoRecord(2, date(2025, 8, 7)), floatArrayOf(0f, 1f))
    index.add(PhotoRecord(3, date(2026, 7, 31)), floatArrayOf(0f, 1f))
    val results = SearchEngine(index) { error("Date-only search should never open the model") }
    assertEquals(listOf(1L, 2L), results.search("in august").map { it.id })
    assertEquals(listOf(1L), results.search("in august", 1).map { it.id })
    assertTrue(results.search("in august", -1).isEmpty())
  }

  @Test fun ranksEqualScoresByRecencyAndRejectsInvalidSimilarities() {
    val index = VectorIndex.load(temporary.newFile(), 2)
    index.add(PhotoRecord(1, 1), floatArrayOf(1f, 0f))
    index.add(PhotoRecord(2, 2), floatArrayOf(1f, 0f))
    index.add(PhotoRecord(3, 5), floatArrayOf(Float.NaN, 0f))
    assertEquals(listOf(2L), index.search(floatArrayOf(1f, 0f), 1).map { it.record.id })
    assertEquals(listOf(2L, 1L), index.search(floatArrayOf(1f, 0f), 2).map { it.record.id })
  }

  @Test fun optionalTextPassCanFailWithoutSwallowingCancellation() {
    runBlocking {
      val fallback = visualQueryVector("watch") {
        if (it == "watch") floatArrayOf(1f, 0f) else error("optional pass unavailable")
      }
      assertArrayEquals(floatArrayOf(1f, 0f), fallback, 0f)
      var cancelled = false
      try {
        visualQueryVector("watch") {
          if (it == "watch") floatArrayOf(1f, 0f) else throw CancellationException("new query")
        }
      } catch (_: CancellationException) {
        cancelled = true
      }
      assertTrue(cancelled)
    }
  }

  private class SampleEmbedder(private val embeddings: Map<String, FloatArray>) : Embedder {
    val requests = mutableListOf<String>()
    override suspend fun embedText(query: String): FloatArray {
      requests += query
      return embeddings.getValue(query)
    }
    override suspend fun embedImage(bitmap: Bitmap): FloatArray = error("Use fixture vectors")
    override fun close() = Unit
  }
}
