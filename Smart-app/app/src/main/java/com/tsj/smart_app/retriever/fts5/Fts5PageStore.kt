package com.tsj.smart_app.retriever.fts5

/**
 * BM25-ranked lexical store over wiki pages. The default implementation
 * ([Fts5PageStoreImpl]) is backed by a SQLite FTS5 virtual table living in
 * app-private storage. Replaces the dormant [com.tsj.smart_app.vectorstore.VectorStore]
 * as the active indexing surface for Slice 1.
 *
 * Cross-platform note: FTS5 is part of the bundled SQLite on both Android
 * and iOS, so the contract carries to the Slice 6 Swift port with no API
 * change — the impl class is the only platform-specific code.
 */
interface Fts5PageStore {
    /** Idempotent. Creates the underlying SQLite file and the FTS5 virtual table. */
    suspend fun ensureInitialized()

    /** Upsert (insert or replace by [pagePath]). Indexes [summary] and [body]. */
    suspend fun upsert(pagePath: String, summary: String, body: String)

    /** Remove a page entry — used when a wiki page is deleted. */
    suspend fun delete(pagePath: String)

    /**
     * Top-N pages ranked by FTS5 BM25 against [query]. Returns at most [topN]
     * hits; an empty list signals no lexical match. [query] is passed to FTS5
     * MATCH so callers must NOT include user-controlled FTS5 operators
     * (the impl sanitises double-quotes and column filters).
     */
    suspend fun searchBm25(query: String, topN: Int = 20): List<Fts5Hit>

    /** Total number of pages indexed. Used by tests + diagnostics. */
    suspend fun count(): Int
}
