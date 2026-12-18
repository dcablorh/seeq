package com.example.locallens.search

internal data class CompoundQuery(val visual: String, val literalPhrases: List<String>)

private val textIntroducer = Regex("""\b(?:containing|with (?:the )?(?:printed )?(?:word|words|text|phrase))\s*$""", RegexOption.IGNORE_CASE)
private val danglingConnector = Regex("""^\s*(?:and|with)\b|\b(?:and|with)\s*$""", RegexOption.IGNORE_CASE)

internal fun parseCompoundQuery(text: String): CompoundQuery? {
  if (text.startsWith("text:", ignoreCase = true)) return null
  val spans = quotedSpans(text)
  if (spans.isEmpty() || spans.singleOrNull() == text.indices) return null

  val visualParts = mutableListOf<String>()
  var start = 0
  for (span in spans) {
    visualParts += text.substring(start, span.first).replace(textIntroducer, "").trim()
    start = span.last + 1
  }
  visualParts += text.substring(start)
  val visual = visualParts.map { it.trim().replace(danglingConnector, "").trim() }
    .filter { it.any(Char::isLetterOrDigit) }.joinToString(" ")
  if (visual.isBlank()) return null

  val phrases = spans.map { OcrWords.queryWords(text.substring(it)) }
  require(phrases.none(String::isBlank)) { "Enter a searchable phrase inside the quotes" }
  return CompoundQuery(visual, phrases.distinct())
}
