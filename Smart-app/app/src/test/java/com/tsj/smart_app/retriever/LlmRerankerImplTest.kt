package com.tsj.smart_app.retriever

import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.retriever.fts5.Fts5Hit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class LlmRerankerImplTest {

    private fun hit(i: Int) = Fts5Hit("wiki/p$i.md", "summary $i", -1.0 - i)

    @Test
    fun `rerank reorders candidates per model JSON array response`() = runTest {
        val candidates = (1..5).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("[3, 1, 5]")

        val r = LlmRerankerImpl(model)
        val out = r.rerank("the query", candidates, topK = 3)

        assertEquals(3, out.size)
        assertEquals(candidates[2].pagePath, out[0].pagePath)  // index 3 → candidates[2]
        assertEquals(candidates[0].pagePath, out[1].pagePath)  // index 1 → candidates[0]
        assertEquals(candidates[4].pagePath, out[2].pagePath)  // index 5 → candidates[4]
    }

    @Test
    fun `rerank tolerates prose around the JSON array`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("Sure! Here are the picks: [2, 3, 1] — happy to help.")

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 3)
        assertEquals(candidates[1].pagePath, out[0].pagePath)
    }

    @Test
    fun `rerank filters indices outside the 1-to-N range`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("[7, 2, 99, 1]")  // 7 and 99 invalid

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 3)

        // Valid picks first (2, 1), then pad from remaining BM25 order (candidate 3).
        assertEquals(3, out.size)
        assertEquals(candidates[1].pagePath, out[0].pagePath)
        assertEquals(candidates[0].pagePath, out[1].pagePath)
        assertEquals(candidates[2].pagePath, out[2].pagePath)
    }

    @Test
    fun `rerank dedupes repeated indices`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("[2, 2, 2]")

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 3)

        assertEquals(3, out.size)
        assertEquals(candidates[1].pagePath, out[0].pagePath)
        // Remaining padded from BM25 order: candidate 1, then 3 (excluding the already-picked 2).
        assertEquals(candidates[0].pagePath, out[1].pagePath)
        assertEquals(candidates[2].pagePath, out[2].pagePath)
    }

    @Test
    fun `rerank retries once on malformed response, succeeds on second try`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("totally not JSON")  // first call: unparseable
            .thenReturn("[3, 2, 1]")          // second call: ok

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 3)

        verify(model, org.mockito.kotlin.times(2))
            .complete(any(), any(), any(), any(), anyOrNull())
        assertEquals(candidates[2].pagePath, out[0].pagePath)
    }

    @Test
    fun `rerank falls back to BM25 order if both attempts fail`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("garbage")
            .thenReturn("still garbage")

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 3)

        // Both attempts unparseable → return candidates in their original BM25 order.
        assertEquals(candidates.map { it.pagePath }, out.map { it.pagePath })
    }

    @Test
    fun `rerank returns candidates unchanged when topK gte candidates size`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()

        val r = LlmRerankerImpl(model)
        val out = r.rerank("q", candidates, topK = 5)

        // No model call — short-circuit at the rerank entry.
        verify(model, org.mockito.kotlin.never())
            .complete(any(), any(), any(), any(), anyOrNull())
        assertEquals(candidates.map { it.pagePath }, out.map { it.pagePath })
    }

    @Test
    fun `prompt includes query, all candidate indices, and the JSON-array instruction`() = runTest {
        val candidates = (1..3).map(::hit)
        val model: ModelHandle = mock()
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("[1, 2, 3]")

        val r = LlmRerankerImpl(model)
        r.rerank("running pace tips", candidates, topK = 3)

        val captor = org.mockito.kotlin.argumentCaptor<String>()
        verify(model).complete(any(), captor.capture(), any(), any(), anyOrNull())
        val userPrompt = captor.firstValue
        assertTrue("query in prompt", userPrompt.contains("running pace tips"))
        assertTrue("candidate 1 in prompt", userPrompt.contains("1. wiki/p1.md"))
        assertTrue("candidate 3 in prompt", userPrompt.contains("3. wiki/p3.md"))
        assertTrue("JSON-array instruction in prompt", userPrompt.contains("JSON array"))
    }
}
