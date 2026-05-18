package com.tsj.smart_app.compiler

import com.tsj.smart_app.ai.ModelHandle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class PageSummariserTest {

    @Test
    fun `summarise sends page body and returns the model's summary trimmed`() = runTest {
        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn("  Coach Marcus — running coach met 2026 \n")

        val summariser = PageSummariser(model)
        val out = summariser.summarise("wiki/entities/coach-marcus.md", "Coach Marcus runs ...")

        assertEquals("Coach Marcus — running coach met 2026", out)
    }
}
