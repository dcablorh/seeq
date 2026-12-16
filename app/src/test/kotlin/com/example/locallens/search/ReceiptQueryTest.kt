package com.example.locallens.search

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ReceiptQueryTest {
  private val today = LocalDate.of(2026, 12, 16)

  @Test fun comparesMoneyExactlyAndUsesPrintedMonth() {
    val query = parseReceiptQuery("find MoMo receipts above 500 cedis from last November", today)!!
    assertEquals(2026, query.year)
    assertEquals(11, query.month)
    assertEquals(50000L, query.amountPesewas)
    val november = LocalDate.of(2026, 11, 2).toEpochDay()
    assertFalse(query.matches(50000, november))
    assertTrue(query.matches(50001, november))
    assertFalse(query.matches(50001, null))
    assertFalse(query.matches(50001, LocalDate.of(2025, 11, 2).toEpochDay()))
  }

  @Test fun supportsExactAmountAndExplicitMonth() {
    val query = parseReceiptQuery("mobile money receipts exactly GHS 1,234.56 from August 2025", today)!!
    assertEquals(123456L, query.amountPesewas)
    assertTrue(query.matches(123456, LocalDate.of(2025, 8, 30).toEpochDay()))
    assertFalse(query.matches(123455, LocalDate.of(2025, 8, 30).toEpochDay()))
  }

  @Test fun invalidStructuredQueriesDoNotSilentlyFallBack() {
    assertThrows(IllegalStateException::class.java) { parseReceiptQuery("MoMo receipts above 500 dollars", today) }
    assertThrows(IllegalStateException::class.java) { parseReceiptQuery("MoMo receipts above 500 cedis from July and August", today) }
    assertNull(parseReceiptQuery("red car", today))
    assertNull(parseReceiptQuery("text: MoMo receipt", today))
  }
}
