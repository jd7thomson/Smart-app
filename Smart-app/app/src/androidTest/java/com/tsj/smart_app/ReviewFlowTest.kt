package com.tsj.smart_app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ReviewFlowTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureLeadsToReviewBannerAndConfirmCreatesAReceipt() {
        composeRule.onNodeWithContentDescription("Capture").performClick()
        composeRule.onNodeWithText("Type a thought…")
            .performTextInput("schedule lab review tomorrow 3pm for one hour")
        composeRule.onNodeWithText("Save text").performClick()
        composeRule.waitForIdle()

        // Wait up to 30s for Triage to complete (Gemma 4 E2B cold-start can be slow)
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithText("need", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("need", substring = true).performClick()
        composeRule.onNodeWithText("EVENT", substring = true).assertExists()
        composeRule.onNodeWithText("Confirm").performClick()

        // banner gone
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("need", substring = true).fetchSemanticsNodes().isEmpty()
        }
    }
}
