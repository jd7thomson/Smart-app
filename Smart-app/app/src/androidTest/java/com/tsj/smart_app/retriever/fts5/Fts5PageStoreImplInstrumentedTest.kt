package com.tsj.smart_app.retriever.fts5

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumentation tests for [Fts5PageStoreImpl]. Runs on an Android device or
 * emulator. Uses the bundled SQLite driver (`androidx.sqlite:sqlite-bundled`)
 * so that FTS5 is always present, independent of the device's platform
 * SQLite. Invoke with:
 *
 *   ./gradlew :app:connectedDebugAndroidTest \
 *       -Pandroid.testInstrumentationRunnerArguments.class=com.tsj.smart_app.retriever.fts5.Fts5PageStoreImplInstrumentedTest
 */
@RunWith(AndroidJUnit4::class)
class Fts5PageStoreImplInstrumentedTest {

    private lateinit var tmpRoot: File

    @Before
    fun setUp() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        tmpRoot = File(ctx.cacheDir, "fts5-test-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        tmpRoot.deleteRecursively()
    }

    private fun dbPath(name: String): String = File(tmpRoot, name).absolutePath

    private fun newStore(name: String) = Fts5PageStoreImpl(BundledSQLiteDriver(), dbPath(name))

    @Test
    fun upsert_plus_searchBm25_returns_the_page_with_the_most_keyword_overlap_first() = runTest {
        val store = newStore("pages.sqlite")
        store.ensureInitialized()

        // Query "marcus zone base": coach.md is the only doc with "marcus" — high IDF
        // means it dominates BM25. The other two docs share at most 2 of the 3 terms,
        // so the ranking is unambiguous regardless of length-normalisation tuning.
        store.upsert("wiki/concepts/vo2.md", "VO2 max", "VO2 max declines after age 30.")
        store.upsert("wiki/concepts/zone2.md", "Zone 2", "Zone 2 cardio builds aerobic base.")
        store.upsert("wiki/entities/coach.md", "Coach Marcus", "Coach Marcus recommended zone 2 base building.")

        val hits = store.searchBm25("marcus zone base", topN = 3)
        assertTrue(hits.isNotEmpty())
        assertEquals("wiki/entities/coach.md", hits[0].pagePath)
    }

    @Test
    fun upsert_is_idempotent_second_insert_with_same_path_replaces() = runTest {
        val store = newStore("pages.sqlite")
        store.ensureInitialized()
        store.upsert("p.md", "first", "first body keyword alpha")
        store.upsert("p.md", "second", "second body keyword beta")
        assertEquals(1, store.count())
        val hits = store.searchBm25("beta", topN = 5)
        assertEquals(1, hits.size)
        assertEquals("second", hits[0].summary)
    }

    @Test
    fun delete_removes_the_page() = runTest {
        val store = newStore("pages.sqlite")
        store.ensureInitialized()
        store.upsert("p.md", "x", "the rain in spain")
        store.delete("p.md")
        assertEquals(0, store.count())
        assertEquals(0, store.searchBm25("rain", topN = 5).size)
    }

    @Test
    fun searchBm25_with_no_matches_returns_empty_list() = runTest {
        val store = newStore("pages.sqlite")
        store.ensureInitialized()
        store.upsert("p.md", "x", "the rain in spain")
        val hits = store.searchBm25("electricity", topN = 5)
        assertEquals(0, hits.size)
    }

    @Test
    fun searchBm25_ignores_FTS5_syntax_injected_in_query() = runTest {
        val store = newStore("pages.sqlite")
        store.ensureInitialized()
        store.upsert("p.md", "x", "hello world")
        val hits = store.searchBm25("body:\"hello\"", topN = 5)
        assertTrue(hits.size in 0..1)
    }
}
