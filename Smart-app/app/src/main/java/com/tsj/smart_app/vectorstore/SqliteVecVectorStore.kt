package com.tsj.smart_app.vectorstore

// TODO(slice-2): dormant. Embedding-based retrieval path is unwired in Slice 1
// (EmbeddingGemma is gated, HF OAuth not yet implemented). Revived alongside
// the OAuth integration. Spec: docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Brute-force cosine-similarity vector store backed by a single SQLite table.
 *
 * At Smart-app's scale (hundreds → low thousands of wiki pages), an ANN index
 * (HNSW / IVF) would solve the wrong problem — a full scan of N=1K, D=256 is
 * single-digit milliseconds on-device. The retrieval latency budget is
 * dominated by the EmbeddingGemma query embedding, not by k-NN. Zero new deps,
 * fully testable on the host JVM via Robolectric (SDK 34), and the
 * [VectorStore] interface stays stable so a future migration to a real
 * sqlite-vec (or ObjectBox HNSW) is one file.
 *
 * Migration trigger: when the vault exceeds ~10K pages, revisit and back this
 * with sqlite-vec (now feasible via androidx.sqlite 2.6+ BundledSQLiteDriver.addExtension)
 * or ObjectBox 4.x HNSW. The class name is historical — the contract is what matters.
 *
 * ## Cross-platform note
 * Pure Kotlin + Android stdlib SQLite means a near-1:1 Swift port for the iOS
 * slice (Slice 6) using NSFileManager + sqlite3.
 */
class SqliteVecVectorStore(
    private val dbPath: String,
    private val dimensions: Int = 256,
) : VectorStore {

    private val mutex = Mutex()
    @Volatile private var db: SQLiteDatabase? = null

    override suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (db != null) return@withLock
            File(dbPath).parentFile?.mkdirs()
            val opened = SQLiteDatabase.openOrCreateDatabase(File(dbPath), null)
            opened.execSQL(
                """
                CREATE TABLE IF NOT EXISTS pages_vec (
                    page_path TEXT PRIMARY KEY,
                    summary   TEXT NOT NULL,
                    dim       INTEGER NOT NULL,
                    embedding BLOB NOT NULL
                )
                """.trimIndent(),
            )
            db = opened
        }
    }

    override suspend fun upsert(embedding: PageEmbedding) = withContext(Dispatchers.IO) {
        require(embedding.vector.size == dimensions) {
            "expected $dimensions-dim vector, got ${embedding.vector.size}"
        }
        val d = requireDb()
        val cv = android.content.ContentValues().apply {
            put("page_path", embedding.pagePath)
            put("summary", embedding.summary)
            put("dim", dimensions)
            put("embedding", floatsToBlob(embedding.vector))
        }
        mutex.withLock {
            d.insertWithOnConflict("pages_vec", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
        Unit
    }

    override suspend fun delete(pagePath: String) = withContext(Dispatchers.IO) {
        val d = requireDb()
        mutex.withLock { d.delete("pages_vec", "page_path = ?", arrayOf(pagePath)) }
        Unit
    }

    override suspend fun search(
        queryVector: FloatArray,
        topK: Int,
    ): List<VectorStore.SearchHit> = withContext(Dispatchers.IO) {
        require(queryVector.size == dimensions) {
            "expected $dimensions-dim query, got ${queryVector.size}"
        }
        val d = requireDb()
        val qNorm = l2norm(queryVector).coerceAtLeast(EPS)
        // Max-heap on distance: largest at head so we can evict.
        val heap = java.util.PriorityQueue<VectorStore.SearchHit>(topK + 1) { a, b ->
            b.distance.compareTo(a.distance)
        }
        d.rawQuery("SELECT page_path, summary, embedding FROM pages_vec", null).use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0)
                val summary = c.getString(1)
                val vec = blobToFloats(c.getBlob(2))
                val dot = dot(queryVector, vec)
                val vNorm = l2norm(vec).coerceAtLeast(EPS)
                val cosine = dot / (qNorm * vNorm)
                val distance = 1f - cosine
                if (heap.size < topK) {
                    heap.add(VectorStore.SearchHit(path, summary, distance))
                } else if (distance < heap.peek().distance) {
                    heap.poll()
                    heap.add(VectorStore.SearchHit(path, summary, distance))
                }
            }
        }
        heap.toList().sortedBy { it.distance }
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) {
        val d = requireDb()
        d.rawQuery("SELECT COUNT(*) FROM pages_vec", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    private fun requireDb(): SQLiteDatabase =
        db ?: error("call ensureInitialized() before using the store")

    private fun floatsToBlob(v: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        v.forEach(buf::putFloat)
        return buf.array()
    }

    private fun blobToFloats(b: ByteArray): FloatArray {
        val buf = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(b.size / 4)
        for (i in out.indices) out[i] = buf.float
        return out
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    private fun l2norm(a: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * a[i]
        return sqrt(s)
    }

    companion object {
        private const val EPS = 1e-12f
    }
}
