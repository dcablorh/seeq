package com.example.locallens.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingStateTest {
  @Test fun welcomeAndDeniedPermissionDoNotAdvance() {
    for (destination in SetupDestination.entries) {
      assertNull(completedSetup(SetupStage.Welcome, true, destination))
      assertNull(completedSetup(SetupStage.Photos, false, destination))
    }
  }

  @Test fun photoAccessOpensTheChosenWorkspaceWithoutModelSetup() {
    for (destination in SetupDestination.entries) {
      assertEquals(destination, completedSetup(SetupStage.Photos, true, destination))
    }
  }
}
