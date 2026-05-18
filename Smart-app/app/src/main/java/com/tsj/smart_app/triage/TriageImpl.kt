package com.tsj.smart_app.triage

import com.tsj.smart_app.ai.Gemma4Small
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.storage.RawItem
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import javax.inject.Inject

/** Raised when triage classification fails after the single allowed retry. */
class TriageException(msg: String, cause: Throwable? = null) : RuntimeException(msg, cause)

/**
 * Calls Gemma 4 E2B in JSON-schema-constrained mode to classify a [RawItem]
 * into a [TriageResult]. Tolerates a single malformed LLM response by retrying
 * once; throws [TriageException] if the second attempt also fails to parse.
 *
 * Why a single retry: structured-output constrains the grammar, but at low
 * temperatures Gemma occasionally emits a prose preamble before the JSON
 * object. We strip everything before the first `{`; if that still doesn't
 * parse, one retry typically succeeds. Anything more is a real problem and
 * should surface as a [TriageException].
 */
class TriageImpl @Inject constructor(
    @Gemma4Small private val model: ModelHandle,
    private val prompts: TriagePrompts,
) : Triage {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun classify(item: RawItem): TriageResult {
        model.ensureLoaded()
        val body = readRawBody(item.mdPath)
        val sys = prompts.system()
        val usr = prompts.user(body, Instant.now(), item.mdPath)

        return try {
            parseAndAttachRaw(model.complete(sys, usr, schema = TRIAGE_JSON_SCHEMA), item)
        } catch (e: Exception) {
            // single retry — LLMs occasionally emit prose before JSON
            try {
                parseAndAttachRaw(model.complete(sys, usr, schema = TRIAGE_JSON_SCHEMA), item)
            } catch (e2: Exception) {
                throw TriageException("Triage classification failed twice", e2)
            }
        }
    }

    private fun parseAndAttachRaw(raw: String, item: RawItem): TriageResult {
        // Tolerate prose preamble by extracting from the first '{'.
        val firstBrace = raw.indexOf('{')
        if (firstBrace < 0) throw TriageException("no JSON in model output: $raw")
        val candidate = raw.substring(firstBrace)
        val parsed = json.decodeFromString<TriageResult>(candidate)
        return parsed.copy(rawPath = item.mdPath)
    }

    private fun readRawBody(path: String): String {
        // Files.readString requires API 26; minSdk is 31 but Plan 1A convention uses
        // readAllBytes to match the rest of the codebase's I/O style.
        val full = String(Files.readAllBytes(Path.of(path)), Charsets.UTF_8)
        // Strip YAML frontmatter (between two --- lines) if present.
        val lines = full.lines()
        if (lines.firstOrNull() != "---") return full
        val closingIdx = lines.drop(1).indexOf("---")
        return if (closingIdx < 0) full else lines.drop(closingIdx + 2).joinToString("\n")
    }
}
