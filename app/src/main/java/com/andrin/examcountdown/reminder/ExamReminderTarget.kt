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
    else exams.firstOrNull { it.id == examId && it.startsAtEpochMillis == scheduledStart }
