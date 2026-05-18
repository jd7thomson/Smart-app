package com.tsj.smart_app.capture

import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant

class ShareCaptureTest {

    @Test
    fun `capture wraps shared text with source-app frontmatter`() = runTest {
        val store: WikiStore = mock()
        val expected = RawItem(Instant.now(), RawItem.Kind.SHARE, "/tmp/s.md", null)
        whenever(store.saveRaw(eq(RawItem.Kind.SHARE), any(), anyOrNull(), anyOrNull())).thenReturn(expected)

        val capture: ShareCapture = ShareCaptureImpl(store)
        val result = capture.capture("clipped text", sourceApp = "Chrome")

        assertEquals(expected, result)
        val bodyCaptor = argumentCaptor<String>()
        verify(store).saveRaw(eq(RawItem.Kind.SHARE), bodyCaptor.capture(), anyOrNull(), anyOrNull())
        assertTrue(bodyCaptor.firstValue.contains("source: Chrome"))
        assertTrue(bodyCaptor.firstValue.contains("clipped text"))
    }
}
