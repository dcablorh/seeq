package com.example.locallens.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionCueTest {
  @Test fun reducedMotionUsesStaticFinalPoseForEveryCue() {
    for (cue in MotionCue.entries) {
      assertEquals(PaperPose(0f, 1f, 1f), paperPose(cue, 0f, enabled = false))
      assertEquals(PaperPose(0f, 1f, 1f), paperPose(cue, 0.8f, enabled = false))
    }
  }

  @Test fun roleSpecificCuesSettleToTheSameStaticPose() {
    for (cue in MotionCue.entries) {
      val start = paperPose(cue, 0f, enabled = true)
      assertEquals(1f, start.travelFraction, 0f)
      assertEquals(cue.entryScale, start.scale, 0.0001f)
      assertEquals(cue.entryAlpha, start.alpha, 0.0001f)
      assertEquals(PaperPose(0f, 1f, 1f), paperPose(cue, 1f, enabled = true))
    }
    val acknowledged = paperPose(MotionCue.Receipt, 0.85f, enabled = true)
    assertTrue(acknowledged.scale > 1f && acknowledged.scale < 1.04f)
  }
}
