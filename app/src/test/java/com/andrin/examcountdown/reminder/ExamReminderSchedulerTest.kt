package com.andrin.examcountdown.reminder

import java.util.concurrent.atomic.AtomicInteger
import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
            exam, QuietHoursConfig(), nowMillis = start - 2_880 * 60_000L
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

    @Test
    fun concurrent_versioned_resyncs_run_once_and_mark_only_after_success() = runBlocking {
        val storedVersion = AtomicInteger(-1)
        val syncCount = AtomicInteger(0)

        coroutineScope {
            repeat(2) {
                launch {
                    ExamReminderScheduler.syncOnlyIfVersionChanged(
                        currentVersion = 38,
                        readVersion = storedVersion::get,
                        sync = {
                            syncCount.incrementAndGet()
                            delay(10)
                        },
                        persistVersion = { storedVersion.set(it); true }
                    )
                }
            }
        }

        assertEquals(1, syncCount.get())
        assertEquals(38, storedVersion.get())
    }

    @Test
    fun failed_resync_does_not_mark_the_version_as_scheduled() = runBlocking {
        val storedVersion = AtomicInteger(-1)
        try {
            ExamReminderScheduler.syncOnlyIfVersionChanged(
                currentVersion = 38,
                readVersion = storedVersion::get,
                sync = { error("resync failed") },
                persistVersion = { storedVersion.set(it); true }
            )
        } catch (_: IllegalStateException) {
            // The next process start must retry this unfinished schedule.
        }

        assertEquals(-1, storedVersion.get())
    }
}
