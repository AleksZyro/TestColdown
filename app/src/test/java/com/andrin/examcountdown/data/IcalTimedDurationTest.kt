package com.andrin.examcountdown.data

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class IcalTimedDurationTest {
    private fun event(uid: String, start: String, duration: String, revision: Int = 0) =
        listOf("BEGIN:VEVENT", "UID:$uid@fixture.invalid", "SEQUENCE:$revision",
            "SUMMARY:Fiktiver Anlass $uid", start, "DURATION:$duration", "END:VEVENT").joinToString("\n")

    private suspend fun ends(now: String, vararg entries: String): Map<String, Instant> {
        val raw = (listOf("BEGIN:VCALENDAR", "VERSION:2.0") + entries + "END:VCALENDAR").joinToString("\n")
        val importer = SchoolEventIcalImporter { Instant.parse(now).toEpochMilli() }
        return importer.importFromRaw(raw).events.associate {
            it.title.substringAfterLast(" ") to Instant.ofEpochMilli(it.endsAtEpochMillis)
        }
    }

    @Test
    fun springDayAndWeekUseZurichCalendarBeforeAddingElapsedHours() = runBlocking {
        val start = "DTSTART;TZID=Europe/Zurich:20270327T090000"
        val end = ends("2027-03-20T00:00:00Z",
            event("Day", start, "P1D"), event("Elapsed", start, "PT24H"),
            event("Week", start, "P1W"), event("Mixed", start, "+P1DT2H"))
        assertEquals(mapOf(
            "Day" to Instant.parse("2027-03-28T07:00:00Z"),
            "Elapsed" to Instant.parse("2027-03-28T08:00:00Z"),
            "Week" to Instant.parse("2027-04-03T07:00:00Z"),
            "Mixed" to Instant.parse("2027-03-28T09:00:00Z")
        ), end)
    }

    @Test
    fun usesStartTimezoneRatherThanTheDisplayTimezone() = runBlocking {
        val start = "DTSTART;TZID=America/New_York:20271106T090000"
        val end = ends("2027-11-01T00:00:00Z",
            event("Local", start, "P1D"), event("Elapsed", start, "PT24H"),
            event("Utc", "DTSTART:20271106T130000Z", "P1D"))
        assertEquals(mapOf(
            "Local" to Instant.parse("2027-11-07T14:00:00Z"),
            "Elapsed" to Instant.parse("2027-11-07T13:00:00Z"),
            "Utc" to Instant.parse("2027-11-07T13:00:00Z")
        ), end)
    }

    @Test
    fun invalidOrZeroNominalDurationDoesNotReplaceAnEarlierTimedRevision() = runBlocking {
        val start = "DTSTART;TZID=Europe/Zurich:20271030T090000"
        val end = ends("2027-10-25T00:00:00Z",
            event("Original", start, "P1D"), event("Original", start, "P1W2D", revision = 2),
            event("Original", start, "P0D", revision = 3))
        assertEquals(mapOf("Original" to Instant.parse("2027-10-31T08:00:00Z")), end)
    }
}
