package com.example.locallens.ui.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.locallens.ui.theme.LocalLensTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GlassOnboardingTest {
  @get:Rule val compose = createComposeRule()

  @Test fun selectingAnExampleUpdatesThePromptAndKeepsSearchAvailable() {
    var destination: Boolean? = null
    compose.setContent {
      LocalLensTheme {
        OnboardingFlow(hasAccess = true, onAccessGranted = {}, onFinished = { destination = it })
      }
    }

    // The example playground is inside a scrollable welcome page.
    compose.onNodeWithText("Receipts").performScrollTo().performClick()
    compose.onNodeWithText("Receipts").assertIsSelected()
    compose.onNodeWithText("Receipts above GHS 500").assertIsDisplayed()
    compose.onNodeWithText("Search photos").performClick()
    compose.runOnIdle { assertEquals(false, destination) }
  }

  @Test fun cleanupRemainsAnOnboardingDestination() {
    var destination: Boolean? = null
    compose.setContent {
      LocalLensTheme {
        OnboardingFlow(hasAccess = true, onAccessGranted = {}, onFinished = { destination = it })
      }
    }
    compose.onNodeWithText("Clean up").performClick()
    compose.runOnIdle { assertEquals(true, destination) }
  }
}
