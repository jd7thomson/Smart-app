package com.tsj.smart_app.embed

/**
 * Dense-vector text embedder. The default implementation wraps EmbeddingGemma
 * and exposes a Matryoshka 256-dim slice — EmbeddingGemma's MRL training makes
 * the leading 256 floats a valid embedding by themselves (see model card).
 *
 * Used by the Retriever (Plan 1C) to encode wiki pages and chat queries for
 * cosine-similarity search via [com.tsj.smart_app.vectorstore.VectorStore].
 */
interface Embedder {
    /** Returns a 256-dim float vector. EmbeddingGemma's Matryoshka structure makes
     *  the 256-dim slice a valid embedding by itself — see EmbeddingGemma model card. */
    suspend fun embed(text: String): FloatArray

    /** Number of dimensions returned by [embed]. */
    val dimensions: Int
}
