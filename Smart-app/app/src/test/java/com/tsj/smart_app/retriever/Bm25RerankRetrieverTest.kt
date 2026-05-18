package com.tsj.smart_app.retriever

import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.memory.ConversationMemory
import com.tsj.smart_app.retriever.fts5.Fts5Hit
import com.tsj.smart_app.retriever.fts5.Fts5PageStore
import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import java.nio.file.Files
import java.nio.file.Path

class Bm25RerankRetrieverTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun mockWikiStore(root: Path): WikiStore = mock { on { rootPath } doReturn root.toString() }

    private fun mockMemory(): ConversationMemory = mock { onBlocking { tail(any()) } doReturn "" }

    @Test
    fun `empty FTS5 result returns the canned no-matches Answer without calling model`() = runTest {
        val root = tmpFolder.newFolder("wiki-root").toPath()
        val store: Fts5PageStore = mock {
            onBlocking { searchBm25(any(), any()) } doReturn emptyList()
        }
        val model: ModelHandle = mock()
        val reranker: LlmReranker = mock()
        val retriever = Bm25RerankRetriever(
            store = store,
            reranker = reranker,
            largeModel = model,
            wikiStore = mockWikiStore(root),
            memory = mockMemory(),
            systemPrompt = "SYS",
        )

        val answer = retriever.answer("anything")
        assertTrue(answer.text.contains("don't have anything captured"))
        assertEquals(0, answer.citations.size)
        verify(model, never()).complete(any(), any(), any(), any(), anyOrNull())
        verifyBlocking(reranker, never()) { rerank(any(), any(), any()) }
    }

    @Test
    fun `single hit skips the reranker and goes straight to synthesis`() = runTest {
        val root = tmpFolder.newFolder("wiki-root").toPath()
        Files.createDirectories(root.resolve("wiki/concepts"))
        Files.write(
            root.resolve("wiki/concepts/vo2.md"),
            "# VO2 max\nDeclines ~1% per year after 30.".toByteArray(Charsets.UTF_8),
        )

        val store: Fts5PageStore = mock {
            onBlocking { searchBm25(any(), any()) } doReturn listOf(
                Fts5Hit("wiki/concepts/vo2.md", "VO2 max", -1.0),
            )
        }
        val reranker: LlmReranker = mock()
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("VO₂ max declines about 1% per year after age 30 [wiki/concepts/vo2.md].")

        val retriever = Bm25RerankRetriever(
            store = store,
            reranker = reranker,
            largeModel = model,
            wikiStore = mockWikiStore(root),
            memory = mockMemory(),
            systemPrompt = "SYS",
        )

        val answer = retriever.answer("vo2 max")
        assertTrue(answer.text.contains("1%"))
        assertEquals(1, answer.citations.size)
        assertEquals("wiki/concepts/vo2.md", answer.citations[0].pagePath)
        verifyBlocking(reranker, never()) { rerank(any(), any(), any()) }
    }

    @Test
    fun `multi-hit calls reranker then synthesises using reranker's top-K`() = runTest {
        val root = tmpFolder.newFolder("wiki-root").toPath()
        Files.createDirectories(root.resolve("wiki/concepts"))
        for (l in listOf("a", "b", "c", "d", "e", "f")) {
            Files.write(root.resolve("wiki/concepts/$l.md"), "page $l body".toByteArray(Charsets.UTF_8))
        }

        val sixHits = listOf("a", "b", "c", "d", "e", "f").mapIndexed { i, l ->
            Fts5Hit("wiki/concepts/$l.md", l.uppercase(), -1.0 - i)
        }
        val store: Fts5PageStore = mock {
            onBlocking { searchBm25(any(), any()) } doReturn sixHits
        }
        val reranker: LlmReranker = mock {
            onBlocking { rerank(any(), any(), any()) } doReturn listOf(
                Fts5Hit("wiki/concepts/c.md", "C", -1.0),
                Fts5Hit("wiki/concepts/a.md", "A", -1.0),
                Fts5Hit("wiki/concepts/e.md", "E", -1.0),
            )
        }
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("Answer text with [wiki/concepts/c.md] citation.")

        val retriever = Bm25RerankRetriever(
            store = store,
            reranker = reranker,
            largeModel = model,
            wikiStore = mockWikiStore(root),
            memory = mockMemory(),
            systemPrompt = "SYS",
        )

        val answer = retriever.answer("training")
        verifyBlocking(reranker) { rerank(eq("training"), any(), eq(5)) }
        assertTrue(answer.citations.any { it.pagePath == "wiki/concepts/c.md" })
    }

    @Test
    fun `reranker exception causes graceful fallback to BM25 ordering`() = runTest {
        val root = tmpFolder.newFolder("wiki-root").toPath()
        Files.createDirectories(root.resolve("wiki/concepts"))
        for (l in listOf("a", "b", "c", "d", "e", "f")) {
            Files.write(root.resolve("wiki/concepts/$l.md"), "page $l body".toByteArray(Charsets.UTF_8))
        }

        val sixHits = listOf("a", "b", "c", "d", "e", "f").mapIndexed { i, l ->
            Fts5Hit("wiki/concepts/$l.md", l.uppercase(), -1.0 - i)
        }
        val store: Fts5PageStore = mock {
            onBlocking { searchBm25(any(), any()) } doReturn sixHits
        }
        val reranker: LlmReranker = mock {
            onBlocking { rerank(any(), any(), any()) } doAnswer { throw RuntimeException("boom") }
        }
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("Synthesised answer with no citations.")

        val retriever = Bm25RerankRetriever(
            store = store,
            reranker = reranker,
            largeModel = model,
            wikiStore = mockWikiStore(root),
            memory = mockMemory(),
            systemPrompt = "SYS",
        )

        val answer = retriever.answer("training")
        // The model still gets called for synthesis; the answer is non-empty.
        assertTrue(answer.text.isNotBlank())
    }
}
