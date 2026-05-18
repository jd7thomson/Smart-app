package com.tsj.smart_app.vectorstore

import org.junit.Ignore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Contract tests for [SqliteVecVectorStore]. The store is now backed by a
 * brute-force cosine-similarity scan over a single SQLite table (see the class
 * KDoc for the rationale and the migration trigger to sqlite-vec / HNSW).
 * These run on the host JVM via Robolectric (auto-detects from compileSdk).
 */
@RunWith(RobolectricTestRunner::class)
@Ignore("Slice 2 — embedding path revives when HF OAuth + EmbeddingGemma land. See docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md")
class SqliteVecVectorStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun dbPath(name: String): String = File(tmp.root, name).absolutePath

    @Test
    fun `upsert + search returns the closest page first`() = runTest {
        val store = SqliteVecVectorStore(dbPath("pages.sqlite"), dimensions = 4)
        store.ensureInitialized()

        store.upsert(PageEmbedding("wiki/entities/coach.md", "Coach Marcus", floatArrayOf(1f, 0f, 0f, 0f)))
        store.upsert(PageEmbedding("wiki/concepts/vo2.md", "VO2 max", floatArrayOf(0f, 1f, 0f, 0f)))
        store.upsert(PageEmbedding("wiki/concepts/zone2.md", "Zone 2", floatArrayOf(0f, 0.9f, 0.1f, 0f)))

        val hits = store.search(floatArrayOf(0f, 1f, 0f, 0f), topK = 2)

        assertEquals(2, hits.size)
        assertEquals("wiki/concepts/vo2.md", hits[0].pagePath)
        assertTrue(hits[1].pagePath == "wiki/concepts/zone2.md")
    }

    @Test
    fun `upsert is idempotent — second insert with same path replaces`() = runTest {
        val store = SqliteVecVectorStore(dbPath("pages.sqlite"), dimensions = 4)
        store.ensureInitialized()

        store.upsert(PageEmbedding("p.md", "first", floatArrayOf(1f, 0f, 0f, 0f)))
        store.upsert(PageEmbedding("p.md", "second", floatArrayOf(0f, 1f, 0f, 0f)))

        assertEquals(1, store.count())
        val hits = store.search(floatArrayOf(0f, 1f, 0f, 0f), topK = 1)
        assertEquals("second", hits[0].summary)
    }

    @Test
    fun `delete removes the page`() = runTest {
        val store = SqliteVecVectorStore(dbPath("pages.sqlite"), dimensions = 4)
        store.ensureInitialized()
        store.upsert(PageEmbedding("p.md", "x", floatArrayOf(1f, 0f, 0f, 0f)))
        store.delete("p.md")
        assertEquals(0, store.count())
    }
}
