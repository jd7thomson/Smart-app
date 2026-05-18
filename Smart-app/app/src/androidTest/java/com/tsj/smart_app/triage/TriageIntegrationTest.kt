package com.tsj.smart_app.triage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tsj.smart_app.storage.RawItem
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.file.Files
import java.time.Instant
import javax.inject.Inject

/**
 * Plan 1B Task 5 — golden-fixture integration test.
 *
 * Runs the real Triage pipeline (Gemma 4 E2B in JSON-schema-constrained mode)
 * over a 20-prompt fixture set covering all five kinds and asserts ≥85%
 * classification accuracy.
 *
 * STATUS (Plan 1B): compile-verified only. On-emulator execution is deferred
 * to Plan 1C dogfood, contingent on `GalleryModelHandle` being fully wired
 * (its four methods currently `error()` per Plan 1B Tasks 1-3). Running this
 * test before then will fail with the `notWired` error from GalleryModelHandle.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class TriageIntegrationTest {

    @get:Rule val hiltRule = HiltAndroidRule(this)
    @Inject lateinit var triage: Triage

    @Test
    fun golden_classification_accuracy_at_least_85_percent() = runBlocking {
        hiltRule.inject()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val fixtures = ctx.assets.open("triage-prompts/golden-fixtures.jsonl")
            .bufferedReader().useLines { it.toList() }
            .filter { it.isNotBlank() }
            .map { Json.parseToJsonElement(it).jsonObject }

        var correct = 0
        for (fx in fixtures) {
            val input = fx["input"]!!.jsonPrimitive.content
            val expectedKind = fx["expected_kind"]!!.jsonPrimitive.content

            val rawFile = Files.createTempFile("raw", ".md")
            Files.write(rawFile, input.toByteArray(Charsets.UTF_8))
            val item = RawItem(Instant.now(), RawItem.Kind.TEXT, rawFile.toString(), null)

            val result = triage.classify(item)
            if (result.kind.name == expectedKind) correct++
        }

        val accuracy = correct.toDouble() / fixtures.size
        assertTrue(
            "triage accuracy ${"%.2f".format(accuracy)} below 0.85 threshold ($correct/${fixtures.size})",
            accuracy >= 0.85,
        )
    }
}
