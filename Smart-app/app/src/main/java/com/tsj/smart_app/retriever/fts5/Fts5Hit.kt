package com.tsj.smart_app.retriever.fts5

/**
 * One hit returned by [Fts5PageStore.searchBm25]. `score` is BM25 score —
 * lower magnitude means more relevant (FTS5 returns negative scores by
 * convention; SQLite docs call this "relevance" with smaller = better).
 *
 * Cross-platform note: pure Kotlin data class with no Android types, so a
 * future Swift port for Slice 6 iOS is a one-to-one transliteration.
 */
data class Fts5Hit(
    val pagePath: String,
    val summary: String,
    val score: Double,
)
