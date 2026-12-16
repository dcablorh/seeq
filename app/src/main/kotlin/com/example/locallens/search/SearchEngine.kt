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
    val receipt = parseReceiptQuery(raw)
    if (receipt != null) {
      if (ocr?.enabled() != true) error("Turn on Text in photos to search printed transaction amounts")
      if (accessible == null) return emptyList()
      // Receipt dates are read from the image, not MediaStore's capture date. Never
      // fill missing financial fields with CLIP similarities or unrelated numbers.
      return withContext(Dispatchers.IO) { ocr.searchReceipts(receipt, accessible, topK) }
    }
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

    val compound = parseCompound(parsed.text)
    if (compound != null) {
      // Do not substitute visual-only matches for mandatory OCR evidence.
      if (ocr?.enabled() != true) error("Turn on Text in photos for quoted search conditions")
      if (accessible == null) return emptyList()
      val scope = accessible.filterValues(accept)
      if (scope.isEmpty()) return emptyList()
      val matched = withContext(Dispatchers.IO) {
        intersectLiteralMatches(compound.phrases.map { phrase ->
          // Search the current scope before limiting: a relevant result may be old.
          ocr.search(phrase, scope, scope.size)
        })
      }
      if (compound.visual.isBlank()) return matched.take(topK)
      if (!visualReady) error("Set up visual search to combine a description with printed words")
      if (matched.isEmpty()) return emptyList()
      val ids = matched.mapTo(HashSet()) { it.id }
      val model = embedder()
      val vector = visualQueryVector(compound.visual, model::embedText)
      return strongestVisualMatches(index.search(vector, topK) { it.id in ids })
        .mapNotNull { scope[it.record.id] }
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