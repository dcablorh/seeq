package com.example.locallens.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrScanTest {
  private val library = (1L..251L).map { PhotoRecord(it, 0, 1000) }

  @Test fun failedBatchYieldsTheNextPhotoAfterRestart() {
    val initial = planOcrScan(library, emptyMap())
    val failed = initial.pending.take(250).associate { it.id to it.modifiedMs }
    val restarted = planOcrScan(library, failed)
    assertEquals(listOf(251L), restarted.pending.map { it.id })
    val completed = failed + (251L to 1000L)
    assertTrue(planOcrScan(library, completed).pending.isEmpty())
  }

  @Test fun resumesAtFirstUncommittedPhotoAfterInterruption() {
    val committed = library.take(137).associate { it.id to it.modifiedMs }
    assertEquals(library.drop(137), planOcrScan(library, committed).pending)
  }

  @Test fun editsInvalidatePriorAttemptsAndRevocationPurgesState() {
    val committed = mapOf(1L to 1000L, 2L to 1000L, 3L to 1000L)
    val edited = PhotoRecord(1, 0, 2000)
    val visible = listOf(edited, library[2])
    val scan = planOcrScan(visible, committed)
    assertEquals(listOf(edited), scan.pending)
    assertEquals(setOf(1L, 2L), scan.obsolete.toSet())
    assertEquals(visible, planOcrScan(visible, emptyMap()).pending)
  }
}
