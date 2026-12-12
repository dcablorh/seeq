package com.example.locallens.cleanup

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.CancellationSignal
import android.provider.MediaStore

internal val CleanupPhoto.uri: Uri
  get() = ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(key.volume), key.id)

/** Queries only accessible image metadata. No write resolver methods and no new permission. */
internal class CleanupMediaSource(private val resolver: ContentResolver) {
  fun list(signal: CancellationSignal? = null): List<CleanupPhoto> {
    val cols = arrayOf(
      MediaStore.MediaColumns._ID,
      MediaStore.MediaColumns.VOLUME_NAME,
      MediaStore.MediaColumns.DISPLAY_NAME,
      MediaStore.MediaColumns.RELATIVE_PATH,
      MediaStore.MediaColumns.SIZE,
      MediaStore.Images.ImageColumns.DATE_TAKEN,
      MediaStore.MediaColumns.DATE_MODIFIED,
    )
    val photos = ArrayList<CleanupPhoto>()
    val cursor = resolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cols, null, null, null, signal)
      ?: throw IllegalStateException("Couldn't read the photos available to Seeq")
    cursor.use {
      val id = it.getColumnIndexOrThrow(cols[0])
      val volume = it.getColumnIndexOrThrow(cols[1])
      val name = it.getColumnIndexOrThrow(cols[2])
      val path = it.getColumnIndexOrThrow(cols[3])
      val size = it.getColumnIndexOrThrow(cols[4])
      val date = it.getColumnIndexOrThrow(cols[5])
      val modified = it.getColumnIndexOrThrow(cols[6])
      while (it.moveToNext()) {
        signal?.throwIfCanceled()
        val key = CleanupPhotoKey(it.getString(volume)?.takeIf(String::isNotBlank) ?: MediaStore.VOLUME_EXTERNAL, it.getLong(id))
        val dateMs = it.getLong(date).takeIf { ms -> ms > 0L } ?: it.getLong(modified).coerceAtLeast(0L) * 1000L
        val photo = CleanupPhoto(key, it.getString(name), it.getString(path), it.getLong(size), dateMs)
        if (photo.sizeBytes >= LARGE_PHOTO_BYTES || looksLikeScreenshot(photo)) photos += photo
      }
    }
    return photos
  }
}
