package com.andrin.examcountdown.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class WidgetWindowTest {
    private fun at(value: String) = Instant.parse(value).toEpochMilli()

    private fun exam(id: String, time: String): WidgetTimelineItem {
        val start = at(time)
        return WidgetTimelineItem(id, id, start, start, WidgetItemKind.EXAM)
    }

    @Test fun springCutoffIncludesOnlyThroughTheSameZurichClockTime() {
        // 08:00 CET on the 22nd and 08:00 CEST on the 29th are 167 hours apart.
        val now = at("2026-03-22T07:00:00Z")
        val items = listOf(
            exam("cutoff", "2026-03-29T06:00:00Z"),
            exam("after", "2026-03-29T06:30:00Z")
        )
        val config = WidgetConfig(windowDays = 7)

        assertEquals(listOf("cutoff"), selectWidgetItems(items, config, now, 5).map { it.id })
        assertEquals(listOf("cutoff", "after"),
            selectWidgetItems(items, config.copy(windowDays = WIDGET_WINDOW_DAYS_ALL), now, 5).map { it.id })
    }

    @Test fun autumnCutoffRetainsTheLastZurichHourForListAndNextWidget() {
        // 08:00 CEST on the 18th and 08:00 CET on the 25th are 169 hours apart.
        val now = at("2026-10-18T06:00:00Z")
        val items = listOf(
            exam("last-hour", "2026-10-25T06:30:00Z"),
            exam("cutoff", "2026-10-25T07:00:00Z"),
            exam("after", "2026-10-25T07:00:01Z")
        )
        val config = WidgetConfig(windowDays = 7)

        assertEquals(listOf("last-hour", "cutoff"), selectWidgetItems(items, config, now, 5).map { it.id })
        assertEquals("last-hour", selectWidgetItems(items, config, now, 1, nextOnly = true).single().id)
    }
}
