package com.andrin.examcountdown.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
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
        ExamReminderScheduler.replanStoredExams(applicationContext)
        withContext(Dispatchers.IO) { WidgetUpdater.updateAll(applicationContext) }
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.e("ReminderClockChange", "Could not reschedule reminders", error)
        if (runAttemptCount < 2) Result.retry() else Result.failure()
    }

    companion object {
        internal const val WORK_NAME = "reminder-clock-change"

        internal fun enqueue(context: Context): Operation =
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<ReminderClockChangeWorker>().build()
            )
    }
}
