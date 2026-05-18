package com.tsj.smart_app.compiler

import com.tsj.smart_app.ai.Gemma4Large
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.retriever.fts5.Fts5PageStore
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import javax.inject.Inject

@Serializable
private data class CompilerPlan(val touched_pages: List<TouchedPage>) {
    @Serializable
    data class TouchedPage(val path: String, val is_new: Boolean, val reason: String? = null)
}

/**
 * Incremental wiki-edit compiler. For each NOTE/FACT TriageResult:
 *   1. Plan — ask Gemma 4 (E4B) which 1-3 wiki pages this note touches.
 *   2. Edit — for each touched page, ask the model for the new full body,
 *      then write via `.tmp` + atomic rename so a crash mid-edit cannot
 *      leave a half-written page.
 *   3. Re-summarise + re-index each touched page in the FTS5 store so future BM25 retrieval reflects
 *      the new content.
 *   4. Append one summary line to log.md (audit trail); append created
 *      pages to index.md.
 *
 * E4B is used for the planning + edit round-trips (heavier reasoning); the
 * page summariser uses the smaller E2B variant directly.
 */
class CompilerImpl @Inject constructor(
    @Gemma4Large private val model: ModelHandle,
    private val prompts: CompilerPrompts,
    private val summariser: PageSummariser,
    private val pageStore: Fts5PageStore,
    private val wikiStore: WikiStore,
) : Compiler {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fileNote(result: TriageResult): Compiler.CompilerReceipt = withContext(Dispatchers.IO) {
        model.ensureLoaded()
        val noteBody = result.slots.body ?: throw CompilerException("NOTE/FACT has no body")

        // 1. Plan
        val planJson = model.complete(
            systemPrompt = prompts.system(),
            userPrompt = prompts.userForPlanning(noteBody, result.rawPath),
            maxTokens = 256,
            temperature = 0.0f,
            schema = PLAN_SCHEMA,
        )
        val plan = json.decodeFromString<CompilerPlan>(extractJsonObject(planJson))

        val touched = mutableListOf<String>()
        val created = mutableListOf<String>()

        // 2. Edit each touched page incrementally
        for (page in plan.touched_pages.take(3)) {
            val absPath = Path.of(wikiStore.rootPath, page.path)
            val currentBody = if (Files.exists(absPath)) {
                String(Files.readAllBytes(absPath), Charsets.UTF_8)
            } else {
                ""
            }

            val newBody = model.complete(
                systemPrompt = "You are editing a wiki page. Output the FULL new markdown body, nothing else.",
                userPrompt = prompts.userForPageEdit(page.path, currentBody, noteBody, page.is_new),
                maxTokens = 1024,
            )

            // 3. Atomic write
            Files.createDirectories(absPath.parent)
            val tmp = absPath.resolveSibling(absPath.fileName.toString() + ".tmp")
            Files.write(tmp, newBody.toByteArray(Charsets.UTF_8))
            Files.move(tmp, absPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)

            // 4. Re-summarise + re-index for BM25 retrieval.
            val summary = summariser.summarise(page.path, newBody)
            pageStore.upsert(pagePath = page.path, summary = summary, body = newBody)

            touched += page.path
            if (page.is_new) created += page.path
        }

        // 5. Append log line + index update if new pages were created
        wikiStore.appendLog("compiled note ${result.rawPath} → ${touched.joinToString(", ")}")
        if (created.isNotEmpty()) appendToIndex(created)

        Compiler.CompilerReceipt(rawPath = result.rawPath, pagesTouched = touched, pagesCreated = created)
    }

    private fun extractJsonObject(s: String): String {
        val i = s.indexOf('{')
        if (i < 0) throw CompilerException("no JSON in plan: $s")
        return s.substring(i)
    }

    private fun appendToIndex(created: List<String>) {
        val indexPath = Path.of(wikiStore.rootPath, "index.md")
        val today = LocalDate.now().toString()
        val toAppend = created.joinToString("\n") { "- $today · $it" } + "\n"
        Files.write(indexPath, toAppend.toByteArray(Charsets.UTF_8), StandardOpenOption.APPEND)
    }

    companion object {
        private val PLAN_SCHEMA = """
            {"type":"object","required":["touched_pages"],"properties":{
              "touched_pages":{"type":"array","items":{"type":"object","required":["path","is_new"],
                "properties":{"path":{"type":"string"},"is_new":{"type":"boolean"},"reason":{"type":"string"}}}}
            }}
        """.trimIndent()
    }
}
