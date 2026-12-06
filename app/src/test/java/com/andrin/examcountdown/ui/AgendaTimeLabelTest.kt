package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AgendaTimeLabelTest {
    private val zone = ZoneId.of("Europe/Zurich")
    private fun millis(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    @Test fun allDayMembershipUsesLocalDatesAndExcludesTheFollowingMidnight() {
        val dates = agendaLocalDays(millis("2026-10-24T00:00"), millis("2026-10-26T00:00"), true, zone)
        assertEquals(LocalDate.parse("2026-10-24")..LocalDate.parse("2026-10-25"), dates)
        val shortClockDay = agendaLocalDays(millis("2026-03-29T00:00"), null, true, zone)
        assertEquals(LocalDate.parse("2026-03-29")..LocalDate.parse("2026-03-29"), shortClockDay)
    }

    @Test fun monthsCanShareOneAllDayEventWithoutMovingTimedEntries() {
        val spansMonths = agendaLocalDays(millis("2026-09-30T00:00"), millis("2026-10-02T00:00"), true, zone)
        assertEquals(LocalDate.parse("2026-09-30")..LocalDate.parse("2026-10-01"), spansMonths)
        val timed = agendaLocalDays(millis("2026-09-30T23:30"), millis("2026-10-01T00:45"), false, zone)
        assertEquals(LocalDate.parse("2026-09-30")..LocalDate.parse("2026-09-30"), timed)
    }

    @Test fun sameDayRangeShowsTheStartTimeOnlyOnce() {
        assertEquals("03.10. · 08:00 – 09:00", formatAgendaTimeLabel(
            millis("2026-10-03T08:00"), millis("2026-10-03T09:00"), false, zone
        ))
    }

    @Test fun overnightRangeRetainsBothDatesInTheSchoolTimezone() {
        assertEquals("03.10. · 23:30 – 04.10. · 01:00", formatAgendaTimeLabel(
            millis("2026-10-03T23:30"), millis("2026-10-04T01:00"), false, zone
        ))
    }

    @Test fun singleTimeAndAllDayLabelsAvoidAnInventedEndOrMidnightTime() {
        assertEquals("03.10. · 08:00", formatAgendaTimeLabel(millis("2026-10-03T08:00"), null, false, zone))
        assertEquals("03.10. · Ganztägig", formatAgendaTimeLabel(
            millis("2026-10-03T00:00"), millis("2026-10-04T00:00"), true, zone
        ))
        assertEquals("03.10. – 05.10. · Ganztägig", formatAgendaTimeLabel(
            millis("2026-10-03T00:00"), millis("2026-10-06T00:00"), true, zone
        ))
    }
}
