package com.tsj.smart_app.pipeline

import com.tsj.smart_app.executor.ExecutorImpl
import com.tsj.smart_app.settings.SettingsRepository
import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.Triage
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.time.Instant

class CapturePipelineTest {

    private fun eventResult() = TriageResult(
        kind = TriageResult.Kind.EVENT,
        confidence = 0.9f,
        slots = TriageResult.Slots(
            title = "x",
            start = "2026-05-14T15:00+01:00",
            end = "2026-05-14T16:00+01:00",
        ),
        rawPath = "/r.md",
    )

    private fun queryResult() = TriageResult(
        kind = TriageResult.Kind.QUERY,
        confidence = 0.95f,
        slots = TriageResult.Slots(queryText = "what did the coach say"),
        rawPath = "/q.md",
    )

    @Test
    fun `onRawCaptured triages and enqueues non-QUERY results for review`() = runTest {
        val triage: Triage = mock()
        val expected = eventResult()
        whenever(triage.classify(any())).thenReturn(expected)
        val settings: SettingsRepository = mock { on { isPaused() } doReturn flowOf(false) }
        val wikiStore: WikiStore = mock()
        val executor: ExecutorImpl = mock()

        val queue = ReviewQueue()
        val pipeline = CapturePipeline(triage, queue, executor, settings, wikiStore)
        val item = RawItem(Instant.now(), RawItem.Kind.TEXT, "/r.md", null)

        pipeline.onRawCaptured(item)

        assertEquals(listOf(expected), queue.snapshot())
        verifyBlocking(executor, org.mockito.kotlin.never()) { execute(any()) }
    }

    @Test
    fun `onRawCaptured bypasses the review queue and executes QUERY immediately`() = runTest {
        val triage: Triage = mock()
        val query = queryResult()
        whenever(triage.classify(any())).thenReturn(query)
        val settings: SettingsRepository = mock { on { isPaused() } doReturn flowOf(false) }
        val wikiStore: WikiStore = mock()
        val executor: ExecutorImpl = mock()

        val queue = ReviewQueue()
        val pipeline = CapturePipeline(triage, queue, executor, settings, wikiStore)
        val item = RawItem(Instant.now(), RawItem.Kind.TEXT, "/q.md", null)

        pipeline.onRawCaptured(item)

        assertTrue("QUERY must not land in the review queue", queue.snapshot().isEmpty())
        verifyBlocking(executor) { execute(eq(query)) }
    }

    @Test
    fun `onRawCaptured short-circuits and appends log when paused`() = runTest {
        val triage: Triage = mock()
        val settings: SettingsRepository = mock { on { isPaused() } doReturn flowOf(true) }
        val wikiStore: WikiStore = mock()
        val executor: ExecutorImpl = mock()

        val queue = ReviewQueue()
        val pipeline = CapturePipeline(triage, queue, executor, settings, wikiStore)
        val item = RawItem(Instant.now(), RawItem.Kind.TEXT, "/r.md", null)

        pipeline.onRawCaptured(item)

        verifyNoInteractions(triage)
        verifyNoInteractions(executor)
        verify(wikiStore).appendLog("paused — skipped triage for /r.md")
        assertTrue(queue.snapshot().isEmpty())
    }
}
