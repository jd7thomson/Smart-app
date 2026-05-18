package com.tsj.smart_app.retriever

import org.junit.Ignore
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.embed.Embedder
import com.tsj.smart_app.memory.ConversationMemory
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.vectorstore.VectorStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.nio.file.Files
import java.nio.file.Path

@Ignore("Slice 2 — embedding path revives when HF OAuth + EmbeddingGemma land. See docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md")
class RetrieverImplTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    @Test
    fun `answer embeds query, retrieves top-K, loads pages, calls Gemma, parses citations`() = runTest {
        val root: Path = tmpFolder.newFolder("Smart-app").toPath()
        Files.createDirectories(root.resolve("wiki/concepts"))
        Files.write(
            root.resolve("wiki/concepts/vo2-max.md"),
            "# VO2 max\nDeclines ~1% per year after 30.".toByteArray(Charsets.UTF_8),
        )

        val wikiStore: WikiStore = mock { on { rootPath } doReturn root.toString() }

        val embedder: Embedder = mock {
            on { dimensions } doReturn 4
            onBlocking { embed("what did I learn about vo2 max?") } doReturn floatArrayOf(0f, 1f, 0f, 0f)
        }
        val vectors: VectorStore = mock {
            onBlocking { search(any(), any()) } doReturn listOf(
                VectorStore.SearchHit("wiki/concepts/vo2-max.md", "VO2 max", 0.1f),
            )
        }
        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("VO₂ max declines about 1% per year after age 30 [wiki/concepts/vo2-max.md].")

        val memory: ConversationMemory = mock { onBlocking { tail(any()) } doReturn "" }
        val retriever = RetrieverImpl(model, embedder, vectors, wikiStore, memory, systemPrompt = "SYS")
        val answer = retriever.answer("what did I learn about vo2 max?")

        assertTrue(answer.text.contains("1%"))
        assertEquals(1, answer.citations.size)
        assertEquals("wiki/concepts/vo2-max.md", answer.citations[0].pagePath)
    }
}
