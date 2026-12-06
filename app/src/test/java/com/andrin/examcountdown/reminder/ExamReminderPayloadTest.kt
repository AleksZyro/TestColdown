package com.andrin.examcountdown.reminder

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.worker.ExamReminderWorker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ExamReminderPayloadTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun startWorkManager() {
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(app, Configuration.Builder().build())
        }
    }

    @Test
    fun schedulesAnExamWithoutPuttingLongDisplayTextIntoWorkData() = runBlocking {
        val exam = Exam(
            id = "fixture-long-display-text",
            title = "A".repeat(8_000),
            location = "B".repeat(5_000),
            startsAtEpochMillis = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(2),
            reminderMinutesBefore = 30
        )
        ExamReminderScheduler.scheduleExamReminder(app, exam, QuietHoursConfig(enabled = false))
        val jobs = WorkManager.getInstance(app)
            .getWorkInfosByTag("exam-reminder-tag-${exam.id}").get(10, TimeUnit.SECONDS)
        assertEquals(1, jobs.size)
    }

    @Test
    fun legacySnoozeActionWithLongDisplayTextStillSchedules() {
        val id = "fixture-legacy-snooze"
        val intent = Intent(ExamReminderActionReceiver.ACTION_SNOOZE_10_MIN).apply {
            putExtra(ExamReminderWorker.KEY_EXAM_ID, id)
            putExtra(ExamReminderWorker.KEY_STARTS_AT, System.currentTimeMillis() + TimeUnit.HOURS.toMillis(2))
            putExtra("title", "A".repeat(8_000))
            putExtra("location", "B".repeat(5_000))
        }
        ExamReminderActionReceiver().onReceive(app, intent)
        val jobs = WorkManager.getInstance(app)
            .getWorkInfosForUniqueWork(snoozeWorkName(id)).get(10, TimeUnit.SECONDS)
        assertEquals(1, jobs.size)
    }
}
