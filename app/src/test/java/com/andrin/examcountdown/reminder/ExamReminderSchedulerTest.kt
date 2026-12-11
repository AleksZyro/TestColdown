package com.andrin.examcountdown.reminder

import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamReminderSchedulerTest {
    @Test
    fun remindersUseLeadTimeLabelsAndKeepOnlyDistinctFutureInstants() {
        val start = 3_000 * 60_000L
        val exam = Exam(
            title = "Mathematik",
            startsAtEpochMillis = start,
            reminderAtEpochMillis = start - 15 * 60_000L,
            reminderLeadTimesMinutes = listOf(15, 60, 1_560, 2_880, 60)
        )
        val reminders = ExamReminderScheduler.resolveTriggerTimes(
            exam, QuietHoursConfig(), nowMillis = start - 2_880 * 60_000L
        )
        assertEquals(
            listOf(
                start - 1_560 * 60_000L to "1 Tag 2 Std vorher",
                start - 60 * 60_000L to "1 Std vorher",
                start - 15 * 60_000L to "Geplante Erinnerung"
            ),
            reminders.map { it.triggerAtMillis to it.label }
        )
    }
}
