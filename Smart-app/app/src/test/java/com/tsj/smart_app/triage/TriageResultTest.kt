package com.tsj.smart_app.triage

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TriageResultTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `deserializes an EVENT TriageResult from LLM JSON`() {
        val src = """
            {
              "kind": "EVENT",
              "confidence": 0.91,
              "slots": {
                "title": "Lab review",
                "start": "2026-05-14T15:00:00+01:00",
                "end":   "2026-05-14T16:00:00+01:00",
                "attendees": ["coach-marcus"]
              },
              "rawPath": "/x/raw/y.md"
            }
        """.trimIndent()
        val result = json.decodeFromString<TriageResult>(src)

        assertEquals(TriageResult.Kind.EVENT, result.kind)
        assertEquals("Lab review", result.slots.title)
        assertEquals(listOf("coach-marcus"), result.slots.attendees)
        assertEquals(0.91f, result.confidence)
    }

    @Test
    fun `roundtrips a TASK TriageResult`() {
        val original = TriageResult(
            kind = TriageResult.Kind.TASK,
            confidence = 0.8f,
            slots = TriageResult.Slots(
                title = "Buy resistance bands",
                due = "2026-05-20T09:00:00+01:00",
                priority = TriageResult.Priority.MEDIUM,
            ),
            rawPath = "/x/raw/y.md",
        )
        val out = json.decodeFromString<TriageResult>(
            json.encodeToString(TriageResult.serializer(), original),
        )
        assertEquals(original, out)
    }
}
