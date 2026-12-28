package com.example.locallens.cleanup

import java.util.Locale

internal const val LARGE_PHOTO_BYTES = 8_000_000L

internal data class CleanupPhotoKey(val volume: String, val id: Long)

internal data class CleanupPhoto(
  val key: CleanupPhotoKey,
  val name: String?,
  val relativePath: String?,
  val sizeBytes: Long,
  val takenMs: Long,
  val modifiedSeconds: Long = 0L,
  val generationAdded: Long = 0L,
) {
  val estimatedBytes: Long get() = sizeBytes.coerceAtLeast(0)
}

internal enum class CleanupGroup(val label: String) {
  Screenshots("Screenshots"),
  LargePhotos("Large photos"),
}

internal enum class ReviewChoice { Keep, Clear }

internal data class ReviewMark(val key: CleanupPhotoKey, val choice: ReviewChoice, val snapshot: CleanupPhoto? = null)

/** Records review choices separately from any deletion request. */
internal data class ReviewLedger(val marks: List<ReviewMark> = emptyList()) {
  private val decided: Set<CleanupPhotoKey> = marks.mapTo(HashSet(), ReviewMark::key)

  fun remaining(group: List<CleanupPhoto>): List<CleanupPhoto> = group.filter { it.key !in decided }

  fun decide(key: CleanupPhotoKey, choice: ReviewChoice, snapshot: CleanupPhoto? = null): ReviewLedger =
    if (key in decided) this else copy(marks = marks + ReviewMark(key, choice, snapshot))

  /** A second click from an outgoing card can never act on the newly exposed card. */
  fun decideTop(group: List<CleanupPhoto>, key: CleanupPhotoKey, choice: ReviewChoice): ReviewLedger =
    group.firstOrNull { it.key !in decided }
      ?.takeIf { it.key == key }
      ?.let { decide(key, choice, it) } ?: this

  fun restore(key: CleanupPhotoKey): ReviewLedger =
    if (marks.none { it.key == key && it.choice == ReviewChoice.Clear }) this
    else copy(marks = marks.filterNot { it.key == key && it.choice == ReviewChoice.Clear })

  fun removeDeleted(keys: Set<CleanupPhotoKey>): ReviewLedger =
    copy(marks = marks.filterNot { it.key in keys })

  fun undo(): ReviewLedger = if (marks.isEmpty()) this else copy(marks = marks.dropLast(1))

  fun retainVisible(photos: List<CleanupPhoto>): ReviewLedger {
    val available = photos.associateBy(CleanupPhoto::key)
    val remaining = marks.filter { mark ->
      val current = available[mark.key]
      current != null && (mark.snapshot == null || mark.snapshot == current)
    }
    return if (remaining.size == marks.size) this else copy(marks = remaining)
  }

  fun binPhotos(photos: List<CleanupPhoto>): List<CleanupPhoto> {
    val byKey = photos.associateBy(CleanupPhoto::key)
    return marks.asReversed().mapNotNull { mark ->
      if (mark.choice == ReviewChoice.Clear) byKey[mark.key]?.takeIf { mark.snapshot == null || mark.snapshot == it } else null
    }
  }
}

/** Metadata-based hints only: named folders and file prefixes aren't proof of source. */
internal fun looksLikeScreenshot(photo: CleanupPhoto): Boolean {
  val segments = photo.relativePath.orEmpty().lowercase(Locale.ROOT).split('/')
  if (segments.any { it == "screenshots" || it == "screen shots" }) return true

  val name = photo.name.orEmpty().lowercase(Locale.ROOT)
  return listOf("screenshot", "screen shot", "screen_shot", "screen-shot").any { prefix ->
    name.startsWith(prefix) && name.getOrNull(prefix.length)?.let {
      it in " _-." || it in '0'..'9'
    } == true
  }
}

internal fun cleanupGroup(photos: List<CleanupPhoto>, group: CleanupGroup): List<CleanupPhoto> {
  val recent = compareByDescending<CleanupPhoto> { it.takenMs }.thenBy { it.key.volume }.thenByDescending { it.key.id }
  val distinct = photos.distinctBy(CleanupPhoto::key)
  return when (group) {
    CleanupGroup.Screenshots -> distinct.filter(::looksLikeScreenshot).sortedWith(recent)
    CleanupGroup.LargePhotos -> distinct.filter { it.sizeBytes >= LARGE_PHOTO_BYTES }
      .sortedWith(compareByDescending<CleanupPhoto> { it.sizeBytes }.then(recent))
  }
}

internal fun cleanupReviewPhotos(photos: List<CleanupPhoto>): List<CleanupPhoto> =
  (cleanupGroup(photos, CleanupGroup.Screenshots) + cleanupGroup(photos, CleanupGroup.LargePhotos))
    .distinctBy(CleanupPhoto::key)

internal fun swipeDecision(offset: Float, width: Float): ReviewChoice? {
  if (!offset.isFinite() || !width.isFinite() || width <= 0f) return null
  val threshold = width * 0.27f
  return when {
    offset >= threshold -> ReviewChoice.Keep
    offset <= -threshold -> ReviewChoice.Clear
    else -> null
  }
}

/** A deliberate fast flick may commit even if the finger travels less than the distance threshold.
 * Require real travel and matching direction; taps, short movements and reverse flings cannot queue.
 */
internal fun releaseDecision(offset: Float, width: Float, velocity: Float): ReviewChoice? {
  if (!offset.isFinite() || !width.isFinite() || width <= 0f) return null
  swipeDecision(offset, width)?.let { return it }
  if (!velocity.isFinite() || kotlin.math.abs(offset) < width * .12f
    || kotlin.math.abs(velocity) < width * 1.2f) return null
  return when {
    offset > 0f && velocity > 0f -> ReviewChoice.Keep
    offset < 0f && velocity < 0f -> ReviewChoice.Clear
    else -> null
  }
}

internal fun totalKnownBytes(photos: List<CleanupPhoto>): Long =
  photos.distinctBy(CleanupPhoto::key).fold(0L) { sum, item ->
    sum + item.estimatedBytes.coerceAtMost(Long.MAX_VALUE - sum)
  }
