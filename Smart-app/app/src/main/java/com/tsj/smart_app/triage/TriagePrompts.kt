package com.tsj.smart_app.triage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads and assembles the Triage prompt pair (system + user).
 *
 * The system prompt is shipped as an asset
 * (`assets/triage-prompts/system-prompt.txt`) and loaded lazily on first
 * access; the user prompt is built per call from the supplied raw body,
 * the current timestamp (so the LLM can resolve relative times like
 * "tomorrow"), and the raw item's on-disk path.
 */
@Singleton
class TriagePrompts @Inject constructor(
    @ApplicationContext private val ctx: Context,
) {
    private val systemPrompt: String by lazy {
        ctx.assets.open("triage-prompts/system-prompt.txt")
            .bufferedReader()
            .use { it.readText() }
    }

    fun system(): String = systemPrompt

    fun user(rawBody: String, now: Instant, rawPath: String): String = buildString {
        appendLine("now: $now")
        appendLine("rawPath: $rawPath")
        appendLine("---")
        appendLine(rawBody)
    }
}
