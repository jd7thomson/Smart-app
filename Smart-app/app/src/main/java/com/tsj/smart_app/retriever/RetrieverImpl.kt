package com.tsj.smart_app.retriever

// TODO(slice-2): dormant. Embedding-based retrieval path is unwired in Slice 1
// (EmbeddingGemma is gated, HF OAuth not yet implemented). Revived alongside
// the OAuth integration. Spec: docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md

import com.tsj.smart_app.ai.Gemma4Large
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.embed.Embedder
import com.tsj.smart_app.memory.ConversationMemory
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.vectorstore.VectorStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path

class RetrieverImpl(
    @Gemma4Large private val model: ModelHandle,
    private val embedder: Embedder,
    private val vectorStore: VectorStore,
    private val wikiStore: WikiStore,
    private val memory: ConversationMemory,
    private val systemPrompt: String,    // injected from asset by Hilt
) : Retriever {

    override suspend fun answer(query: String): Answer = withContext(Dispatchers.IO) {
        model.ensureLoaded()
        val qVec = embedder.embed(query)
        val hits = vectorStore.search(qVec, topK = 5)

        if (hits.isEmpty()) {
            return@withContext Answer(
                text = "I don't have anything captured yet that's relevant to that question.",
                citations = emptyList(),
            )
        }

        // Token budget: ~1200 chars per page, max 3 pages stuffed (heuristic for Gemma-4 edge).
        val loaded = hits.take(3).map { hit ->
            val body = String(
                Files.readAllBytes(Path.of(wikiStore.rootPath, hit.pagePath)),
                Charsets.UTF_8,
            ).take(1200)
            hit.pagePath to body
        }

        val ctxBlock = buildString {
            for ((path, body) in loaded) {
                appendLine("# $path")
                appendLine(body)
                appendLine("---")
            }
        }

        // Plan 1C Task 16: prepend recent log.md tail as ephemeral conversational
        // memory ("what did you say a moment ago"). Kept under a separate
        // `# recent_log` header so the model doesn't conflate it with the wiki
        // pages it should cite from.
        val recent = memory.tail(maxTokens = 200)
        val userPrompt = buildString {
            appendLine("# recent_log")
            appendLine(recent)
            appendLine()
            appendLine("# question")
            appendLine(query)
            appendLine()
            appendLine("# pages")
            appendLine(ctxBlock)
        }

        val raw = model.complete(systemPrompt, userPrompt, maxTokens = 512, temperature = 0.2f)
        val citations = CITATION_REGEX.findAll(raw)
            .map { it.groupValues[1] }
            .toSet()
            .map { pagePath ->
                val excerpt = loaded.firstOrNull { it.first == pagePath }?.second?.take(200) ?: ""
                Citation(pagePath, excerpt)
            }

        Answer(text = raw.trim(), citations = citations)
    }

    companion object {
        private val CITATION_REGEX = Regex("""\[(wiki/[^\]\s]+)\]""")
    }
}
