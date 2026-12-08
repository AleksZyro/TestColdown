package com.andrin.examcountdown.ui

import com.andrin.examcountdown.util.formatCountdown
import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownWordingTest {
    @Test fun singularAndPluralDaysReadNaturally() {
        val now = 1_000_000L
        assertEquals("in 1 Tag 1 Std 1 Min", formatCountdown(now + 90_060_000L, now))
        assertEquals("in 2 Tagen 0 Std 0 Min", formatCountdown(now + 172_800_000L, now))
    }
}
