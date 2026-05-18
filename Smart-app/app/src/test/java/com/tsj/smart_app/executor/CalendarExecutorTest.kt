package com.tsj.smart_app.executor

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.CalendarContract
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CalendarExecutorTest {

    @Test
    fun `creates calendar event using parsed slots`() = runTest {
        val resolver: ContentResolver = mock()
        whenever(resolver.insert(eq(CalendarContract.Events.CONTENT_URI), any()))
            .thenReturn(Uri.parse("content://com.android.calendar/events/4242"))

        val exec = CalendarExecutor(resolver = resolver, defaultCalendarId = 1L)
        val result = TriageResult(
            kind = TriageResult.Kind.EVENT,
            confidence = 0.9f,
            slots = TriageResult.Slots(
                title = "Lab review",
                start = "2026-05-14T15:00:00+01:00",
                end = "2026-05-14T16:00:00+01:00",
            ),
            rawPath = "/x.md",
        )

        val receipt = exec.execute(result) as ExecutorReceipt.EventCreated

        assertEquals(4242L, receipt.calendarEventId)
        assertEquals("Lab review", receipt.title)

        val captor = argumentCaptor<ContentValues>()
        verify(resolver).insert(eq(CalendarContract.Events.CONTENT_URI), captor.capture())
        val cv = captor.firstValue
        assertEquals("Lab review", cv.getAsString(CalendarContract.Events.TITLE))
        assertEquals(1L, cv.getAsLong(CalendarContract.Events.CALENDAR_ID))
        assertTrue(cv.getAsLong(CalendarContract.Events.DTSTART) > 0)
        assertTrue(cv.getAsLong(CalendarContract.Events.DTEND) > 0)
    }

    @Test
    fun `throws ExecutorException when start slot is missing`() = runTest {
        val resolver: ContentResolver = mock()
        val exec = CalendarExecutor(resolver = resolver, defaultCalendarId = 1L)
        val result = TriageResult(
            kind = TriageResult.Kind.EVENT,
            confidence = 0.9f,
            slots = TriageResult.Slots(title = "no time event"),
            rawPath = "/x.md",
        )
        assertThrows(ExecutorException::class.java) {
            kotlinx.coroutines.runBlocking { exec.execute(result) }
        }
    }
}
