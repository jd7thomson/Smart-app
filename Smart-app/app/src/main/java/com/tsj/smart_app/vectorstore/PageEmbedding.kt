package com.tsj.smart_app.vectorstore

/**
 * One row in the on-device page-embedding index: a wiki page identified by its
 * relative path, a short LLM-written summary, and the dense vector used for
 * cosine-similarity retrieval.
 *
 * `equals`/`hashCode` are explicit because [FloatArray] uses identity equality
 * by default — without overriding, two PageEmbeddings with the same content
 * would compare unequal.
 */
data class PageEmbedding(
    /** Path relative to the wiki root, e.g. `wiki/entities/coach-marcus.md`. */
    val pagePath: String,
    /** Short LLM-written summary of the page content (shown in chat citations). */
    val summary: String,
    /** Dense embedding (typically 256-dim Matryoshka slice from EmbeddingGemma). */
    val vector: FloatArray,
) {
    override fun equals(other: Any?): Boolean =
        other is PageEmbedding &&
            pagePath == other.pagePath &&
            summary == other.summary &&
            vector.contentEquals(other.vector)

    override fun hashCode(): Int = pagePath.hashCode() * 31 + summary.hashCode()
}
