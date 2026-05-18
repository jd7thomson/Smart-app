package com.tsj.smart_app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plan 1C Task 17 — Slice 1 end-to-end acceptance gate.
 *
 * Exercises the full Slice 1 round-trip on a live emulator:
 *   capture NOTE → Triage → Confirm → Compiler writes wiki page →
 *   capture QUERY → Confirm → AssistantAnswer surfaces the fact.
 *
 * STATUS (Plan 1C): compile-verified only. To actually run, the following
 * must be in place:
 *   1. A HiltTestModule that bypasses onboarding (sets `hasOnboarded()` = true)
 *      and pre-loads the Gemma 4 E2B/E4B + EmbeddingGemma bundles to a
 *      fixture path on the emulator.
 *   2. `GalleryModelHandle` wired to the gallery runtime (currently a stub
 *      that throws — see Plan 1B Tasks 1-3 + Plan 1C Task 1 handoff).
 *   3. sqlite-vec vendored/available so the Retriever can perform similarity
 *      search (currently skeleton; tests gated on it are `@Ignore`d).
 *   4. EmbeddingGemma download URL + sha256 confirmed valid.
 *
 * Running this before the above is complete will fail with the `notWired`
 * error from GalleryModelHandle on the first `.complete()` call. Slice 1
 * dogfood completes all four prerequisites — see
 * `docs/superpowers/specs/2026-05-13-slice-1-acceptance.md`.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class Slice1EndToEndTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    /**
     * Slice 1 acceptance: speak/type → AI files correctly → ask it back.
     *
     * Assumes onboarding is bypassed for tests (a HiltTestModule sets `hasOnboarded()` to true
     * and pre-loads the model bundles to a fixture path).
     */
    @Test
    fun fullCaptureCompileQueryRoundTrip() {
        // 1. Capture a note
        composeRule.onNodeWithText("Speak or type…").performTextInput(
            "I learned that VO2 max declines about 1 percent per year after age 30"
        )
        composeRule.onNodeWithContentDescription("Send").performClick()
        composeRule.waitForIdle()

        // 2. Wait for triage → review → confirm
        composeRule.onNodeWithText("Review classification").performClick()
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithText("NOTE", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Confirm").performClick()

        // 3. Wait for the Compiler to produce wiki/concepts/vo2-max.md
        composeRule.waitUntil(timeoutMillis = 90_000) {
            java.nio.file.Files.exists(
                java.nio.file.Path.of(
                    android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOCUMENTS
                    ).absolutePath,
                    "Smart-app", "wiki", "concepts", "vo2-max.md",
                )
            )
        }

        // 4. Ask a query
        composeRule.onNodeWithText("Speak or type…").performTextInput("what did I learn about VO2 max?")
        composeRule.onNodeWithContentDescription("Send").performClick()
        composeRule.onNodeWithText("Review classification").performClick()
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithText("QUERY", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Confirm").performClick()

        // 5. Assistant produces an answer mentioning the captured fact
        composeRule.waitUntil(timeoutMillis = 120_000) {
            composeRule.onAllNodesWithText("1%", substring = true).fetchSemanticsNodes().isNotEmpty()
                || composeRule.onAllNodesWithText("1 percent", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
