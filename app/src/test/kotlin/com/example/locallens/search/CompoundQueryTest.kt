package com.example.locallens.search

import com.example.locallens.data.PhotoRecord
import org.junit.Assert.*
import org.junit.Test

class CompoundQueryTest {
  @Test fun printedPhraseIsSeparateFromVisualDescription() {
    val parsed = parseCompound("find a lecture slide with “algorithm” and a flowchart")!!
    assertEquals(listOf("algorithm"), parsed.phrases)
    assertEquals("a lecture slide and a flowchart", parsed.visual)
  }

  @Test fun multiplePrintedPhrasesAreRequired() {
    val parsed = parseCompound("\"algorithm\" and \"complexity\"")!!
    assertEquals(listOf("algorithm", "complexity"), parsed.phrases)
    assertEquals("", parsed.visual)
    val first = listOf(PhotoRecord(5, 20), PhotoRecord(6, 10))
    val second = listOf(PhotoRecord(6, 10), PhotoRecord(7, 8))
    assertEquals(listOf(6L), intersectLiteralMatches(listOf(first, second)).map { it.id })
  }

  @Test fun datesOutsideQuotesRemainCaptureMetadata() {
    val parsed = QueryParser.parse("a slide containing “August 5” from July 18 2025")
    assertEquals(7, parsed.month)
    assertEquals(18, parsed.day)
    assertEquals(2025, parsed.year)
    assertEquals(listOf("august 5"), parseCompound(parsed.text)!!.phrases)
    assertEquals("a slide", parseCompound(parsed.text)!!.visual)
  }

  @Test fun existingTextAndVisualSearchStaySeparate() {
    assertNull(parseCompound("text: \"algorithm\""))
    assertNull(parseCompound("\"algorithm\""))
    assertNull(parseCompound("blue bicycle"))
  }

  @Test fun noCrossPhotoPhraseMatches() {
    assertTrue(intersectLiteralMatches(listOf(listOf(PhotoRecord(1, 0)), listOf(PhotoRecord(2, 0)))).isEmpty())
  }
}
