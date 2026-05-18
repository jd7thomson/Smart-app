package com.tsj.smart_app.retriever

import com.tsj.smart_app.ai.Gemma4Large
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.memory.ConversationMemory
import com.tsj.smart_app.retriever.fts5.Fts5PageStore
import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

/**
 * Slice-1 `Retriever` impl: BM25 pre-filter via [Fts5PageStore] → optional
 * [LlmReranker] picks top-K → load page bodies → synthesise an [Answer] with
 * Gemma 4 E4B (`@Gemma4Large`) → extract citations from the model output.
 *
 * Replaces [RetrieverImpl] (now dormant) as the bound `Retriever`. The
 * embedding-based path is deferred to a later slice once HF OAuth is wired
 * and EmbeddingGemma can be downloaded.
 *
 * Falls back to BM25-only ordering if the reranker throws — the user still
 * gets a non-empty answer.
 */
class Bm25RerankRetriever(
    private val store: Fts5PageStore,
    private val reranker: LlmReranker,
    @Gemma4Large private val largeModel: ModelHandle,
    private val wikiStore: WikiStore,
    private val memory: ConversationMemory,
    private val systemPrompt: String,
) : Retriever {

    override suspend fun answer(query: String): Answer = withContext(Dispatchers.IO) {
        store.ensureInitialized()
        val hits = store.searchBm25(query, topN = BM25_TOP_N)

        if (hits.isEmpty()) {
            return@withContext Answer(
                text = "I don't have anything captured yet that's relevant to that question.",
                citations = emptyList(),
            )
        }

        val picked = if (hits.size <= TOP_K) {
            hits
        } else {
            runCatching { reranker.rerank(query, hits, TOP_K) }
                .getOrElse {
                    log.warning("rerank failed; using BM25 order: ${it.message}")
                    hits.take(TOP_K)
                }
        }

        // Load page bodies. Stay under the existing per-page char budget so
        // synthesis prompts match the embedding-path code's behaviour.
        val loaded = picked.take(MAX_STUFFED).mapNotNull { hit ->
            val abs = Path.of(wikiStore.rootPath, hit.pagePath)
            if (!Files.exists(abs)) return@mapNotNull null
            val body = String(Files.readAllBytes(abs), Charsets.UTF_8).take(PAGE_CHAR_BUDGET)
            hit.pagePath to body
        }

        largeModel.ensureLoaded()
        val ctxBlock = buildString {
            for ((path, body) in loaded) {
                appendLine("# $path")
                appendLine(body)
                appendLine("---")
            }
        }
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

        val raw = largeModel.complete(systemPrompt, userPrompt, maxTokens = 512, temperature = 0.2f)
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
        private val log = Logger.getLogger("Bm25RerankRetriever")
        private const val BM25_TOP_N = 20
        private const val TOP_K = 5
        private const val MAX_STUFFED = 3
        private const val PAGE_CHAR_BUDGET = 1200
        private val CITATION_REGEX = Regex("""\[(wiki/[^\]\s]+)\]""")
    }
}
