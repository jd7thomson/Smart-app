package com.tsj.smart_app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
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
class CaptureFlowTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun userCanCaptureTextAndSeeItInTheList() {
        composeRule.onNodeWithContentDescription("Capture").performClick()
        composeRule.onNodeWithText("Type a thought…").performTextInput("integration test note")
        composeRule.onNodeWithText("Save text").performClick()
        composeRule.waitForIdle()
        // The bottom-sheet closes; the new file should appear in the list
        // with a name ending in -text.md
        composeRule.onAllNodes(hasText("-text.md", substring = true)).onFirst().assertExists()
    }
}
