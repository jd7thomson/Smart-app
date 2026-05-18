package com.tsj.smart_app.retriever.fts5

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * SQLite FTS5-backed implementation of [Fts5PageStore]. Single virtual table
 * `pages_fts(page_path UNINDEXED, summary, body)` with the unicode61
 * tokenizer (case- and diacritic-folded). BM25 ranking via the built-in
 * `bm25()` aggregate.
 *
 * Uses [androidx.sqlite.SQLiteDriver] (bundled SQLite — `androidx.sqlite:sqlite-bundled`)
 * rather than `android.database.sqlite.SQLiteDatabase` because the platform
 * SQLite shipped with Android does NOT reliably include the FTS5 module
 * (verified missing on Pixel 6 / Android 16). The bundled driver ships
 * SQLite ≥ 3.45 with every extension compiled in, independent of the device.
 *
 * Concurrency: serialised through a Mutex. A single SQLite connection;
 * androidx.sqlite's [SQLiteConnection] is not thread-safe, so all reads and
 * writes go through the mutex.
 *
 * Cross-platform note: the SQL is portable. The Slice 6 Swift port will
 * swap [SQLiteDriver] for the iOS SQLite3 C API.
 */
class Fts5PageStoreImpl(
    private val driver: SQLiteDriver,
    private val dbPath: String,
) : Fts5PageStore {

    private val mutex = Mutex()
    @Volatile private var conn: SQLiteConnection? = null

    override suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (conn != null) return@withLock
            File(dbPath).parentFile?.mkdirs()
            val opened = driver.open(dbPath)
            opened.execSQL(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS pages_fts USING fts5(
                    page_path UNINDEXED,
                    summary,
                    body,
                    tokenize = "unicode61 remove_diacritics 2"
                )
                """.trimIndent(),
            )
            conn = opened
        }
    }

    override suspend fun upsert(pagePath: String, summary: String, body: String) =
        withContext(Dispatchers.IO) {
            val c = requireConn()
            mutex.withLock {
                c.execSQL("BEGIN IMMEDIATE TRANSACTION")
                try {
                    c.prepare("DELETE FROM pages_fts WHERE page_path = ?").use { stmt ->
                        stmt.bindText(1, pagePath)
                        stmt.step()
                    }
                    c.prepare("INSERT INTO pages_fts(page_path, summary, body) VALUES (?, ?, ?)").use { stmt ->
                        stmt.bindText(1, pagePath)
                        stmt.bindText(2, summary)
                        stmt.bindText(3, body)
                        stmt.step()
                    }
                    c.execSQL("COMMIT")
                } catch (e: Throwable) {
                    runCatching { c.execSQL("ROLLBACK") }
                    throw e
                }
            }
            Unit
        }

    override suspend fun delete(pagePath: String) = withContext(Dispatchers.IO) {
        val c = requireConn()
        mutex.withLock {
            c.prepare("DELETE FROM pages_fts WHERE page_path = ?").use { stmt ->
                stmt.bindText(1, pagePath)
                stmt.step()
            }
        }
        Unit
    }

    override suspend fun searchBm25(query: String, topN: Int): List<Fts5Hit> =
        withContext(Dispatchers.IO) {
            val c = requireConn()
            val sanitised = sanitiseMatchQuery(query)
            if (sanitised.isBlank()) return@withContext emptyList()

            val out = mutableListOf<Fts5Hit>()
            mutex.withLock {
                c.prepare(
                    """
                    SELECT page_path, summary, bm25(pages_fts) AS score
                    FROM pages_fts
                    WHERE pages_fts MATCH ?
                    ORDER BY score
                    LIMIT ?
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.bindText(1, sanitised)
                    stmt.bindLong(2, topN.toLong())
                    while (stmt.step()) {
                        out += Fts5Hit(
                            pagePath = stmt.getText(0),
                            summary = stmt.getText(1),
                            score = stmt.getDouble(2),
                        )
                    }
                }
            }
            out
        }

    override suspend fun count(): Int = withContext(Dispatchers.IO) {
        val c = requireConn()
        mutex.withLock {
            c.prepare("SELECT COUNT(*) FROM pages_fts").use { stmt ->
                if (stmt.step()) stmt.getLong(0).toInt() else 0
            }
        }
    }

    private fun requireConn(): SQLiteConnection =
        conn ?: error("call ensureInitialized() before using the store")

    /**
     * Reduce a user-supplied query to a safe FTS5 MATCH string: strip
     * double-quotes, colons (which become column filters), and FTS5 operators,
     * then join the surviving tokens with OR so any one match still hits.
     */
    private fun sanitiseMatchQuery(raw: String): String {
        val tokens = raw
            .replace('"', ' ')
            .replace(':', ' ')
            .replace('*', ' ')
            .replace('(', ' ')
            .replace(')', ' ')
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.lowercase() !in FTS5_OPERATORS }
        if (tokens.isEmpty()) return ""
        // Wrap each token in double quotes so FTS5 treats it as a literal phrase
        // (one token per phrase). Join with OR so any single match hits — BM25
        // ranks documents with more matches higher anyway.
        return tokens.joinToString(" OR ") { "\"$it\"" }
    }

    companion object {
        private val FTS5_OPERATORS = setOf("and", "or", "not", "near")
    }
}
