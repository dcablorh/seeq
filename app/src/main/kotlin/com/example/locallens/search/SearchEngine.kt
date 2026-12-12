package com.example.locallens.search

import com.example.locallens.data.PhotoRecord
import com.example.locallens.data.VectorIndex
import com.example.locallens.ml.Embedder
import java.time.Instant
import java.time.ZoneId

/** True when a photo taken at [takenMs] passes this query's date filter. */
fun ParsedQuery.matches(takenMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
  if (!hasDateFilter) return true
  val date = Instant.ofEpochMilli(takenMs).atZone(zone)
  return (month == null || date.monthValue == month) &&
    (day == null || date.dayOfMonth == day) &&
    (year == null || date.year == year)
}

/** Combines the date filter from the query text with vector similarity on the rest of it. */
class SearchEngine(private val index: VectorIndex, private val embedder: () -> Embedder) {

  /**
   * Returns the stronger photo results sorted by descending similarity score.
   * For pure date queries (no text), results are sorted newest first.
   */
  suspend fun search(raw: String, topK: Int = 60): List<PhotoRecord> {
    if (topK <= 0) return emptyList()
    val parsed = QueryParser.parse(raw)
    val zone = ZoneId.systemDefault()
    val accept = { record: PhotoRecord -> parsed.matches(record.takenMs, zone) }
    if (parsed.text.isBlank()) {
      if (!parsed.hasDateFilter) return emptyList()
      return index.filter(accept)
        .sortedByDescending { it.takenMs }
        .take(topK)
    }
    val model = embedder()
    val queryVector = visualQueryVector(parsed.text, model::embedText)
    return strongestVisualMatches(index.search(queryVector, topK, accept)).map { it.record }
  }
}
