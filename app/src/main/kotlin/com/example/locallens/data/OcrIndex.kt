package com.example.locallens.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.locallens.search.OcrWords
import com.example.locallens.search.ReceiptQuery
import com.example.locallens.search.extractReceiptFields
import java.io.File
import java.time.LocalDate

/** App-private Latin OCR, enabled by default. Text is indexed locally and excluded from backup. */
class OcrIndex(context: Context) {
  private val prefs = context.getSharedPreferences("seeq_text_search", Context.MODE_PRIVATE)
  private val file = File(context.noBackupFilesDir, "photo-text-v1.db")
  private var open: SQLiteDatabase? = null
  private var enabled = prefs.getBoolean("enabled", true)
  private var generation = 0L

  @Synchronized fun enabled(): Boolean = enabled

  @Synchronized fun setEnabled(value: Boolean) {
    if (value && !prefs.edit().putBoolean("enabled", true).commit()) {
      error("Could not enable local text search")
    }
    enabled = value
    generation++
    if (!value) {
      val saved = prefs.edit().putBoolean("enabled", false).commit()
      open?.close()
      open = null
      val cleared = !file.exists() || SQLiteDatabase.deleteDatabase(file)
      check(saved && cleared) { "Could not fully clear the text index; try turning it off again" }
    }
  }

  @Synchronized fun session(): Long? = generation.takeIf { enabled }

  private fun db(): SQLiteDatabase = open ?: SQLiteDatabase.openOrCreateDatabase(file, null).also {
    it.execSQL("CREATE TABLE IF NOT EXISTS photo_revision(media_id INTEGER PRIMARY KEY, changed_ms INTEGER NOT NULL)")
    it.execSQL("""CREATE VIRTUAL TABLE IF NOT EXISTS photo_words USING fts4(words, tokenize=unicode61 "remove_diacritics=0")""")
    it.execSQL("CREATE TABLE IF NOT EXISTS photo_failure(media_id INTEGER PRIMARY KEY, changed_ms INTEGER NOT NULL)")
    it.execSQL("CREATE TABLE IF NOT EXISTS photo_receipt(media_id INTEGER PRIMARY KEY, amount INTEGER, printed_day INTEGER)")
    open = it
  }

