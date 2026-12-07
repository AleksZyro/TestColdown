package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolEventDurationCalendarTest {
    private val zone = ZoneId.of("Europe/Zurich")

    @Test
    fun allDayWeekSpansSevenZurichCalendarDaysAcrossSpringClockChange() = runBlocking {
        val importer = SchoolEventIcalImporter { midnight("2026-03-27") }
        val event = importer.importFromRaw(calendar(allDay("spring-fixture", "20260328", "P1W"))).events.single()
        assertTrue(event.isAllDay)
        assertEquals(midnight("2026-03-28"), event.startsAtEpochMillis)
        assertEquals(midnight("2026-04-04"), event.endsAtEpochMillis)
        assertEquals(167L, (event.endsAtEpochMillis - event.startsAtEpochMillis) / 3_600_000)
    }

    @Test
    fun allDayTwoDaysDoNotEndAnHourEarlyAcrossAutumnClockChange() = runBlocking {
        val importer = SchoolEventIcalImporter { midnight("2026-10-23") }
        val event = importer.importFromRaw(calendar(allDay("autumn-fixture", "20261024", "P2D"))).events.single()
        assertTrue(event.isAllDay)
        assertEquals(midnight("2026-10-26"), event.endsAtEpochMillis)
        assertEquals(49L, (event.endsAtEpochMillis - event.startsAtEpochMillis) / 3_600_000)
    }

    @Test
    fun brokenExplicitDurationDoesNotSupersedeAnOlderUsableAllDayEvent() = runBlocking {
        val importer = SchoolEventIcalImporter { midnight("2026-10-23") }
        val event = importer.importFromRaw(calendar(
            allDay("revision-fixture", "20261024", "P3D", sequence = 0),
            allDay("revision-fixture", "20261027", "P0W", sequence = 1)
        )).events.single()
        assertEquals(midnight("2026-10-24"), event.startsAtEpochMillis)
        assertEquals(midnight("2026-10-27"), event.endsAtEpochMillis)
    }

    @Test
    fun absentDurationStillUsesNextLocalMidnightAndTimedEventsKeepPreciseMinutes() = runBlocking {
        val importer = SchoolEventIcalImporter { midnight("2026-10-23") }
        val events = importer.importFromRaw(calendar(
            allDay("implicit-fixture", "20261025", null),
            event("timed-fixture", "Fiktiver Schulanlass", "DTSTART;TZID=Europe/Zurich:20261025T100000", "DURATION:PT45M")
        )).events
        assertEquals(midnight("2026-10-26"), events.first { it.isAllDay }.endsAtEpochMillis)
        val timed = events.single { !it.isAllDay }
        assertEquals(45 * 60_000L, timed.endsAtEpochMillis - timed.startsAtEpochMillis)
    }

    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun calendar(vararg events: String) = listOf("BEGIN:VCALENDAR", "VERSION:2.0", *events, "END:VCALENDAR")
        .joinToString("\r\n")

    private fun allDay(uid: String, day: String, duration: String?, sequence: Int = 0) =
        event(uid, "Fiktive Schulferien", "DTSTART;VALUE=DATE:$day", duration?.let { "DURATION:$it" }, "SEQUENCE:$sequence")

    private fun event(uid: String, title: String, vararg properties: String?) =
        listOf("BEGIN:VEVENT", "UID:$uid@fixture.invalid", "SUMMARY:$title", *properties.filterNotNull().toTypedArray(), "END:VEVENT")
            .joinToString("\r\n")
}
