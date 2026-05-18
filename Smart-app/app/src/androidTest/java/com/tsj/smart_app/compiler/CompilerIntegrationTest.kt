package com.tsj.smart_app.compiler

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.TriageResult
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import javax.inject.Inject

/**
 * Plan 1C Task 9 — golden-notes integration test.
 *
 * Runs the real Compiler (Gemma 4 E4B) over five fixture notes and asserts
 * ≥80% page-coverage against the expected wiki page paths.
 *
 * STATUS (Plan 1C): compile-verified only. On-emulator execution is deferred
 * to Plan 1C dogfood, contingent on the GalleryModelHandle/E4B wiring being
 * complete. Running before then fails with the `notWired` error from
 * GalleryModelHandle.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class CompilerIntegrationTest {

    @get:Rule val hiltRule = HiltAndroidRule(this)
    @Inject lateinit var compiler: Compiler
    @Inject lateinit var wikiStore: WikiStore

    @Before
    fun setup() {
        hiltRule.inject()
        runBlocking { wikiStore.ensureInitialized() }
    }

    @Test
    fun goldenNotesProduceExpectedPagesAtLeast80Percent() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val fixtures = ctx.assets.open("compiler-prompts/golden-notes.jsonl")
            .bufferedReader().useLines { it.toList() }
            .filter { it.isNotBlank() }
            .map { Json.parseToJsonElement(it).jsonObject }

        val today = LocalDate.now().toString()
        var totalExpected = 0
        var totalMatched = 0

        for (fx in fixtures) {
            val note = fx["note"]!!.jsonPrimitive.content
            val expectedRaw = fx["expected_pages"]!!.jsonArray.map {
                it.jsonPrimitive.content.replace("<today>", today)
            }

            val result = TriageResult(
                kind = TriageResult.Kind.NOTE,
                confidence = 0.9f,
                slots = TriageResult.Slots(body = note),
                rawPath = "fixture://${note.take(20)}",
            )
            val receipt = compiler.fileNote(result)

            for (page in expectedRaw) {
                totalExpected++
                if (receipt.pagesTouched.contains(page) ||
                    Files.exists(Path.of(wikiStore.rootPath, page))
                ) {
                    totalMatched++
                }
            }
        }
        val rate = totalMatched.toDouble() / totalExpected
        assertTrue("compiler page-coverage $rate below 80% threshold", rate >= 0.80)
    }
}
