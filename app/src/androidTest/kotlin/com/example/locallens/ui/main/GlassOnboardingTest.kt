package com.example.locallens.ui.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.locallens.ui.theme.LocalLensTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class GlassOnboardingTest {
  @get:Rule val compose = createComposeRule()

  @Test fun fourStagesKeepSearchAvailableAndShowInteractiveExamples() {
    var destination: Boolean? = null
    compose.setContent {
      LocalLensTheme { OnboardingFlow(true, {}, { destination = it }) }
    }
    compose.onNodeWithText("1 of 4").assertIsDisplayed()
    compose.onNodeWithText("Get started").performClick()
    compose.onNodeWithText("2 of 4").assertIsDisplayed()
    compose.onNodeWithText("Receipts").performScrollTo().performClick()
    compose.onNodeWithText("Receipts").assertIsSelected()
    compose.onNodeWithText("Receipts above GHS 500").assertIsDisplayed()
    compose.onNodeWithText("Continue").performClick()
    compose.onNodeWithText("3 of 4").assertIsDisplayed()
    compose.onNodeWithText("Search photos").performClick()
    compose.onNodeWithText("4 of 4").assertIsDisplayed()
    compose.runOnIdle { assertNull(destination) }
    compose.onNodeWithText("Open Seeq").performClick()
    compose.runOnIdle { assertEquals(false, destination) }
  }

  @Test fun cleanupRemainsAnOnboardingDestinationAndBackIsAvailable() {
    var destination: Boolean? = null
    compose.setContent {
      LocalLensTheme { OnboardingFlow(true, {}, { destination = it }) }
    }
    compose.onNodeWithText("Get started").performClick()
    compose.onNodeWithText("Continue").performClick()
    compose.onNodeWithText("Back").performClick()
    compose.onNodeWithText("2 of 4").assertIsDisplayed()
    compose.onNodeWithText("Continue").performClick()
    compose.onNodeWithText("Clean up").performClick()
    compose.onNodeWithText("Open Seeq").performClick()
    compose.runOnIdle { assertEquals(true, destination) }
  }

  @Test fun withoutPhotoAccessTheFourthStageRequestsPermission() {
    compose.setContent {
      LocalLensTheme { OnboardingFlow(false, {}, {}) }
    }
    compose.onNodeWithText("Get started").performClick()
    compose.onNodeWithText("Continue").performClick()
    compose.onNodeWithText("Search photos").performClick()
    compose.onNodeWithText("4 of 4").assertIsDisplayed()
    compose.onNodeWithText("You choose what Seeq sees.").assertIsDisplayed()
  }
}
