package com.example.locallens.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupReviewTest {
  private fun photo(
    id: Long,
    name: String? = null,
    path: String? = null,
    bytes: Long = 0,
    date: Long = id,
    volume: String = "external_primary",
  ) = CleanupPhoto(CleanupPhotoKey(volume, id), name, path, bytes, date)

  @Test fun findsScreenshotFolderAndPrefixButNotANameMention() {
    assertTrue(looksLikeScreenshot(photo(1, "IMG.png", "Pictures/ScreenShots/")))
    assertTrue(looksLikeScreenshot(photo(2, "Screenshot_2026.png", "Pictures/")))
    assertTrue(looksLikeScreenshot(photo(3, "Screen-Shot 1.png")))
    assertFalse(looksLikeScreenshot(photo(4, "screenshotter.png", "OtherScreenshots/")))
    assertFalse(looksLikeScreenshot(photo(5, "Notes about screenshots.jpg")))
    assertFalse(looksLikeScreenshot(photo(6)))
  }

  @Test fun groupsByExplicitThresholdAndSortsLargestFirst() {
    val photos = listOf(
      photo(1, "Screenshot.png", bytes = LARGE_PHOTO_BYTES, date = 50),
      photo(2, bytes = LARGE_PHOTO_BYTES - 1),
      photo(3, path = "screenshots/", bytes = LARGE_PHOTO_BYTES + 2, date = 60),
      photo(3, path = "screenshots/", bytes = LARGE_PHOTO_BYTES + 2, date = 60),
      photo(3, bytes = LARGE_PHOTO_BYTES + 5, volume = "sd-card"),
    )
    assertEquals(listOf(photos[4], photos[2], photos[0]), cleanupGroup(photos, CleanupGroup.LargePhotos))
    assertEquals(listOf(photos[2], photos[0]), cleanupGroup(photos, CleanupGroup.Screenshots))
  }

  @Test fun combinedReviewShowsEachSuggestionOnce() {
    val screenshot = photo(1, "Screenshot.png")
    val overlapping = photo(2, "Screenshot_02.png", bytes = LARGE_PHOTO_BYTES)
    val large = photo(3, bytes = LARGE_PHOTO_BYTES + 1)
    val ordinary = photo(4)

    assertEquals(
      listOf(overlapping, screenshot, large),
      cleanupReviewPhotos(listOf(ordinary, screenshot, large, overlapping)),
    )
  }

  @Test fun keepsQueueAndUndoConsistentAcrossOverlappingGroups() {
    val a = photo(1)
    val b = photo(2)
    val c = photo(3)
    val chosen = ReviewLedger().decide(a.key, ReviewChoice.Clear).decide(c.key, ReviewChoice.Keep)
    assertEquals(listOf(b), chosen.remaining(listOf(a, b, c)))
    assertEquals(listOf(a), chosen.binPhotos(listOf(a, b, c)))
    assertEquals(chosen, chosen.decide(a.key, ReviewChoice.Keep))
    val undo = chosen.undo()
    assertEquals(listOf(b, c), undo.remaining(listOf(a, b, c)))
    assertEquals(emptyList<CleanupPhoto>(), undo.undo().binPhotos(listOf(a, b, c)))
  }

  @Test fun outgoingCardActionsNeverTouchTheNextCard() {
    val a = photo(1)
    val b = photo(2)
    val group = listOf(a, b)
    val chosen = ReviewLedger().decideTop(group, a.key, ReviewChoice.Clear)
    assertEquals(chosen, chosen.decideTop(group, a.key, ReviewChoice.Keep))
    assertEquals(listOf(b), chosen.remaining(group))
    assertEquals(listOf(b), chosen.decideTop(group, b.key, ReviewChoice.Keep).undo().remaining(group))
    assertEquals(group, chosen.restore(a.key).remaining(group))
    assertTrue(chosen.restore(a.key).binPhotos(group).isEmpty())
  }

  @Test fun changingVisibleAccessDropsPriorInvisibleChoices() {
    val a = photo(1)
    val b = photo(2)
    val chosen = ReviewLedger().decide(b.key, ReviewChoice.Clear).decide(a.key, ReviewChoice.Keep)
    val visible = chosen.retainVisible(listOf(b))
    assertEquals(listOf(b), visible.binPhotos(listOf(b)))
    assertEquals(listOf(b), visible.undo().remaining(listOf(b)))
    assertEquals(emptyList<CleanupPhoto>(), visible.binPhotos(emptyList()))
  }

  @Test fun persistedBinRetainsUnconfirmedPhotosAndForgetsDeletedOnes() {
    val a = photo(1)
    val b = photo(2)
    val candidates = listOf(a, b)
    val ledger = ReviewLedger().decideTop(candidates, a.key, ReviewChoice.Clear)
      .decideTop(candidates, b.key, ReviewChoice.Clear)

    val recovered = decodeReviewLedger(ledger.encode())
    assertEquals(listOf(b, a), recovered.binPhotos(candidates))
    assertEquals(listOf(b), recovered.removeDeleted(setOf(a.key)).binPhotos(candidates))
  }

  @Test fun aChangedPhotoMustBeReviewedAgainBeforeItCanBeDeleted() {
    val original = photo(1, name = "Screenshot_original.webp", bytes = 100)
    val replacement = original.copy(name = "Screenshot_replacement.webp", generationAdded = 2)
    val ledger = ReviewLedger().decideTop(listOf(original), original.key, ReviewChoice.Clear)

    assertEquals(listOf(original), ledger.binPhotos(listOf(original)))
    assertTrue(ledger.binPhotos(listOf(replacement)).isEmpty())
    assertEquals(listOf(replacement), ledger.retainVisible(listOf(replacement)).remaining(listOf(replacement)))
  }

  @Test fun smallOrInvalidSwipesNeverQueueAnItem() {
    assertNull(swipeDecision(-80f, 320f))
    assertNull(swipeDecision(80f, 320f))
    assertNull(swipeDecision(Float.NaN, 320f))
    assertNull(swipeDecision(400f, 0f))
    assertEquals(ReviewChoice.Clear, swipeDecision(-90f, 320f))
    assertEquals(ReviewChoice.Keep, swipeDecision(90f, 320f))
  }

  @Test fun deliberateFlickCommitsButTapAndReverseFlickDoNot() {
    assertEquals(ReviewChoice.Clear, releaseDecision(-52f, 320f, -900f))
    assertEquals(ReviewChoice.Keep, releaseDecision(52f, 320f, 900f))
    assertNull(releaseDecision(-10f, 320f, -900f))
    assertNull(releaseDecision(-52f, 320f, 900f))
    assertNull(releaseDecision(-52f, 320f, -50f))
    assertEquals(ReviewChoice.Clear, releaseDecision(-90f, 320f, 0f))
  }

  @Test fun aggregatesKnownSizesWithoutCountingAmbiguousOrRepeatedBytes() {
    val a = photo(1, bytes = 400)
    assertEquals(400L, totalKnownBytes(listOf(a, a, photo(2, bytes = -50))))
    assertEquals(Long.MAX_VALUE, totalKnownBytes(listOf(photo(1, bytes = Long.MAX_VALUE), photo(2, bytes = 2))))
  }
}
