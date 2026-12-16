package com.example.locallens.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.locallens.search.OcrWords
import com.example.locallens.search.ReceiptEvidence
import com.example.locallens.search.ReceiptQuery
import java.io.File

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
    it.execSQL("CREATE TABLE IF NOT EXISTS photo_receipt(media_id INTEGER PRIMARY KEY, amount_pesewas INTEGER, transaction_day INTEGER)")
    open = it
  }

  @Synchronized fun pending(token: Long, visible: List<PhotoRecord>): List<PhotoRecord> {
    if (session() != token) return emptyList()
    val database = db()
    val completed = HashMap<Long, Long>()
    database.rawQuery(
      "SELECT media_id, changed_ms FROM photo_revision UNION ALL SELECT media_id, changed_ms FROM photo_failure",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) completed[cursor.getLong(0)] = cursor.getLong(1)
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
    // Existing OCR rows need one additional pass for labeled receipt evidence. Use the same
    // bounded worker/checkpoint mechanism, preserving old text search until the revisit.
    val revisitIds = HashSet<Long>()
    database.rawQuery("SELECT photo_revision.media_id FROM photo_revision LEFT JOIN photo_receipt ON photo_revision.media_id=photo_receipt.media_id WHERE photo_receipt.media_id IS NULL", null).use { cursor ->
      while (cursor.moveToNext()) revisitIds.add(cursor.getLong(0))
    }
    val pendingIds = plan.pending.mapTo(HashSet()) { it.id }
    return visible.filter { it.id in pendingIds || it.id in revisitIds }
  }

  @Synchronized fun record(token: Long, photo: PhotoRecord, recognized: String?, current: () -> Boolean) {
    if (!enabled || generation != token) return
    val database = db()
    // Include a blank revision for a successfully-read image with no text, so it isn't reprocessed each run.
    val words = recognized?.let { OcrWords.normalize(it, 4096) }
    val evidence = recognized?.let { ReceiptEvidence.extract(it) }
    database.beginTransaction()
    try {
      val id = photo.id
      val arg = arrayOf(id.toString())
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
      if (evidence != null) {
        val fields = ContentValues().apply {
          put("media_id", id)
          evidence.amountPesewas?.let { put("amount_pesewas", it) }
          evidence.transactionEpochDay?.let { put("transaction_day", it) }
        }
        database.insertOrThrow("photo_receipt", null, fields)
      }
      database.setTransactionSuccessful()
    } finally { database.endTransaction() }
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

  /** Structured evidence is accepted only from a successful, current OCR revision. */
  @Synchronized internal fun searchReceipts(query: ReceiptQuery, visible: Map<Long, PhotoRecord>, limit: Int): List<PhotoRecord> {
    if (!enabled || visible.isEmpty() || limit <= 0) return emptyList()
    val hits = ArrayList<Pair<PhotoRecord, Long?>>()
    db().rawQuery(
      "SELECT r.media_id, r.amount_pesewas, r.transaction_day, v.changed_ms FROM photo_receipt r JOIN photo_revision v ON r.media_id=v.media_id WHERE r.amount_pesewas IS NOT NULL",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        val item = visible[cursor.getLong(0)] ?: continue
        if (item.modifiedMs != cursor.getLong(3)) continue
        val day = if (cursor.isNull(2)) null else cursor.getLong(2)
        if (query.matches(cursor.getLong(1), day)) hits += item to day
      }
    }
    return hits.sortedWith(compareByDescending<Pair<PhotoRecord, Long?>> { it.second ?: Long.MIN_VALUE }
      .thenByDescending { it.first.takenMs }.thenByDescending { it.first.id }).take(limit).map { it.first }
  }
}
