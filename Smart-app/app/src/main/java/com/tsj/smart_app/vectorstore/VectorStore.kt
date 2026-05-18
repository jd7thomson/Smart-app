package com.tsj.smart_app.vectorstore

/**
 * On-device dense-vector store for wiki page embeddings. The Retriever (Plan
 * 1C) uses this to find pages relevant to a chat query via cosine similarity.
 *
 * The default implementation backs onto sqlite-vec's `vec0` virtual table.
 */
interface VectorStore {
    /** Idempotent. Creates the underlying sqlite file and the vec0 virtual table. */
    suspend fun ensureInitialized()

    /** Upsert (insert or replace by [PageEmbedding.pagePath]). */
    suspend fun upsert(embedding: PageEmbedding)

    /** Remove a page entry — used when a wiki page is deleted. */
    suspend fun delete(pagePath: String)

    /** Top-K page paths by cosine similarity, sorted ascending by distance. */
    suspend fun search(queryVector: FloatArray, topK: Int = 5): List<SearchHit>

    /** Total number of embeddings stored. */
    suspend fun count(): Int

    /** One hit from [search]. `distance` is lower-is-closer (sqlite-vec convention). */
    data class SearchHit(
        val pagePath: String,
        val summary: String,
        val distance: Float,
    )
}