  @Synchronized fun pending(token: Long, visible: List<PhotoRecord>): List<PhotoRecord> {
    if (session() != token) return emptyList()
    val database = db()
    val completed = HashMap<Long, Long>()
    val needsReceiptScan = HashSet<Long>()
    database.rawQuery(
      "SELECT r.media_id, r.changed_ms, p.media_id FROM photo_revision r " +
        "LEFT JOIN photo_receipt p ON p.media_id=r.media_id UNION ALL SELECT media_id, changed_ms, media_id FROM photo_failure",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        val id = cursor.getLong(0)
        completed[id] = cursor.getLong(1)
        if (cursor.isNull(2)) needsReceiptScan += id
      }
    }
    val plan = planOcrScan(visible, completed)
    val dropped = plan.obsolete
    if (dropped.isNotEmpty()) {
      database.beginTransaction()
      try {
        for (id in dropped) {
          val arg = arrayOf(id.toString())
          database.delete("photo_failure", "media_id=?", arg)
          database.delete("photo_revision", "media_id=?", arg)
          database.delete("photo_words", "docid=?", arg)
          database.delete("photo_receipt", "media_id=?", arg)
        }
        database.setTransactionSuccessful()
      } finally { database.endTransaction() }
    }
    val changed = plan.pending.mapTo(HashSet()) { it.id }
    return visible.filter { it.id in changed || it.id in needsReceiptScan }
  }

  @Synchronized fun record(token: Long, photo: PhotoRecord, recognized: String?, current: () -> Boolean) {
    if (!enabled || generation != token) return
    val database = db()
    // Include a blank revision for a successfully-read image with no text, so it isn't reprocessed each run.
    val words = recognized?.let { OcrWords.normalize(it, 4096) }
    val receipt = recognized?.let(::extractReceiptFields)
    database.beginTransaction()
    try {
      val id = photo.id
      val arg = arrayOf(id.toString())
      if (recognized == null && current() && database.rawQuery(
          "SELECT 1 FROM photo_revision WHERE media_id=? AND changed_ms=?",
          arrayOf(id.toString(), photo.modifiedMs.toString()),
        ).use { it.moveToFirst() }) {
        // A failed upgrade scan can preserve text already indexed for this revision.
        database.insertWithOnConflict("photo_receipt", null, ContentValues().apply {
          put("media_id", id)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        database.setTransactionSuccessful()
        return
      }
      database.delete("photo_words", "docid=?", arg)
      database.delete("photo_revision", "media_id=?", arg)
      database.delete("photo_failure", "media_id=?", arg)
      database.delete("photo_receipt", "media_id=?", arg)
      if (!current()) {
        database.setTransactionSuccessful()
        return
      }
      if (!words.isNullOrBlank()) {
        val content = ContentValues().apply { put("docid", id); put("words", words) }
        database.insertOrThrow("photo_words", null, content)
      }
      val revision = ContentValues().apply {
        put("media_id", id)
        put("changed_ms", photo.modifiedMs)
      }
      val table = if (recognized == null) "photo_failure" else "photo_revision"
      database.insertOrThrow(table, null, revision)
      if (receipt != null) {
        database.insertOrThrow("photo_receipt", null, ContentValues().apply {
          put("media_id", id)
          receipt.pesewas?.let { put("amount", it) }
          receipt.date?.let { put("printed_day", it.toEpochDay()) }
        })
      }
      database.setTransactionSuccessful()
    } finally { database.endTransaction() }
  }

  @Synchronized internal fun filterReceipts(query: ReceiptQuery, visible: Map<Long, PhotoRecord>): Map<Long, PhotoRecord> {
    if (!enabled || visible.isEmpty()) return emptyMap()
    val matches = LinkedHashMap<Long, PhotoRecord>()
    db().rawQuery(
      "SELECT p.media_id, p.amount, p.printed_day, r.changed_ms FROM photo_receipt p " +
        "JOIN photo_revision r ON p.media_id=r.media_id WHERE p.amount IS NOT NULL OR p.printed_day IS NOT NULL",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        val item = visible[cursor.getLong(0)] ?: continue
        if (item.modifiedMs != cursor.getLong(3)) continue
        val amount = if (cursor.isNull(1)) null else cursor.getLong(1)
        val date = if (cursor.isNull(2)) null else LocalDate.ofEpochDay(cursor.getLong(2))
        if (query.matches(amount, date)) {
          val evidence = listOfNotNull(
            amount?.let { "GHS ${java.math.BigDecimal.valueOf(it, 2).toPlainString()}" },
            date?.let { "Printed date $it" },
          ).joinToString(" · ")
          matches[item.id] = PhotoRecord(item.id, item.takenMs, item.modifiedMs, evidence)
        }
      }
    }
    return matches
  }

  /** A current MediaStore snapshot is mandatory; revoked or modified media are never returned. */
  @Synchronized fun search(phrase: String, visible: Map<Long, PhotoRecord>, limit: Int): List<PhotoRecord> {
    if (!enabled || phrase.isBlank() || visible.isEmpty() || limit <= 0) return emptyList()
    val out = ArrayList<PhotoRecord>()
    db().rawQuery(
      "SELECT photo_words.docid, photo_words.words, photo_revision.changed_ms FROM photo_words " +
        "JOIN photo_revision ON photo_words.docid=photo_revision.media_id WHERE photo_words MATCH ?",
      arrayOf("\"$phrase\""),
    ).use { cursor ->
      while (cursor.moveToNext()) {
        val item = visible[cursor.getLong(0)] ?: continue
        if (item.modifiedMs != cursor.getLong(2) || !OcrWords.containsPhrase(cursor.getString(1), phrase)) continue
        out.add(item)
      }
    }
    return out.sortedWith(compareByDescending<PhotoRecord> { it.takenMs }.thenByDescending { it.id }).take(limit)
  }
}
