package com.example.locallens.search

import com.example.locallens.data.PhotoRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class HybridSearchTest {
  @Test fun visualAndLiteralChannelsAreInterleavedWithoutRepeats() {
    val photo = { id: Long -> PhotoRecord(id, 0) }
    val visual = listOf(photo(2), photo(7), photo(3))
    val text = listOf(photo(2), photo(4), photo(8))
    assertEquals(listOf(2L, 7L, 4L, 3L, 8L), mergeSearchChannels(visual, text, 9).map { it.id })
    assertEquals(listOf(2L, 7L), mergeSearchChannels(visual, text, 2).map { it.id })
    assertEquals(listOf(2L, 4L, 8L), mergeSearchChannels(emptyList(), text, 3).map { it.id })
  }
}