package com.andrin.examcountdown.util

import java.time.Instant
import java.time.LocalDateTime
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgendaPickerTimeTest {
    @Test
    fun agendaDateAndTimeDoNotFollowThePhoneTimeZone() {
        val previousDefault = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val start = instant("2026-12-08T07:15:00Z")
            assertEquals(LocalDateTime.of(2026, 12, 8, 8, 15), schoolPickerTime(start).toLocalDateTime())
            assertEquals(instant("2026-12-09T07:15:00Z"), agendaStartOnDate(start, 2026, 12, 9))
            assertEquals(instant("2026-12-08T08:05:00Z"), agendaStartAtTime(start, 9, 5))
        } finally {
            TimeZone.setDefault(previousDefault)
        }
    }

    @Test
    fun daylightSavingGapRejectsAnUnrepresentableTimeWithoutMovingIt() {
        assertNull(agendaStartAtTime(instant("2026-03-29T00:30:00Z"), 2, 30))
        assertNull(agendaStartOnDate(instant("2026-03-28T01:30:00Z"), 2026, 3, 29))
        assertEquals(instant("2026-03-29T01:30:00Z"),
            agendaStartAtTime(instant("2026-03-29T00:30:00Z"), 3, 30))
    }

    @Test
    fun preservingAnExistingAutumnOffsetDoesNotMoveTheEventAnHour() {
        assertEquals(instant("2026-10-25T00:45:00Z"),
            agendaStartAtTime(instant("2026-10-25T00:15:00Z"), 2, 45))
        assertEquals(instant("2026-10-25T01:45:00Z"),
            agendaStartAtTime(instant("2026-10-25T01:15:00Z"), 2, 45))
    }

    private fun instant(value: String): Long = Instant.parse(value).toEpochMilli()
}
