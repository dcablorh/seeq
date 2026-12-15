package com.example.locallens.search

import com.example.locallens.data.OcrIndex
import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.VectorIndex
import com.example.locallens.ml.Embedder
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** True when a photo taken at [takenMs] passes this query's date filter. */
fun ParsedQuery.matches(takenMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
  if (!hasDateFilter) return true
  val date = Instant.ofEpochMilli(takenMs).atZone(zone)
  return (month == null || date.monthValue == month) &&
    (day == null || date.dayOfMonth == day) &&
    (year == null || date.year == year)
}

/** Fuses exact local OCR hits with existing visual search without treating CLIP as proof of text. */
class SearchEngine(
  private val index: VectorIndex,
  private val ocr: OcrIndex? = null,
  private val embedder: () -> Embedder,
) {
  suspend fun search(
    raw: String, topK: Int = 60, accessible: Map<Long, PhotoRecord>? = null, visualReady: Boolean = true,
  ): List<PhotoRecord> {
    if (topK <= 0) return emptyList()
    val trimmed = raw.trim()
    val parsed = if (trimmed.startsWith("text:", ignoreCase = true) && quotedSpans(trimmed).isEmpty()) {
      ParsedQuery(trimmed)
    } else QueryParser.parse(raw)
    val zone = ZoneId.systemDefault()
    val accept = { item: PhotoRecord -> (accessible == null || item.id in accessible) && parsed.matches(item.takenMs, zone) }
    if (parsed.text.isBlank()) {
      if (!parsed.hasDateFilter) return emptyList()
      return (accessible?.values?.filter(accept) ?: index.filter(accept)).sortedByDescending { it.takenMs }.take(topK)
    }

    val strict = OcrWords.strict(parsed.text)
    if (strict && ocr?.enabled() != true) {
      error("Turn on Text in photos to search for printed words")
    }
    val literal = if (ocr != null && ocr.enabled() && accessible != null) {
      val words = OcrWords.queryWords(parsed.text)
      if (words.isBlank()) emptyList()
      else try {
        withContext(Dispatchers.IO) {
          ocr.search(words, accessible.values.filter(accept).associateBy { it.id }, topK)
        }
      } catch (canceled: CancellationException) {
        throw canceled
      } catch (failure: Exception) {
        if (strict) throw failure else emptyList()
      }
    } else emptyList()
    // Quoted/text: searches never fabricate a literal match from the visual tower.
    if (strict || !visualReady) return literal
    if (accessible?.isEmpty() == true) return emptyList()
    val visual = try {
      val model = embedder()
      val queryVector = visualQueryVector(parsed.text, model::embedText)
      strongestVisualMatches(index.search(queryVector, topK, accept)).map { it.record }
    } catch (canceled: CancellationException) {
      throw canceled
    } catch (failure: Exception) {
      if (literal.isEmpty()) throw failure else emptyList()
    }
    return mergeSearchChannels(visual, literal, topK)
  }
}

/** Keep the best visual hit first, then alternate; duplicates never consume capacity. */
internal fun mergeSearchChannels(visual: List<PhotoRecord>, literal: List<PhotoRecord>, topK: Int): List<PhotoRecord> {
  if (topK <= 0) return emptyList()
  val found = LinkedHashMap<Long, PhotoRecord>()
  for (i in 0 until maxOf(visual.size, literal.size)) {
    visual.getOrNull(i)?.let { found.putIfAbsent(it.id, it) }
    if (found.size >= topK) break
    literal.getOrNull(i)?.let { found.putIfAbsent(it.id, it) }
    if (found.size >= topK) break
  }
  return found.values.toList()
}