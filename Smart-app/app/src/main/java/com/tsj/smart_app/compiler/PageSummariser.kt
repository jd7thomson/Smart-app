package com.tsj.smart_app.compiler

import com.tsj.smart_app.ai.Gemma4Small
import com.tsj.smart_app.ai.ModelHandle
import javax.inject.Inject

/**
 * Produces a short, single-sentence summary of a wiki page, used by the
 * Compiler after each edit to refresh the page's vector-store row. Summary
 * generation is a fast path — uses the smaller Gemma 4 E2B variant
 * ([Gemma4Small]) rather than the heavier E4B reserved for Compiler planning
 * and Retriever synthesis.
 */
class PageSummariser @Inject constructor(
    @Gemma4Small private val model: ModelHandle,
) {
    suspend fun summarise(pagePath: String, body: String): String {
        model.ensureLoaded()
        val sys = "Produce a single-sentence summary (<= 25 words) of the page below. Output only the summary."
        val usr = "Path: $pagePath\n---\n$body"
        return model.complete(sys, usr, maxTokens = 64).trim()
    }
}
