package com.example.locallens.cleanup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal fun ReviewLedger.encode(): String = JSONArray().apply {
  marks.forEach { mark ->
    put(JSONObject().apply {
      put("volume", mark.key.volume)
      put("id", mark.key.id)
      put("choice", mark.choice.name)
      mark.snapshot?.let { photo ->
        put("photo", JSONObject().apply {
          put("name", photo.name)
          put("path", photo.relativePath)
          put("size", photo.sizeBytes)
          put("taken", photo.takenMs)
          put("modified", photo.modifiedSeconds)
          put("generation", photo.generationAdded)
        })
      }
    })
  }
}.toString()

internal fun decodeReviewLedger(encoded: String?): ReviewLedger {
  if (encoded == null) return ReviewLedger()
  return try {
    val entries = JSONArray(encoded)
    ReviewLedger(List(entries.length()) { index ->
      val entry = entries.getJSONObject(index)
      val key = CleanupPhotoKey(entry.getString("volume"), entry.getLong("id"))
      val photo = entry.optJSONObject("photo")?.let {
        CleanupPhoto(
          key = key,
          name = if (it.isNull("name")) null else it.getString("name"),
          relativePath = if (it.isNull("path")) null else it.getString("path"),
          sizeBytes = it.getLong("size"),
          takenMs = it.getLong("taken"),
          modifiedSeconds = it.getLong("modified"),
          generationAdded = it.getLong("generation"),
        )
      }
      ReviewMark(key, ReviewChoice.valueOf(entry.getString("choice")), photo)
    })
  } catch (_: JSONException) {
    ReviewLedger()
  } catch (_: IllegalArgumentException) {
    ReviewLedger()
  }
}
