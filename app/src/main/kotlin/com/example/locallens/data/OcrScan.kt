package com.example.locallens.data

internal data class OcrScan(val pending: List<PhotoRecord>, val obsolete: List<Long>)

/** Both successful and failed attempts checkpoint one specific MediaStore revision. */
internal fun planOcrScan(visible: List<PhotoRecord>, completed: Map<Long, Long>): OcrScan {
  val revisions = visible.associate { it.id to it.modifiedMs }
  return OcrScan(
    pending = visible.filter { completed[it.id] != it.modifiedMs },
    obsolete = completed.keys.filter { revisions[it] != completed[it] },
  )
}
