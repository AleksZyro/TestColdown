package com.andrin.examcountdown.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IcalDateTimeTest {
    private val zurich = ZoneId.of("Europe/Zurich")

    @Test
    fun floatingTimeUsesLocalZoneAndAllowsMissingSeconds() {
        assertEquals(
            Instant.parse("2024-02-29T08:30:00Z").toEpochMilli(),
            parseIcalTimedMillis("20240229T0930") { zurich }
        )
    }

    @Test
    fun utcValueIgnoresLocalZone() {
        assertEquals(
            Instant.parse("2026-07-01T09:30:25Z").toEpochMilli(),
            parseIcalTimedMillis("20260701T093025Z") { error("UTC must not ask for a local zone") }
        )
    }

    @Test
    fun impossibleDatesAndMidnightWrittenAs24AreRejected() {
        assertNull(parseIcalTimedMillis("20250229T093000Z") { zurich })
        assertNull(parseIcalTimedMillis("20260701T240000") { zurich })
    }
}
