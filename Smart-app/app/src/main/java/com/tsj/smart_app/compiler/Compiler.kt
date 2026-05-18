package com.tsj.smart_app.compiler

import com.tsj.smart_app.triage.TriageResult

interface Compiler {
    /**
     * Incrementally edits the wiki to integrate this note/fact.
     * Returns a list of touched page paths (relative to wiki root).
     *
     * Discipline (per spec §4.5):
     *  1. Reads schema.md + index.md (each length-capped).
     *  2. Decides 1-3 pages this note touches; for each, performs one LLM round-trip
     *     to produce edited content; writes via .tmp + atomic rename.
     *  3. Appends one summary line to log.md.
     *  4. Updates index.md if a new page was created.
     */
    suspend fun fileNote(result: TriageResult): CompilerReceipt

    data class CompilerReceipt(
        val rawPath: String,
        val pagesTouched: List<String>,
        val pagesCreated: List<String>,
    )
}

class CompilerException(msg: String, cause: Throwable? = null) : RuntimeException(msg, cause)
