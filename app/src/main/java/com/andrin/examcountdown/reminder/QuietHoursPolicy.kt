package com.andrin.examcountdown.reminder

import java.time.Instant
import java.time.ZoneId

internal fun adjustTriggerForQuietHours(
    triggerAtMillis: Long,
    examStartMillis: Long,
    enabled: Boolean,
    startMinutesOfDay: Int,
    endMinutesOfDay: Int,
    zone: ZoneId
): Long? {
    if (!enabled) return triggerAtMillis

    val dateTime = Instant.ofEpochMilli(triggerAtMillis).atZone(zone).toLocalDateTime()
    val minuteOfDay = dateTime.hour * 60 + dateTime.minute

    val start = startMinutesOfDay.coerceIn(0, 24 * 60 - 1)
    val end = endMinutesOfDay.coerceIn(0, 24 * 60 - 1)
    if (start == end) return triggerAtMillis

    val isOvernight = start > end
    val inQuiet = if (isOvernight) {
        minuteOfDay >= start || minuteOfDay < end
    } else {
        minuteOfDay in start until end
    }
    if (!inQuiet) return triggerAtMillis

    val quietEnd = if (isOvernight && minuteOfDay >= start) {
        dateTime.toLocalDate().plusDays(1)
            .atTime(end / 60, end % 60)
    } else {
        dateTime.toLocalDate()
            .atTime(end / 60, end % 60)
    }

    val offsetTransition = zone.rules.getTransition(quietEnd)
    val resumeAt = if (offsetTransition?.isGap == true) {
        // The clock skipped the configured end; resume when it first passes it.
        offsetTransition.instant
    } else {
        val earliest = quietEnd.atZone(zone)
        if (earliest.toInstant().toEpochMilli() < triggerAtMillis) {
            // During the repeated hour, the first end can be before this trigger.
            earliest.withLaterOffsetAtOverlap().toInstant()
        } else {
            earliest.toInstant()
        }
    }

    val adjusted = resumeAt.toEpochMilli()
    return adjusted.takeIf { it >= triggerAtMillis && it < examStartMillis }
}
