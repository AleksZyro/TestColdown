package com.andrin.examcountdown.worker

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.andrin.examcountdown.MainActivity
import com.andrin.examcountdown.R
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.reminder.ExamNotificationManager
import com.andrin.examcountdown.reminder.ExamReminderActionReceiver
import com.andrin.examcountdown.reminder.ExamReminderScheduler
import com.andrin.examcountdown.reminder.adjustTriggerForQuietHours
import com.andrin.examcountdown.reminder.selectReminderExam
import com.andrin.examcountdown.util.formatExamDate
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class ReminderPostResult {
    Submitted, AppNotificationsDisabled, ReminderChannelDisabled
}

class ExamReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val examId = inputData.getString(KEY_EXAM_ID) ?: return Result.failure()
        val startsAt = inputData.getLong(KEY_STARTS_AT, -1L)
        if (startsAt <= 0L) return Result.failure()
        if (startsAt <= System.currentTimeMillis()) return Result.success()
        val repository = ExamRepository(applicationContext)
        val (exams, quietHours) = try {
            repository.readSnapshotForReminder() to repository.readQuietHoursConfig()
        } catch (_: IOException) {
            return Result.retry()
        }
        val now = System.currentTimeMillis()
        val reminderLabel = inputData.getString(KEY_REMINDER_LABEL)
        val exam = selectReminderExam(exams, examId, startsAt, now) ?: return Result.success()
        // WorkManager may run a planned reminder later than its earliest start.
        val deliverAt = adjustTriggerForQuietHours(
            triggerAtMillis = now,
            examStartMillis = startsAt,
            enabled = quietHours.enabled,
            startMinutesOfDay = quietHours.startMinutesOfDay,
            endMinutesOfDay = quietHours.endMinutesOfDay,
            zone = ZoneId.systemDefault()
        ) ?: return Result.success()

        currentCoroutineContext().ensureActive()
        if (deliverAt > now) {
            return try {
                // Previously enqueued snoozes only stored a display label.
                val snooze = inputData.getBoolean(KEY_SNOOZE, false) ||
                    reminderLabel?.startsWith("Erneut in ", ignoreCase = true) == true ||
                    reminderLabel?.startsWith("Snooze", ignoreCase = true) == true
                ExamReminderScheduler.deferDeliveryUntilQuietHoursEnd(
                    applicationContext, examId, startsAt, deliverAt, now, snooze
                )
                Result.success()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Result.retry()
            }
        }
        ExamNotificationManager.withAppLockPrivacy(applicationContext) { hideDetails ->
            showImmediateNotification(
                context = applicationContext,
                examId = exam.id,
                title = exam.title,
                location = exam.location,
                startsAtMillis = exam.startsAtEpochMillis,
                reminderLabel = reminderLabel,
                hideDetails = hideDetails
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_EXAM_ID = "exam_id"
        const val KEY_STARTS_AT = "starts_at"
        const val KEY_REMINDER_LABEL = "reminder_label"
        const val KEY_SNOOZE = "is_snooze"

        internal fun showImmediateNotification(
            context: Context,
            examId: String,
            title: String,
            location: String?,
            startsAtMillis: Long,
            reminderLabel: String?,
            allowSnooze: Boolean = true,
            hideDetails: Boolean = false
        ): ReminderPostResult {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val permissionGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!permissionGranted) return ReminderPostResult.AppNotificationsDisabled
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager == null || !manager.areNotificationsEnabled()) {
                return ReminderPostResult.AppNotificationsDisabled
            }

            ExamNotificationManager.ensureChannel(context)
            if (manager.getNotificationChannel(ExamNotificationManager.CHANNEL_ID)
                    ?.importance == NotificationManager.IMPORTANCE_NONE) {
                return ReminderPostResult.ReminderChannelDisabled
            }

            val startText = formatExamDate(startsAtMillis)
            val compactLine = listOfNotNull(
                startText,
                location?.trim()?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val statusText = reminderLabel
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.replace("Snooze", "Erneut")

            val openAppIntent = Intent(context, MainActivity::class.java)
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                examId.hashCode(),
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val now = System.currentTimeMillis()
            val remainingMillis = startsAtMillis - now
            val bigText = buildString {
                append("Start: $startText")
                location?.trim()?.takeIf { it.isNotBlank() }?.let {
                    append("\nOrt: $it")
                }
                statusText?.let {
                    append("\nHinweis: $it")
                }
            }

            val notification = NotificationCompat.Builder(context, ExamNotificationManager.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_exam)
                .setContentTitle(if (hideDetails) "Prüfungserinnerung" else title)
                .setContentText(if (hideDetails) "Öffne die App für Details." else compactLine)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openAppPendingIntent)

            if (hideDetails) {
                notification.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                ExamNotificationManager.postReminder(context, examId, notification.build())
                return ReminderPostResult.Submitted
            }

            notification.setSubText(statusText ?: "Prüfungs-Erinnerung")
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))

            if (allowSnooze && remainingMillis > 10L * 60L * 1000L) {
                notification.addAction(
                    R.drawable.ic_notification_exam,
                    "10 Min später",
                    createSnoozePendingIntent(
                        context = context,
                        examId = examId,
                        startsAtMillis = startsAtMillis,
                        action = ExamReminderActionReceiver.ACTION_SNOOZE_10_MIN
                    )
                )
            }
            if (allowSnooze && remainingMillis > 30L * 60L * 1000L) {
                notification.addAction(
                    R.drawable.ic_notification_exam,
                    "30 Min später",
                    createSnoozePendingIntent(
                        context = context,
                        examId = examId,
                        startsAtMillis = startsAtMillis,
                        action = ExamReminderActionReceiver.ACTION_SNOOZE_30_MIN
                    )
                )
            }

            ExamNotificationManager.postReminder(context, examId, notification.build())
            return ReminderPostResult.Submitted
        }

        private fun createSnoozePendingIntent(
            context: Context,
            examId: String,
            startsAtMillis: Long,
            action: String
        ): PendingIntent {
            val snoozeIntent = Intent(context, ExamReminderActionReceiver::class.java).apply {
                this.action = action
                // Intent extras do not distinguish PendingIntent identities.
                data = Uri.Builder()
                    .scheme("testcoldown")
                    .authority("exam-reminder")
                    .appendPath(examId)
                    .build()
                putExtra(KEY_EXAM_ID, examId)
                putExtra(KEY_STARTS_AT, startsAtMillis)
            }
            return PendingIntent.getBroadcast(
                context,
                0,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
