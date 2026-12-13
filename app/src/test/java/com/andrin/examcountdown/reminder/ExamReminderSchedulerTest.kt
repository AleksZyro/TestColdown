package com.andrin.examcountdown.reminder

import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamReminderSchedulerTest {
    @Test
    fun remindersKeepTheLeadTimeAndOnlyDistinctFutureInstants() {
        val start = 3_000 * 60_000L
        val exam = Exam(
            title = "Mathematik",
            startsAtEpochMillis = start,
            reminderAtEpochMillis = start - 15 * 60_000L,
            reminderLeadTimesMinutes = listOf(15, 60, 1_560, 2_880, 60)
        )
        val reminders = ExamReminderScheduler.resolveTriggerTimes(
            ApplicationProvider.getApplicationContext<Context>(),
            exam,
            QuietHoursConfig(),
            nowMillis = start - 2_880 * 60_000L
        )
        assertEquals(
            listOf(
                start - 1_560 * 60_000L to 1_560L,
                start - 60 * 60_000L to 60L,
                start - 15 * 60_000L to null
            ),
            reminders.map { it.triggerAtMillis to it.leadMinutes }
        )
    }
}
