package com.andrin.examcountdown.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class QuietHoursPolicyTest {
    private val zurich = ZoneId.of("Europe/Zurich")
    private fun at(value: String) = Instant.parse(value).toEpochMilli()

    private fun adjust(trigger: String, examStart: String): Long? =
        adjustTriggerForQuietHours(at(trigger), at(examStart), true, 22 * 60, 2 * 60 + 30, zurich)

    @Test fun clocksBackUsesTheQuietEndInTheSameOccurrenceOfTheRepeatedHour() {
        assertEquals(at("2026-10-25T00:30:00Z"),
            adjust("2026-10-25T00:10:00Z", "2026-10-25T08:00:00Z"))
        assertEquals(at("2026-10-25T01:30:00Z"),
            adjust("2026-10-25T01:10:00Z", "2026-10-25T08:00:00Z"))
        assertNull(adjust("2026-10-25T01:10:00Z", "2026-10-25T01:25:00Z"))
    }

    @Test fun clocksForwardUsesTheFirstValidMinuteAfterTheMissingQuietEnd() {
        assertEquals(at("2026-03-29T01:00:00Z"),
            adjust("2026-03-29T00:50:00Z", "2026-03-29T01:15:00Z"))
        assertNull(adjust("2026-03-29T00:50:00Z", "2026-03-29T01:00:00Z"))
    }

    @Test fun ordinaryQuietHoursStillDeferOnlyUntilTheirEnd() {
        val normal = "2026-06-02T00:00:00Z"
        assertEquals(at("2026-06-02T00:30:00Z"), adjust(normal, "2026-06-02T08:00:00Z"))
        val outsideQuiet = "2026-06-02T01:00:00Z"
        assertEquals(at(outsideQuiet), adjust(outsideQuiet, "2026-06-02T08:00:00Z"))
    }
}
