package com.andrin.examcountdown.data

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class InvalidSchoolEventRevisionTest {
    @Test
    fun unusableOverrideDoesNotDisplaceTheUsableOccurrence() = runBlocking {
        val importer = SchoolEventIcalImporter { Instant.parse("2026-12-07T07:00:00Z").toEpochMilli() }
        fun revision(sequence: Int, start: String? = null, end: String? = null, cancelled: Boolean = false) =
            buildList {
                add("BEGIN:VEVENT")
                add("UID:series-fixture")
                add("RECURRENCE-ID:20261208T120000Z")
                add("SEQUENCE:$sequence")
                add("SUMMARY:Projektwoche")
                if (cancelled) add("STATUS:CANCELLED")
                if (start != null) add("DTSTART:20261208T${start}00Z")
                if (end != null) add("DTEND:20261208T${end}00Z")
                add("END:VEVENT")
            }.joinToString("\n")

        val master = """
            BEGIN:VEVENT
            UID:series-fixture
            SUMMARY:Projektwoche
            DTSTART:20261208T120000Z
            DTEND:20261208T130000Z
            RRULE:FREQ=WEEKLY;COUNT=2
            END:VEVENT
        """.trimIndent()
        val second = """
            BEGIN:VEVENT
            UID:series-fixture
            RECURRENCE-ID:20261215T120000Z
            SUMMARY:Projektwoche
            DTSTART:20261215T120000Z
            DTEND:20261215T130000Z
            END:VEVENT
        """.trimIndent()

        suspend fun starts(vararg revisions: String): List<Long> {
            val raw = (listOf("BEGIN:VCALENDAR", master, second) + revisions + "END:VCALENDAR").joinToString("\n")
            return importer.importFromRaw(raw).events.map { it.startsAtEpochMillis }
        }
        fun time(day: String, hour: String) = Instant.parse("2026-12-${day}T${hour}:00Z").toEpochMilli()
        val secondStart = time("15", "12:00")
        val validOlder = revision(1, "1300", "1400")
        val reversed = revision(2, "1400", "1300")
        assertEquals("reversed override cannot erase master",
            listOf(time("08", "12:00"), secondStart), starts(reversed))
        assertEquals("reversed override cannot erase earlier override",
            listOf(time("08", "13:00"), secondStart), starts(validOlder, reversed))
        assertEquals("zero-length override cannot erase earlier override",
            listOf(time("08", "13:00"), secondStart), starts(validOlder, revision(2, "1400", "1400")))
        assertEquals("too-short timed override cannot erase earlier override",
            listOf(time("08", "13:00"), secondStart), starts(validOlder, revision(2, "1400", "1405")))
        assertEquals("valid newer move displaces earlier override",
            listOf(time("08", "14:00"), secondStart), starts(validOlder, revision(2, "1400", "1500")))
        assertEquals("genuine newer cancellation works without start/end",
            listOf(secondStart), starts(validOlder, revision(2, cancelled = true)))
    }
}
