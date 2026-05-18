package com.tsj.smart_app.executor

import android.content.ContentResolver
import android.content.ContentValues
import android.provider.CalendarContract
import com.tsj.smart_app.triage.TriageResult
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject

class CalendarExecutor @Inject constructor(
    private val resolver: ContentResolver,
    private val defaultCalendarId: Long,
) {

    suspend fun execute(result: TriageResult): ExecutorReceipt.EventCreated {
        require(result.kind == TriageResult.Kind.EVENT) { "CalendarExecutor only handles EVENT" }
        val slots = result.slots
        val title = slots.title ?: throw ExecutorException("EVENT missing title")
        val start = slots.start ?: throw ExecutorException("EVENT missing start")
        val end = slots.end ?: throw ExecutorException("EVENT missing end")

        val dtStart = parseIso(start)
        val dtEnd = parseIso(end)

        val cv = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, defaultCalendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, dtStart)
            put(CalendarContract.Events.DTEND, dtEnd)
            slots.location?.let { put(CalendarContract.Events.EVENT_LOCATION, it) }
            put(CalendarContract.Events.EVENT_TIMEZONE, OffsetDateTime.parse(start).offset.id)
        }
        val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, cv)
            ?: throw ExecutorException("ContentResolver.insert returned null")
        val id = uri.lastPathSegment?.toLongOrNull()
            ?: throw ExecutorException("could not parse event id from $uri")

        return ExecutorReceipt.EventCreated(
            rawPath = result.rawPath,
            calendarEventId = id,
            title = title,
            startIso = start,
        )
    }

    private fun parseIso(iso: String): Long = try {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    } catch (e: DateTimeParseException) {
        throw ExecutorException("invalid ISO date '$iso'", e)
    }
}
