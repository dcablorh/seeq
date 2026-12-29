package com.example.locallens.search

import com.example.locallens.data.PhotoRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class HybridSearchTest {
  private fun p(id: Long) = PhotoRecord(id, 0)

  @Test fun overlapPromotesConsensusAndDeduplicatesWithStableTies() {
    val visual = listOf(p(1), p(2), p(3), p(2))
    val literal = listOf(p(4), p(3), p(2))
    assertEquals(listOf(2L, 3L, 1L, 4L), mergeSearchChannels(visual, literal, 10).map { it.id })
    assertEquals(listOf(2L, 3L), mergeSearchChannels(visual, literal, 2).map { it.id })
    assertEquals(emptyList<Long>(), mergeSearchChannels(visual, literal, 0).map { it.id })
  }

  @Test fun agreementCanOvertakeBothSeparateLeaders() {
    val visual = listOf(p(1), p(2), p(3))
    val literal = listOf(p(4), p(3), p(5))
    // Previous alternating rank placed 1 first and 3 fourth. RRF promotes 3.
    assertEquals(listOf(3L, 1L, 4L, 2L, 5L), mergeSearchChannels(visual, literal, 10).map { it.id })
    assertEquals(listOf(3L), mergeSearchChannels(visual, literal, 10, requireBoth = true).map { it.id })
    assertEquals(emptyList<Long>(), mergeSearchChannels(visual, listOf(p(9)), 10, requireBoth = true).map { it.id })
  }

  @Test fun singleChannelPreservesItsRankingAndTopK() {
    val visual = listOf(p(8), p(7), p(6))
    val literal = listOf(p(4), p(3), p(2))
    assertEquals(listOf(8L, 7L), mergeSearchChannels(visual, emptyList(), 2).map { it.id })
    assertEquals(listOf(4L, 3L), mergeSearchChannels(emptyList(), literal, 2).map { it.id })
    assertEquals(emptyList<Long>(), mergeSearchChannels(emptyList(), literal, 2, requireBoth = true).map { it.id })
  }
}
