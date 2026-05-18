package com.tsj.smart_app.retriever

import com.tsj.smart_app.ai.Gemma4Small
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.retriever.fts5.Fts5Hit
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * Picks the [topK] most relevant items from [candidates] for a free-text
 * [query]. The default impl drives Gemma 4 E2B with a fixed prompt that
 * returns a JSON array of 1-based candidate indices.
 */
interface LlmReranker {
    suspend fun rerank(query: String, candidates: List<Fts5Hit>, topK: Int): List<Fts5Hit>
}

/**
 * Drives [Gemma4Small] (E2B) for the re-rank. Mirrors [com.tsj.smart_app.triage.TriageImpl]'s
 * retry-once-on-malformed-JSON pattern; if both attempts fail, falls back to
 * the candidates' original BM25 order so the caller still gets useful results.
 *
 * Short-circuits: if `topK >= candidates.size`, returns candidates unchanged
 * without an LLM call.
 */
class LlmRerankerImpl @Inject constructor(
    @Gemma4Small private val model: ModelHandle,
) : LlmReranker {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun rerank(
        query: String,
        candidates: List<Fts5Hit>,
        topK: Int,
    ): List<Fts5Hit> {
        if (candidates.size < topK) return candidates

        model.ensureLoaded()
        val sys = SYSTEM_PROMPT
        val usr = buildUserPrompt(query, candidates)

        val picks: List<Int> = try {
            parseIndices(model.complete(sys, usr, maxTokens = 64, temperature = 0.0f))
        } catch (e: Exception) {
            try {
                parseIndices(model.complete(sys, usr, maxTokens = 64, temperature = 0.0f))
            } catch (_: Exception) {
                return candidates.take(topK)  // fallback: BM25 order
            }
        }

        val out = mutableListOf<Fts5Hit>()
        val seen = mutableSetOf<Int>()
        for (oneBased in picks) {
            val idx = oneBased - 1
            if (idx in candidates.indices && seen.add(idx)) {
                out += candidates[idx]
                if (out.size >= topK) break
            }
        }
        // Pad with remaining candidates in BM25 order until we hit topK.
        if (out.size < topK) {
            for ((idx, hit) in candidates.withIndex()) {
                if (idx !in seen) {
                    out += hit
                    seen += idx
                    if (out.size >= topK) break
                }
            }
        }
        return out
    }

    private fun parseIndices(raw: String): List<Int> {
        val start = raw.indexOf('[')
        val end = raw.indexOf(']', start)
        if (start < 0 || end <= start) throw IllegalArgumentException("no JSON array in: $raw")
        val arrText = raw.substring(start, end + 1)
        return json.decodeFromString<List<Int>>(arrText)
    }

    private fun buildUserPrompt(query: String, candidates: List<Fts5Hit>): String = buildString {
        append("Query: \"").append(query).append("\"\n\n")
        append("Candidates:\n")
        for ((i, hit) in candidates.withIndex()) {
            append(i + 1).append(". ").append(hit.pagePath)
            if (hit.summary.isNotBlank()) append(" — ").append(hit.summary)
            append('\n')
        }
        append("\nReturn the page numbers of the most relevant candidates, in order of relevance, ")
        append("as a JSON array. Example: [3, 1, 7, 2, 14]. Return only the array, no commentary.")
    }

    companion object {
        private const val SYSTEM_PROMPT =
            "You are ranking knowledge-base pages by relevance to a user query. " +
                "Reply with a JSON array of 1-based candidate indices, in order of relevance. " +
                "Reply with the array only — no prose, no explanation."
    }
}
