package com.example.locallens.search

import java.time.LocalDate
import java.util.Locale

/**
 * Supported first slice: MoMo receipts + one explicit GHS amount comparison + optional
 * transaction month/date. This does not interpret capture metadata as a printed date.
 */
internal data class ReceiptQuery(
  val operation: String,
  val amountPesewas: Long,
  val year: Int?,
  val month: Int?,
  val day: Int?,
) {
  fun matches(amount: Long, epochDay: Long?): Boolean {
    val amountMatches = when (operation) {
      "above", "over", "more than" -> amount > amountPesewas
      "at least" -> amount >= amountPesewas
      "below", "under", "less than" -> amount < amountPesewas
      "at most" -> amount <= amountPesewas
      "exactly" -> amount == amountPesewas
      else -> false
    }
    if (!amountMatches) return false
    if (year == null && month == null && day == null) return true
    val date = epochDay?.let { LocalDate.ofEpochDay(it) } ?: return false
    return (year == null || date.year == year) &&
      (month == null || date.monthValue == month) &&
      (day == null || date.dayOfMonth == day)
  }
}

private val momoReceipt = Regex("""^(?:(?:find|show(?:\s+me)?)\s+)?(?:momo|mobile\s+money)\s+(?:receipts?|transactions?)\b""", RegexOption.IGNORE_CASE)
private val amountKeyword = Regex("""\b(?:above|over|more\s+than|at\s+least|below|under|less\s+than|at\s+most|exactly)\b""", RegexOption.IGNORE_CASE)
private val amountCondition = Regex("""^(above|over|more than|at least|below|under|less than|at most|exactly)\s+(?:(?:GHS|GH[₵¢]|₵)\s*([\d,.]+)|([\d,.]+)\s*(?:GHS|GH[₵¢]|₵|cedis))\s*(.*)$""", RegexOption.IGNORE_CASE)
private val monthNames = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
private val lastNamedMonth = Regex("""^(?:from|in|during)\s+last\s+(january|february|march|april|may|june|july|august|september|october|november|december)$""", RegexOption.IGNORE_CASE)

/** Return null only for non-structured queries; fail clearly for unsupported structured conditions. */
internal fun parseReceiptQuery(raw: String, today: LocalDate = LocalDate.now()): ReceiptQuery? {
  val clean = raw.trim().replace(Regex("""\s+"""), " ")
  val start = momoReceipt.find(clean) ?: return null
  val rest = clean.substring(start.range.last + 1).trim()
  if (!amountKeyword.containsMatchIn(rest)) return null
  val amount = amountCondition.matchEntire(rest)
    ?: error("Try: MoMo receipts above 500 cedis from November 2026")
  val op = amount.groupValues[1].lowercase(Locale.ROOT)
  val value = ReceiptEvidence.toPesewas(amount.groupValues[2].ifBlank { amount.groupValues[3] })
    ?: error("Enter a valid amount in Ghana cedis")
  val dateText = amount.groupValues[4].trim()
  if (dateText.isBlank()) return ReceiptQuery(op, value, null, null, null)
  val lastMonth = lastNamedMonth.matchEntire(dateText)
  if (lastMonth != null) {
    val month = monthNames.indexOf(lastMonth.groupValues[1].lowercase(Locale.ROOT)) + 1
    val year = if (month >= today.monthValue) today.year - 1 else today.year
    return ReceiptQuery(op, value, year, month, null)
  }
  val date = QueryParser.parse(dateText)
  if (!date.hasDateFilter || date.text.isNotBlank()) {
    error("Use a printed transaction date, such as from November 2026 or last November")
  }
  if (date.day != null && date.month != null) {
    try {
      LocalDate.of(date.year ?: 2000, date.month, date.day)
    } catch (_: java.time.DateTimeException) {
      error("Enter a valid transaction date")
    }
  }
  return ReceiptQuery(op, value, date.year, date.month, date.day)
}
