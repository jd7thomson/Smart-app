package com.tsj.smart_app.capture

import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant

class TextCaptureTest {

    @Test
    fun `capture writes via WikiStore as TEXT kind and appends a log line`() = runTest {
        val store: WikiStore = mock()
        val expected = RawItem(Instant.now(), RawItem.Kind.TEXT, "/tmp/x.md", null)
        whenever(store.saveRaw(eq(RawItem.Kind.TEXT), eq("hello"), anyOrNull(), anyOrNull())).thenReturn(expected)

        val capture: TextCapture = TextCaptureImpl(store)
        val result = capture.capture("hello")

        assertEquals(expected, result)
        verify(store).saveRaw(RawItem.Kind.TEXT, "hello", null, null)
        verify(store).appendLog("text capture: /tmp/x.md")
    }
}
