package com.andrin.examcountdown.reminder

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.WorkManagerTaskExecutor
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.worker.ExamReminderWorker
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class QuietHoursDeliveryTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val notificationManager get() = app.getSystemService(NotificationManager::class.java)

    @Before
    fun allowSyntheticNotifications() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notificationManager.cancelAll()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(app, Configuration.Builder().build())
        }
    }

    @Test fun workDeliveredDuringQuietHoursDoesNotNotifyImmediately() = runBlocking {
        val exam = deliver(enabled = true)
        assertEquals("Late work must not notify during the current quiet window", 0, notificationManager.activeNotifications.size)
        assertEquals(1, pending(exam.id))
        runWorker(exam)
        assertEquals(1, pending(exam.id))
        ExamReminderScheduler.clearStoredExamReminders(app, exam.id)
        assertEquals(0, pending(exam.id))
    }

    @Test fun noCatchUpNotificationIsQueuedWhenQuietHoursEndAfterTheExam() = runBlocking {
        val exam = deliver(enabled = true, startsInMinutes = 45)
        assertEquals(0, notificationManager.activeNotifications.size)
        assertEquals(0, pending(exam.id))
    }

    @Test fun theSameWorkCanStillNotifyWithQuietHoursDisabled() = runBlocking {
        deliver(enabled = false)
        assertEquals(1, notificationManager.activeNotifications.size)
    }

    @Test fun aLateReminderDoesNotDuplicateAnExistingDeliveryAtQuietEnd() = runBlocking {
        val (exam, quiet) = createExam(enabled = true, regularAtQuietEnd = true)
        ExamReminderScheduler.scheduleExamReminder(app, exam, quiet)
        assertEquals(2, activeScheduled(exam.id))
        runWorker(exam)
        assertEquals("A planned reminder already covers this time", 2, activeScheduled(exam.id))
        assertEquals(0, notificationManager.activeNotifications.size)
    }

    @Test fun deliberateSnoozesRemainSeparateFromRegularDeliveries() = runBlocking {
        val (exam, quiet) = createExam(enabled = true, regularAtQuietEnd = true)
        ExamReminderScheduler.scheduleExamReminder(app, exam, quiet)
        ExamReminderScheduler.scheduleSnoozeReminder(app, exam.id, exam.startsAtEpochMillis)
        ExamReminderScheduler.scheduleExamReminder(app, exam, quiet)
        val workManager = WorkManager.getInstance(app)
        assertEquals(1, workManager.getWorkInfosForUniqueWork(snoozeWorkName(exam.id))
            .get(10, TimeUnit.SECONDS).count { it.state == WorkInfo.State.ENQUEUED })

        runWorker(exam, reminderLabel = "Snooze 10 min")
        assertEquals(3, activeScheduled(exam.id))
        runWorker(exam, snooze = true)
        assertEquals(3, activeScheduled(exam.id))
        assertEquals(1, pending(exam.id))
        ExamReminderScheduler.clearStoredExamReminders(app, exam.id)
        assertEquals(0, activeScheduled(exam.id))
        assertEquals(0, workManager.getWorkInfosForUniqueWork(snoozeWorkName(exam.id))
            .get(10, TimeUnit.SECONDS).count { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test fun anotherSnoozeReplacesTheDeferredSnoozeWithoutTouchingAutomaticReminders() = runBlocking {
        val (exam, quiet) = createExam(enabled = true)
        ExamReminderScheduler.scheduleExamReminder(app, exam, quiet)
        runWorker(exam)
        runWorker(exam, snooze = true)
        assertEquals(2, pending(exam.id))
        assertEquals(3, activeScheduled(exam.id))

        ExamReminderScheduler.scheduleSnoozeReminder(app, exam.id, exam.startsAtEpochMillis, delayMinutes = 30L)
        val workManager = WorkManager.getInstance(app)
        assertEquals(1, workManager.getWorkInfosForUniqueWork(snoozeWorkName(exam.id))
            .get(10, TimeUnit.SECONDS).count { it.state == WorkInfo.State.ENQUEUED })
        assertEquals("A replacement snooze should not leave the prior quiet-end delivery", 2, activeScheduled(exam.id))
        assertEquals("The automatic quiet-end delivery must survive", 1, pending(exam.id))
    }

    @Test fun deferredWorkShowsTheCurrentExamWhenNotificationsAreNoLongerQuiet() = runBlocking {
        val (exam, quiet) = createExam(enabled = true)
        runWorker(exam)
        assertEquals(0, notificationManager.activeNotifications.size)
        assertEquals(1, pending(exam.id))
        val repository = ExamRepository(app)
        val updated = exam.copy(title = "Aktualisierte Musterprüfung", location = "Raum F42")
        assertEquals(true, repository.updateManualExam(exam, updated))
        repository.saveQuietHours(quiet.copy(enabled = false))
        try {
            runWorker(exam, reminderLabel = "Nach stiller Zeit")
            val notification = notificationManager.activeNotifications.single().notification
            assertEquals(updated.title, notification.extras.getString(Notification.EXTRA_TITLE))
            assertEquals(true, notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains("Raum F42"))
            assertEquals("Nach stiller Zeit", notification.extras.getString(Notification.EXTRA_SUB_TEXT))
        } finally {
            ExamReminderScheduler.clearStoredExamReminders(app, exam.id)
        }
    }

    private fun activeScheduled(examId: String): Int {
        val workManager = WorkManager.getInstance(app)
        val regular = workManager.getWorkInfosByTag("exam-reminder-tag-$examId").get(10, TimeUnit.SECONDS)
        val deferred = workManager.getWorkInfosByTag(ExamReminderScheduler.quietDeliveryTag(examId))
            .get(10, TimeUnit.SECONDS)
        return (regular + deferred).distinctBy { it.id }.count { it.state == WorkInfo.State.ENQUEUED }
    }

    private fun pending(examId: String): Int = WorkManager.getInstance(app)
        .getWorkInfosByTag(ExamReminderScheduler.quietDeliveryTag(examId))
        .get(10, TimeUnit.SECONDS)
        .count { it.state == WorkInfo.State.ENQUEUED }

    private suspend fun deliver(enabled: Boolean, startsInMinutes: Long = 240): Exam {
        val (exam, _) = createExam(enabled, startsInMinutes)
        runWorker(exam)
        return exam
    }

    private suspend fun createExam(
        enabled: Boolean,
        startsInMinutes: Long = 240,
        regularAtQuietEnd: Boolean = false
    ): Pair<Exam, QuietHoursConfig> {
        val repository = ExamRepository(app)
        val now = System.currentTimeMillis()
        val localNow = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        val minute = localNow.hour * 60 + localNow.minute
        val quiet = QuietHoursConfig(
            enabled = enabled,
            startMinutesOfDay = Math.floorMod(minute - 10, 1440),
            endMinutesOfDay = (minute + 120) % 1440
        )
        repository.saveQuietHours(quiet)
        val startsAt = now + startsInMinutes * 60_000L
        val at = if (regularAtQuietEnd) {
            requireNotNull(adjustTriggerForQuietHours(now, startsAt, enabled,
                quiet.startMinutesOfDay, quiet.endMinutesOfDay, ZoneId.systemDefault()))
        } else null
        val exam = Exam(id = "quiet-delivery-" + UUID.randomUUID(), title = "Fiktive Prüfung",
            startsAtEpochMillis = startsAt, reminderMinutesBefore = 30, reminderAtEpochMillis = at)
        repository.addExam(exam)
        assertEquals(exam.startsAtEpochMillis, repository.readSnapshotForReminder().single { it.id == exam.id }.startsAtEpochMillis)
        return exam to quiet
    }

    private suspend fun runWorker(exam: Exam, snooze: Boolean = false, reminderLabel: String? = null) {
        val data = Data.Builder().putString(ExamReminderWorker.KEY_EXAM_ID, exam.id)
            .putLong(ExamReminderWorker.KEY_STARTS_AT, exam.startsAtEpochMillis)
            .putBoolean(ExamReminderWorker.KEY_SNOOZE, snooze)
            .putString(ExamReminderWorker.KEY_REMINDER_LABEL, reminderLabel)
            .build()
        val executor = Executor { it.run() }
        val parameters = WorkerParameters(
            UUID.randomUUID(), data, emptyList(), WorkerParameters.RuntimeExtras(), 0, 0,
            executor, WorkManagerTaskExecutor(executor), WorkerFactory.getDefaultWorkerFactory(),
            { _, _, _ -> error("No progress update expected") },
            { _, _, _ -> error("No foreground transition expected") }
        )
        ExamReminderWorker(app, parameters).doWork()
    }
}
