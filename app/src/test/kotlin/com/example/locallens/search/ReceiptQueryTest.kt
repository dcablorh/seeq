package com.example.locallens.search

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ReceiptQueryTest {
  @Test fun comparesGhsAmountsAgainstThePrintedMonth() {
    val query = checkNotNull(parseReceiptQuery("mobile money receipts above GHS 500 from November"))
    assertEquals("mobile money receipts", query.description)
    assertTrue(query.matches(50001L, LocalDate.of(2025, 11, 1)))
    assertFalse(query.matches(50000L, LocalDate.of(2025, 11, 1)))
    assertFalse(query.matches(60000L, LocalDate.of(2025, 12, 1)))
    assertFalse(query.matches(60000L, null))
  }

  @Test fun extractsLabeledAmountAndDayWithoutUsingBalance() {
    val fields = extractReceiptFields("Mobile money receipt\nAmount sent: GHS 1,250.05\nBalance: GHS 4000\nTransaction date: 16/11/2025")
    assertEquals(ReceiptFields(125005L, LocalDate.of(2025, 11, 16)), fields)
    assertNull(extractReceiptFields("Transaction receipt\nAmount: GHS 25\nAmount sent: GHS 50").pesewas)
    assertNull(extractReceiptFields("Transaction receipt\nDate: 31/11/2025").date)
  }

  @Test fun keepsExplicitCaptureDateSeparate() {
    val query = checkNotNull(parseReceiptQuery("receipts between GHS 10 and 20 captured in August"))
    assertNull(query.printedDate)
    assertEquals(8, QueryParser.parse(query.description).month)
    assertTrue(query.matches(2000L, null))
    assertFalse(query.matches(2001L, null))
    assertNull(parseReceiptQuery("text: above GHS 500"))
  }
}
