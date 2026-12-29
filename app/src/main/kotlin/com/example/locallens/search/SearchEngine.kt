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

/** Local OCR boundary, including the existing structured receipt filter. */
internal interface SearchOcrSource {
  fun enabled(): Boolean
  fun search(phrase: String, visible: Map<Long, PhotoRecord>, limit: Int): List<PhotoRecord>
  fun filterReceipts(query: ReceiptQuery, visible: Map<Long, PhotoRecord>): Map<Long, PhotoRecord>
}

private fun OcrIndex.asSearchSource(): SearchOcrSource = object : SearchOcrSource {
  override fun enabled() = this@asSearchSource.enabled()
  override fun search(phrase: String, visible: Map<Long, PhotoRecord>, limit: Int) =
    this@asSearchSource.search(phrase, visible, limit)
  override fun filterReceipts(query: ReceiptQuery, visible: Map<Long, PhotoRecord>) =
    this@asSearchSource.filterReceipts(query, visible)
}

/** Fuses exact local OCR hits with existing visual search without treating CLIP as proof of text. */
class SearchEngine internal constructor(
  private val index: VectorIndex,
  private val ocr: SearchOcrSource?,
  private val embedder: () -> Embedder,
) {
  constructor(index: VectorIndex, ocr: OcrIndex? = null, embedder: () -> Embedder) :
    this(index, ocr?.asSearchSource(), embedder)

  suspend fun search(
    raw: String, topK: Int = 60, accessible: Map<Long, PhotoRecord>? = null, visualReady: Boolean = true,
  ): List<PhotoRecord> {
    if (topK <= 0) return emptyList()
    val trimmed = raw.trim()
    val receipt = parseReceiptQuery(trimmed)
    if (receipt != null) {
      val textIndex = checkNotNull(ocr?.takeIf { it.enabled() }) {
        "Turn on Text in photos to search receipt amounts and dates"
      }
      val description = QueryParser.parse(receipt.description)
      val compound = parseCompoundQuery(description.text)
      val phrases = compound?.literalPhrases ?: quotedSpans(description.text).map {
        OcrWords.queryWords(description.text.substring(it))
      }
      val eligible = withContext(Dispatchers.IO) {
        val visible = accessible.orEmpty().filterValues { description.matches(it.takenMs) }
        phrases.fold(textIndex.filterReceipts(receipt, visible)) { candidates, phrase ->
          textIndex.search(phrase, candidates, Int.MAX_VALUE).associateBy { it.id }
        }
      }
      if (eligible.isEmpty()) return emptyList()
      val visualText = compound?.visual ?: description.text.takeIf { phrases.isEmpty() }.orEmpty()
      val ranked = if (visualReady && visualText.isNotBlank()) {
        val model = embedder()
        val vector = visualQueryVector(visualText, model::embedText)
        index.search(vector, topK) { eligible[it.id]?.modifiedMs == it.modifiedMs }
          .map { eligible.getValue(it.record.id) }
      } else emptyList()
      return (ranked + eligible.values.sortedByDescending { it.takenMs }).distinctBy { it.id }.take(topK)
    }
    val parsed = if (trimmed.startsWith("text:", ignoreCase = true) && quotedSpans(trimmed).isEmpty()) {
      ParsedQuery(trimmed)
    } else QueryParser.parse(raw)
    val zone = ZoneId.systemDefault()
    val accept = { item: PhotoRecord -> (accessible == null || item.id in accessible) && parsed.matches(item.takenMs, zone) }
    if (parsed.text.isBlank()) {
      if (!parsed.hasDateFilter) return emptyList()
      return (accessible?.values?.filter(accept) ?: index.filter(accept)).sortedByDescending { it.takenMs }.take(topK)
    }

    val compound = parseCompoundQuery(parsed.text)
    if (compound != null) {
      check(ocr?.enabled() == true) { "Turn on Text in photos to search for printed words" }
      check(visualReady) { "Set up visual search to combine a description with printed words" }
      val textIndex = checkNotNull(ocr)
      val visible = accessible.orEmpty()
      val eligible = withContext(Dispatchers.IO) {
        compound.literalPhrases.fold(visible.filterValues(accept)) { candidates, phrase ->
          textIndex.search(phrase, candidates, Int.MAX_VALUE).associateBy { it.id }
        }
      }
      if (eligible.isEmpty()) return emptyList()
      val model = embedder()
      val queryVector = visualQueryVector(compound.visual, model::embedText)
      // Fuse the ranks only after mandatory exact text and current-revision checks.
      val visual = index.search(queryVector, eligible.size) { eligible[it.id]?.modifiedMs == it.modifiedMs }
        .map { eligible.getValue(it.record.id) }
      val literal = eligible.values.sortedWith(compareByDescending<PhotoRecord> { it.takenMs }.thenByDescending { it.id })
      return mergeSearchChannels(visual, literal, topK, requireBoth = true)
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
      strongestVisualMatches(index.search(queryVector, topK) {
        accept(it) && (accessible == null || accessible[it.id]?.modifiedMs == it.modifiedMs)
      }).map { it.record }
    } catch (canceled: CancellationException) {
      throw canceled
    } catch (failure: Exception) {
      if (literal.isEmpty()) throw failure else emptyList()
    }
    return mergeSearchChannels(visual, literal, topK)
  }
}

/** Reciprocal rank fusion: channel agreement earns higher rank without comparing unlike scores. */
internal fun mergeSearchChannels(
  visual: List<PhotoRecord>, literal: List<PhotoRecord>, topK: Int, requireBoth: Boolean = false,
): List<PhotoRecord> {
  if (topK <= 0) return emptyList()
  val visualUnique = visual.distinctBy { it.id }
  val literalUnique = literal.distinctBy { it.id }
  val visualRank = visualUnique.mapIndexed { i, photo -> photo.id to (i + 1) }.toMap()
  val literalRank = literalUnique.mapIndexed { i, photo -> photo.id to (i + 1) }.toMap()
  fun score(photo: PhotoRecord): Double =
    (visualRank[photo.id]?.let { 1.0 / (60.0 + it) } ?: 0.0) +
      (literalRank[photo.id]?.let { 1.0 / (60.0 + it) } ?: 0.0)
  return (visualUnique + literalUnique).distinctBy { it.id }
    .filter { !requireBoth || (it.id in visualRank && it.id in literalRank) }
    .sortedWith(compareByDescending<PhotoRecord>(::score)
      .thenBy { visualRank[it.id] ?: Int.MAX_VALUE }
      .thenBy { literalRank[it.id] ?: Int.MAX_VALUE }
      .thenBy { it.id })
    .take(topK)
}
