package com.tsj.smart_app.storage

/**
 * Manages the user's Smart-app wiki directory on disk.
 *
 * Responsibilities (Plan 1A scope):
 *   - Resolve and create the wiki root at <Documents>/Smart-app/ on first run.
 *   - Seed schema.md, index.md, log.md if absent.
 *   - Persist RawItem instances under raw/.
 *   - List recently captured items for the home screen.
 *
 * Out of scope (later plans): wiki/ page edits, .index/ vector store.
 */
interface WikiStore {

    /** Absolute path to the wiki root, e.g. /storage/emulated/0/Documents/Smart-app. */
    val rootPath: String

    /** Ensures wiki root exists with schema.md, index.md, log.md seeded. Idempotent. */
    suspend fun ensureInitialized()

    /** Writes a RawItem to disk (markdown body + optional media). Returns the same item with absolute paths populated. */
    suspend fun saveRaw(
        kind: RawItem.Kind,
        body: String,
        mediaBytes: ByteArray? = null,
        mediaExtension: String? = null,
    ): RawItem

    /** Returns the N most recent RawItems, newest first. */
    suspend fun listRecent(limit: Int = 20): List<RawItem>

    /** Appends a single line to log.md. Used by all capture flows for audit. */
    suspend fun appendLog(line: String)
}
