package com.andrin.examcountdown.ui

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.reminder.normalizedReminderLeadTimes
import com.andrin.examcountdown.util.SchoolTime
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZonedDateTime

internal fun manualExamPickerDateTime(epochMillis: Long): ZonedDateTime =
    Instant.ofEpochMilli(epochMillis).atZone(SchoolTime.schoolZone)

internal fun manualExamPickerSelection(
    initial: ZonedDateTime, year: Int, month: Int, day: Int, hour: Int, minute: Int
): Long? {
    val requested = LocalDateTime.of(year, month, day, hour, minute)
    val zone = SchoolTime.schoolZone
    if (zone.rules.getValidOffsets(requested).isEmpty()) return null
    // Keep the original offset if the chosen wall-clock minute occurs twice.
    return ZonedDateTime.ofLocal(requested, zone, initial.offset).toInstant().toEpochMilli()
}

internal fun editedManualExam(
    original: Exam,
    subject: String?,
    title: String,
    location: String?,
    startsAtMillis: Long,
    reminderAtMillis: Long?,
    relativeLeadTimes: List<Long>
): Exam {
    val leads = relativeLeadTimes.filter { it > 0L }.distinct().sorted()
    val sameRelativeSchedule = leads == original.normalizedReminderLeadTimes()
    return original.copy(
        subject = subject?.trim()?.takeIf { it.isNotEmpty() },
        title = title.trim(),
        location = location?.trim()?.takeIf { it.isNotEmpty() },
        startsAtEpochMillis = startsAtMillis,
        reminderAtEpochMillis = reminderAtMillis,
        reminderMinutesBefore = if (sameRelativeSchedule) original.reminderMinutesBefore else null,
        reminderLeadTimesMinutes = if (sameRelativeSchedule) original.reminderLeadTimesMinutes else leads
    )
}
