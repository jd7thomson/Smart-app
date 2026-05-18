package com.tsj.smart_app.triage

import kotlinx.serialization.Serializable

@Serializable
data class TriageResult(
    val kind: Kind,
    val confidence: Float,            // 0.0 .. 1.0
    val slots: Slots,
    val rawPath: String = "",         // path to the source raw item; overwritten by TriageImpl post-decode
) {
    @Serializable
    enum class Kind { EVENT, TASK, NOTE, FACT, QUERY }

    /**
     * All possible slots. Null where not applicable to the kind, or not extracted.
     * Times are ISO-8601 strings with offset; the device's local TZ at capture time is used.
     */
    @Serializable
    data class Slots(
        val title: String? = null,
        val start: String? = null,
        val end: String? = null,
        val location: String? = null,
        val attendees: List<String> = emptyList(),
        val due: String? = null,
        val priority: Priority? = null,
        val body: String? = null,           // for NOTE / FACT — the cleaned text content
        val queryText: String? = null,      // for QUERY — the user's question
    )

    @Serializable
    enum class Priority { LOW, MEDIUM, HIGH }
}

/** JSON Schema fed to Gemma 4 E2B's structured-output mode. */
const val TRIAGE_JSON_SCHEMA = """
{
  "type": "object",
  "required": ["kind", "confidence", "slots"],
  "properties": {
    "kind":       { "type": "string", "enum": ["EVENT", "TASK", "NOTE", "FACT", "QUERY"] },
    "confidence": { "type": "number", "minimum": 0, "maximum": 1 },
    "slots": {
      "type": "object",
      "properties": {
        "title":     { "type": ["string", "null"] },
        "start":     { "type": ["string", "null"] },
        "end":       { "type": ["string", "null"] },
        "location":  { "type": ["string", "null"] },
        "attendees": { "type": "array", "items": { "type": "string" } },
        "due":       { "type": ["string", "null"] },
        "priority":  { "type": ["string", "null"], "enum": ["LOW", "MEDIUM", "HIGH", null] },
        "body":      { "type": ["string", "null"] },
        "queryText": { "type": ["string", "null"] }
      }
    }
  }
}
"""
