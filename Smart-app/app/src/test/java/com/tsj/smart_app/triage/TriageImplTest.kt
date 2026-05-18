package com.tsj.smart_app.triage

import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.storage.RawItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.nio.file.Files
import java.time.Instant

/**
 * Unit tests for [TriageImpl] — exercises the JSON-parse + retry-once flow
 * against a mocked [ModelHandle]. The real Gemma 4 E2B integration is covered
 * by the (instrumented) golden-fixture test in androidTest.
 */
class TriageImplTest {

    @Test
    fun `classify parses LLM JSON into an EVENT TriageResult`() = runTest {
        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull())).thenReturn(
            """
            {
              "kind": "EVENT",
              "confidence": 0.92,
              "slots": {
                "title": "Lab review",
                "start": "2026-05-14T15:00:00+01:00",
                "end":   "2026-05-14T16:00:00+01:00"
              }
            }
            """.trimIndent(),
        )

        val rawFile = Files.createTempFile("raw", ".md")
        Files.write(rawFile, "schedule lab review tomorrow 3pm for one hour".toByteArray(Charsets.UTF_8))
        val item = RawItem(Instant.now(), RawItem.Kind.TEXT, rawFile.toString(), null)

        val triage = TriageImpl(model, stubPrompts())

        val result = triage.classify(item)

        assertEquals(TriageResult.Kind.EVENT, result.kind)
        assertEquals("Lab review", result.slots.title)
        assertEquals(rawFile.toString(), result.rawPath)
    }

    @Test
    fun `classify retries once when LLM returns malformed JSON`() = runTest {
        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("not json at all")
            .thenReturn("""{"kind":"NOTE","confidence":0.7,"slots":{"body":"x"}}""")

        val item = makeRawItem("anything")
        val triage = TriageImpl(model, stubPrompts())

        val result = triage.classify(item)
        assertEquals(TriageResult.Kind.NOTE, result.kind)
    }

    @Test
    fun `classify throws TriageException after two malformed responses`() = runTest {
        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull())).thenReturn("garbage")

        val item = makeRawItem("anything")
        val triage = TriageImpl(model, stubPrompts())

        assertThrows(TriageException::class.java) {
            kotlinx.coroutines.runBlocking { triage.classify(item) }
        }
    }

    private fun makeRawItem(body: String): RawItem {
        val p = Files.createTempFile("raw", ".md")
        Files.write(p, body.toByteArray(Charsets.UTF_8))
        return RawItem(Instant.now(), RawItem.Kind.TEXT, p.toString(), null)
    }

    private fun stubPrompts() = mock<TriagePrompts> {
        on { system() } doReturn "SYS"
        on { user(any(), any(), any()) } doReturn "USR"
    }
}
