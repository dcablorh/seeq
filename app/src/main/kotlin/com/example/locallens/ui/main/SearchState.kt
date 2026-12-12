package com.example.locallens.ui.main

import com.example.locallens.data.PhotoRecord

internal data class SearchRequest(val text: String = "", val revision: Long = 0)

data class SearchState(
  val query: String = "",
  val searching: Boolean = false,
  val results: List<PhotoRecord> = emptyList(),
  val error: String? = null,
  private val revision: Long = 0,
) {
  internal val request get() = SearchRequest(query, revision)

  internal fun edit(query: String): SearchState =
    if (query == this.query) this
    else SearchState(query = query, searching = query.isNotBlank(), revision = revision + 1)

  internal fun complete(
    request: SearchRequest,
    results: List<PhotoRecord> = emptyList(),
    error: String? = null,
  ): SearchState =
    if (request != this.request) this
    else copy(searching = false, results = results, error = error)
}
