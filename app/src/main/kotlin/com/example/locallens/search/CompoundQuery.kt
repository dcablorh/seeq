package com.example.locallens.search

/**
 * Exact printed phrases are hard constraints, unlike CLIP similarity. Unquoted queries and
 * existing text: requests retain their previous behavior. Dates outside quotes remain metadata.
 */
internal data class CompoundQuery(val visual: String, val phrases: List<String>)

private val literalIntroducer = Regex("""\b(?:(?:containing|contains)(?:\s+the\s+(?:words?|phrase|text))?|reading|saying|says|with(?:\s+the\s+(?:words?|phrase|text))?|text)\s*[:=]?\s*$""", RegexOption.IGNORE_CASE)
private val danglingConnector = Regex("""^(?:and|with|containing)\s+|\s+(?:and|with|containing)$""", RegexOption.IGNORE_CASE)
private val findPrefix = Regex("""^(?:find|show(?:\s+me)?)(?:\s+|$)""", RegexOption.IGNORE_CASE)

/** Parse mixed quoted text and a visual description, e.g. slide with "algorithm" and a flowchart. */
internal fun parseCompound(text: String): CompoundQuery? {
  if (text.startsWith("text:", ignoreCase = true)) return null
  val spans = quotedSpans(text)
  if (spans.isEmpty()) return null
  val phrases = spans.map { OcrWords.queryWords(text.substring(it)) }
  if (phrases.any { it.isBlank() }) return null
  val fragments = mutableListOf<String>()
  var cursor = 0
  for (span in spans) {
    val prefix = text.substring(cursor, span.first).replace(literalIntroducer, "").trim()
    if (prefix.isNotEmpty()) fragments += prefix
    cursor = span.last + 1
  }
  val suffix = text.substring(cursor).trim()
  if (suffix.isNotEmpty()) fragments += suffix
  var visual = fragments.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
  visual = visual.replace(findPrefix, "").trim()
  while (danglingConnector.containsMatchIn(visual)) {
    visual = visual.replace(danglingConnector, "").trim()
  }
  // A single wrapped phrase is already handled by the strict OCR path. Multiple
  // phrases with only conjunctions require both, even if there is no visual query.
  if (visual.equals("and", ignoreCase = true)) visual = ""
  if (phrases.size == 1 && visual.isBlank() && OcrWords.strict(text)) return null
  return CompoundQuery(visual, phrases.distinct())
}

/** Intersect by photo ID, retaining the first phrase's ordering and original current records. */
internal fun intersectLiteralMatches(channels: List<List<com.example.locallens.data.PhotoRecord>>): List<com.example.locallens.data.PhotoRecord> {
  val first = channels.firstOrNull() ?: return emptyList()
  val otherIds = channels.drop(1).map { channel -> channel.mapTo(HashSet()) { it.id } }
  return first.filter { photo -> otherIds.all { photo.id in it } }
}
