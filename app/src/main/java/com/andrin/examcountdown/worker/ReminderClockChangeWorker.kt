package com.andrin.examcountdown.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.andrin.examcountdown.reminder.ExamReminderScheduler
import com.andrin.examcountdown.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReminderClockChangeWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = try {
        val startup = inputData.getBoolean(ONLY_IF_CHANGED, false)
        ExamReminderScheduler.replanStoredExams(applicationContext, onlyIfChanged = startup)
        if (!startup) withContext(Dispatchers.IO) { WidgetUpdater.updateAll(applicationContext) }
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.e("ReminderClockChange", "Could not reschedule reminders", error)
        if (runAttemptCount < 2) Result.retry() else Result.failure()
    }

    companion object {
        internal const val WORK_NAME = "reminder-clock-change"
        private const val STARTUP_WORK_NAME = "reminder-startup-recovery"
        private const val ONLY_IF_CHANGED = "only_if_changed"

        internal fun enqueueStartup(context: Context): Operation =
            WorkManager.getInstance(context).enqueueUniqueWork(
                STARTUP_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ReminderClockChangeWorker>()
                    .setInputData(Data.Builder().putBoolean(ONLY_IF_CHANGED, true).build())
                    .build()
            )

        internal fun enqueue(context: Context): Operation =
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<ReminderClockChangeWorker>().build()
            )
    }
}
