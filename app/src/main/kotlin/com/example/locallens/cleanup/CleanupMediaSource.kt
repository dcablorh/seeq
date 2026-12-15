package com.example.locallens.cleanup

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.CancellationSignal
import android.os.Build
import android.provider.MediaStore

internal val CleanupPhoto.uri: Uri
  get() = ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(key.volume), key.id)

/** Queries only accessible image metadata. No write resolver methods and no new permission. */
internal class CleanupMediaSource(private val resolver: ContentResolver) {
  fun list(signal: CancellationSignal? = null): List<CleanupPhoto> =
    query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, signal) {
      it.sizeBytes >= LARGE_PHOTO_BYTES || looksLikeScreenshot(it)
    }

  fun find(uri: Uri): CleanupPhoto? = query(uri, null).singleOrNull()

  private fun query(
    uri: Uri,
    signal: CancellationSignal?,
    include: (CleanupPhoto) -> Boolean = { true },
  ): List<CleanupPhoto> {
    val cols = buildList {
      add(MediaStore.MediaColumns._ID)
      add(MediaStore.MediaColumns.VOLUME_NAME)
      add(MediaStore.MediaColumns.DISPLAY_NAME)
      add(MediaStore.MediaColumns.RELATIVE_PATH)
      add(MediaStore.MediaColumns.SIZE)
      add(MediaStore.Images.ImageColumns.DATE_TAKEN)
      add(MediaStore.MediaColumns.DATE_MODIFIED)
      if (Build.VERSION.SDK_INT >= 30) add(MediaStore.MediaColumns.GENERATION_ADDED)
    }.toTypedArray()
    val photos = ArrayList<CleanupPhoto>()
    val cursor = resolver.query(uri, cols, null, null, null, signal)
      ?: throw IllegalStateException("Couldn't read the photos available to Seeq")
    cursor.use {
      val id = it.getColumnIndexOrThrow(cols[0])
      val volume = it.getColumnIndexOrThrow(cols[1])
      val name = it.getColumnIndexOrThrow(cols[2])
      val path = it.getColumnIndexOrThrow(cols[3])
      val size = it.getColumnIndexOrThrow(cols[4])
      val date = it.getColumnIndexOrThrow(cols[5])
      val modified = it.getColumnIndexOrThrow(cols[6])
      val generation = if (Build.VERSION.SDK_INT >= 30) it.getColumnIndex(MediaStore.MediaColumns.GENERATION_ADDED) else -1
      while (it.moveToNext()) {
        signal?.throwIfCanceled()
        val key = CleanupPhotoKey(it.getString(volume)?.takeIf(String::isNotBlank) ?: MediaStore.VOLUME_EXTERNAL, it.getLong(id))
        val dateMs = it.getLong(date).takeIf { ms -> ms > 0L } ?: it.getLong(modified).coerceAtLeast(0L) * 1000L
        val photo = CleanupPhoto(
          key, it.getString(name), it.getString(path), it.getLong(size), dateMs,
          modifiedSeconds = it.getLong(modified),
          generationAdded = if (generation >= 0) it.getLong(generation) else 0L,
        )
        if (include(photo)) photos += photo
      }
    }
    return photos
  }
}
