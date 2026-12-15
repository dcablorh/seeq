package com.example.locallens.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStateTest {
  @Test fun welcomeAlwaysWaitsForAnExplicitContinue() {
    assertEquals(SetupAdvance.Stay, setupAdvance(SetupStage.Welcome, true, true))
    assertEquals(SetupStage.Photos, continueFromWelcome(false))
    assertEquals(SetupStage.Search, continueFromWelcome(true))
  }

  @Test fun photoPermissionDenialDoesNotAdvanceEvenWithModelInstalled() {
    assertEquals(SetupAdvance.Stay, setupAdvance(SetupStage.Photos, false, true))
    assertEquals(SetupAdvance.SetUpSearch, setupAdvance(SetupStage.Photos, true, false))
  }

  @Test fun modelReadyOnlyOpensSearchIfPhotosRemainAvailable() {
    assertEquals(SetupAdvance.Stay, setupAdvance(SetupStage.Search, true, false))
    assertEquals(SetupAdvance.OpenSearch, setupAdvance(SetupStage.Search, true, true))
    assertEquals(SetupAdvance.AskForPhotos, setupAdvance(SetupStage.Search, false, true))
  }

  @Test fun choosingCleanupNeverRequiresSearchSetup() {
    val cleanup = SetupDestination.Cleanup
    assertEquals(SetupAdvance.Stay, setupAdvance(SetupStage.Welcome, true, false, cleanup))
    assertEquals(SetupAdvance.Stay, setupAdvance(SetupStage.Photos, false, false, cleanup))
    assertEquals(SetupAdvance.OpenCleanup, setupAdvance(SetupStage.Photos, true, false, cleanup))
    assertEquals(SetupAdvance.OpenCleanup, setupAdvance(SetupStage.Search, true, false, cleanup))
  }

  @Test fun cleanupMayOpenAfterPhotosWithoutAnyModel() {
    assertTrue(canOpenCleanup(SetupStage.Search, true))
    assertFalse(canOpenCleanup(SetupStage.Search, false))
    assertFalse(canOpenCleanup(SetupStage.Photos, true))
    assertFalse(canOpenCleanup(SetupStage.Welcome, true))
  }
}
