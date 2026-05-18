package com.tsj.smart_app.compiler

import android.content.Context
import com.tsj.smart_app.storage.WikiStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.file.Files
import java.nio.file.Path
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Assembles the Compiler's prompt pair. The system prompt is shipped as an
 * asset (`assets/compiler-prompts/system-prompt.txt`) and loaded lazily. The
 * user prompt embeds length-capped excerpts of schema.md and index.md so the
 * heavier Gemma 4 E4B context window stays usable on edge devices.
 */
@Singleton
class CompilerPrompts @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val wikiStore: WikiStore,
) {
    private val systemPrompt by lazy {
        ctx.assets.open("compiler-prompts/system-prompt.txt").bufferedReader().use { it.readText() }
    }

    fun system(): String = systemPrompt

    /**
     * Length-caps schema (~300 tokens) and index (~400 tokens) to fit Gemma-4 edge context.
     * Token-counting is approximate (4 chars/token heuristic).
     */
    fun userForPlanning(noteBody: String, rawPath: String): String {
        val schema = readCapped(Path.of(wikiStore.rootPath, "schema.md"), maxTokens = 300)
        val index = readCapped(Path.of(wikiStore.rootPath, "index.md"), maxTokens = 400)
        return buildString {
            appendLine("# schema")
            appendLine(schema)
            appendLine("# index_excerpt")
            appendLine(index)
            appendLine("# note")
            appendLine("raw_path: $rawPath")
            appendLine(noteBody)
        }
    }

    fun userForPageEdit(pagePath: String, currentBody: String, noteBody: String, isNew: Boolean): String =
        buildString {
            appendLine("# task")
            appendLine(if (isNew) "Create the new page at $pagePath." else "Update the existing page at $pagePath.")
            appendLine("Apply the note below to it. Preserve unrelated content; add or amend only what the note motivates.")
            appendLine("Output: the full new page body (markdown), nothing else.")
            appendLine()
            appendLine("# current_body")
            appendLine(currentBody.ifEmpty { "(empty — page is new)" })
            appendLine()
            appendLine("# note")
            appendLine(noteBody)
        }

    private fun readCapped(path: Path, maxTokens: Int): String {
        if (!Files.exists(path)) return ""
        // Plan 1A convention: prefer readAllBytes over Files.readString for I/O consistency.
        val full = String(Files.readAllBytes(path), Charsets.UTF_8)
        val maxChars = maxTokens * 4
        return if (full.length <= maxChars) full else full.substring(0, maxChars) + "\n…[truncated]"
    }
}
