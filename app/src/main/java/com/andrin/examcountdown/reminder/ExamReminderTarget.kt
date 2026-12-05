package com.andrin.examcountdown.reminder

import com.andrin.examcountdown.model.Exam

internal fun snoozeWorkName(examId: String): String = "exam-reminder-snooze-$examId"

internal fun selectReminderExam(
    exams: List<Exam>,
    examId: String,
    scheduledStart: Long,
    now: Long
): Exam? =
    if (now >= scheduledStart) null
    else exams.firstOrNull {
        it.id == examId &&
            it.startsAtEpochMillis == scheduledStart &&
            (it.reminderAtEpochMillis != null || it.normalizedReminderLeadTimes().isNotEmpty())
    }

internal fun Exam.normalizedReminderLeadTimes(): List<Long> =
    (reminderLeadTimesMinutes + listOfNotNull(reminderMinutesBefore))
        .filter { it > 0L }.distinct().sorted()

internal fun reminderIdsInvalidatedByRestore(
    previous: List<Exam>,
    restored: List<Exam>
): List<String> {
    val currentById = restored.associateBy { it.id }
    return previous.filter { before ->
        val after = currentById[before.id]
        after == null ||
            before.startsAtEpochMillis != after.startsAtEpochMillis ||
            before.reminderAtEpochMillis != after.reminderAtEpochMillis ||
            before.normalizedReminderLeadTimes() != after.normalizedReminderLeadTimes()
    }.map { it.id }
}
