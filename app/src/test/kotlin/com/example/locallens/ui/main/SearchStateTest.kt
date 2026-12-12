package com.example.locallens.ui.main

import com.example.locallens.data.PhotoRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchStateTest {
  @Test
  fun `editing drops stale photos and shows pending before debounce ends`() {
    val first = SearchState().edit("blue car")
    val settled = first.complete(first.request, listOf(PhotoRecord(1, 10)))

    val edit = settled.edit("red car")
    assertTrue(edit.searching)
    assertTrue(edit.results.isEmpty())
    assertSame(edit, edit.complete(first.request, listOf(PhotoRecord(2, 20))))
    val current = edit.complete(edit.request, listOf(PhotoRecord(3, 30)))
    assertFalse(current.searching)
    assertEquals(listOf(3L), current.results.map { it.id })
  }

  @Test
  fun `retyping the same text cannot adopt an earlier request after an intervening edit`() {
    val first = SearchState().edit("invoice")
    val current = first.edit("receipt").edit("invoice")

    assertSame(current, current.complete(first.request, error = "Old failure"))
    assertSame(current, current.edit("invoice"))
    assertNull(current.error)
    assertTrue(current.searching)
  }

  @Test
  fun `clearing returns to the library and an old error cannot replace it`() {
    val pending = SearchState().edit("blue car")
    val cleared = pending.edit(" ")

    assertSame(cleared, cleared.complete(pending.request, error = "Old failure"))
    assertFalse(cleared.searching)
    assertTrue(cleared.results.isEmpty())
    assertNull(cleared.error)
  }

  @Test
  fun `only a complete current request surfaces its error`() {
    val pending = SearchState().edit("blue car")
    val errored = pending.complete(pending.request, error = "Current failure")

    assertFalse(errored.searching)
    assertEquals("Current failure", errored.error)
    assertNull(errored.edit("red car").error)
  }
}
