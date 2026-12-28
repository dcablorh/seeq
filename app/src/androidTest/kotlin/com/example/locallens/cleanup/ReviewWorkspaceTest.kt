package com.example.locallens.cleanup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.example.locallens.ui.theme.LocalLensTheme
import org.junit.Rule
import org.junit.Test

class ReviewWorkspaceTest {
  @get:Rule val compose = createComposeRule()

  @Test fun swipeAndButtonAdvanceImmediatelyAndUndoRestores() {
    val photos = listOf(
      CleanupPhoto(CleanupPhotoKey("external_primary", Long.MAX_VALUE - 1), "First.png", null, 100, 1),
      CleanupPhoto(CleanupPhotoKey("external_primary", Long.MAX_VALUE - 2), "Second.png", null, 100, 2),
    )
    compose.setContent {
      var ledger by remember { mutableStateOf(ReviewLedger()) }
      LocalLensTheme {
        ReviewWorkspace(
          modifier = androidx.compose.ui.Modifier.fillMaxSize(), remaining = ledger.remaining(photos), total = photos.size,
          binCount = ledger.binPhotos(photos).size, canUndo = ledger.marks.isNotEmpty(),
          caption = { "Photo" }, message = null, onBack = {}, onUndo = { ledger = ledger.undo() }, onOpenBin = {},
          onChoice = { photo, choice ->
            val next = ledger.decideTop(photos, photo.key, choice)
            val accepted = next !== ledger
            ledger = next
            accepted
          },
        )
      }
    }
    compose.onNodeWithText("0 of 2 reviewed").assertIsDisplayed()
    compose.onNodeWithText("Move to bin").assertIsDisplayed()
    compose.onNodeWithText("Undo").assertIsDisplayed()
    compose.onNodeWithTag("review-deck").performTouchInput { swipeLeft() }
    compose.onNodeWithText("1 of 2 reviewed").assertIsDisplayed()
    compose.onNodeWithText("Recycle Bin (1)").assertIsDisplayed()
    compose.onNodeWithText("Second.png").assertIsDisplayed()
    compose.onNodeWithText("Keep").performClick()
    compose.onNodeWithText("2 of 2 reviewed").assertIsDisplayed()
    compose.onNodeWithText("Review complete").assertIsDisplayed()
    compose.onNodeWithText("Undo").performClick()
    compose.onNodeWithText("1 of 2 reviewed").assertIsDisplayed()
    compose.onNodeWithText("Second.png").assertIsDisplayed()
  }
}
