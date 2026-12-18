package com.example.locallens.search

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

private const val MONEY = """(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d{1,2})?"""
private const val CURRENCY = """(?:GHS|GH₵|GH¢)"""
private val amountLine = Regex("""^\s*(?:transaction amount|amount (?:paid|sent|received|transferred)|amount)\s*[:=]?\s*$CURRENCY\s*($MONEY)\s*$""", RegexOption.IGNORE_CASE)
private val dateLine = Regex("""^\s*(?:transaction date(?: and time)?|date)\s*[:=]?\s*(.+)\s*$""", RegexOption.IGNORE_CASE)
private val receiptContext = Regex("""\b(?:transaction|receipt|mobile money|momo|payment)\b""", RegexOption.IGNORE_CASE)
private val formatters = listOf("uuuu-MM-dd", "d/M/uuuu", "d-M-uuuu", "d MMM uuuu", "d MMMM uuuu").map {
  java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it)
    .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)
}

internal data class ReceiptFields(val pesewas: Long?, val date: LocalDate?)

private fun money(value: String): Long? = runCatching {
  value.replace(",", "").toBigDecimal().movePointRight(2).longValueExact()
}.getOrNull()

internal fun extractReceiptFields(text: String): ReceiptFields {
  if (!receiptContext.containsMatchIn(text)) return ReceiptFields(null, null)
  val lines = text.lines()
  val amounts = lines.mapNotNull { amountLine.matchEntire(it)?.groupValues?.get(1) }
  val dates = lines.mapNotNull { dateLine.matchEntire(it)?.groupValues?.get(1)?.trim() }
  return ReceiptFields(
    amounts.map(::money).distinct().singleOrNull(),
    dates.map { value ->
      formatters.firstNotNullOfOrNull { format: DateTimeFormatter ->
        runCatching { LocalDate.parse(value, format) }.getOrNull()
      }
    }.distinct().singleOrNull(),
  )
}

internal data class ReceiptQuery(
  val description: String,
  val minimum: Long? = null,
  val maximum: Long? = null,
  val exclusive: Boolean = false,
  val printedDate: ParsedQuery? = null,
) {
  fun matches(amount: Long?, date: LocalDate?): Boolean {
    if (minimum != null && (amount == null || amount < minimum || exclusive && amount == minimum)) return false
    if (maximum != null && (amount == null || amount > maximum || exclusive && amount == maximum)) return false
    val requested = printedDate ?: return true
    return date != null && (requested.year == null || requested.year == date.year) &&
      (requested.month == null || requested.month == date.monthValue) &&
      (requested.day == null || requested.day == date.dayOfMonth)
  }
}

private val comparison = Regex("""\b(?:(?:transaction )?amount\s+)?(above|over|below|under|at least|at most|between)\s+$CURRENCY\s*($MONEY)(?:\s+and\s+(?:$CURRENCY\s*)?($MONEY))?(?![\d.,])""", RegexOption.IGNORE_CASE)
private val printedDateLabel = Regex("""\b(?:printed|transaction) date\b\s*:?\s*""", RegexOption.IGNORE_CASE)
private val captureDateLabel = Regex("""\b(?:captured|taken|capture date)\s+(?:(?:on|in|from|during)\s+)?""", RegexOption.IGNORE_CASE)

internal fun parseReceiptQuery(raw: String): ReceiptQuery? {
  if (raw.trim().startsWith("text:", ignoreCase = true)) return null
  fun outsideQuotes(text: String, pattern: Regex): MatchResult? = pattern.findAll(text).firstOrNull { match ->
    quotedSpans(text).none { it.first <= match.range.last && match.range.first <= it.last }
  }
  val amount = outsideQuotes(raw, comparison)
  val dateLabel = outsideQuotes(raw, printedDateLabel)
  if (amount == null && dateLabel == null) return null
  val operator = amount?.groupValues?.get(1)?.lowercase(Locale.ROOT)
  val first = amount?.groupValues?.get(2)?.let(::money)
  val second = amount?.groupValues?.get(3)?.takeIf(String::isNotEmpty)?.let(::money)
  require(amount == null || first != null && (if (operator == "between") second != null && first <= second else second == null)) {
    "Enter a valid GHS amount or an ascending GHS range"
  }
  val rest = amount?.let { raw.removeRange(it.range) } ?: raw
  val printedLabel = outsideQuotes(rest, printedDateLabel)
  val captureLabel = outsideQuotes(rest, captureDateLabel)
  val date = when {
    printedLabel != null -> {
      val suffix = rest.substring(printedLabel.range.last + 1).trim()
      QueryParser.parse(if (suffix.startsWith("in ", true) || suffix.startsWith("from ", true)) suffix else "from $suffix")
        .also { require(it.hasDateFilter && it.text.isBlank()) { "Use a printed date such as transaction date in November 2025" } }
    }
    captureLabel == null -> QueryParser.parse(rest).takeIf { it.hasDateFilter }
    else -> null
  }
  val description = when {
    printedLabel != null -> rest.substring(0, printedLabel.range.first)
    captureLabel != null -> rest.replaceRange(captureLabel.range, "from ")
    else -> date?.text ?: rest
  }.trim().trimEnd(',').trim()
  return ReceiptQuery(
    description,
    minimum = first.takeUnless { operator in listOf("below", "under", "at most") },
    maximum = if (operator in listOf("below", "under", "at most")) first else second,
    exclusive = operator in listOf("above", "over", "below", "under"),
    printedDate = date,
  )
}
