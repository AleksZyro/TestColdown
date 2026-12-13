package com.andrin.examcountdown.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.andrin.examcountdown.data.ExamRepository
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ExamNotificationManager {
    const val CHANNEL_ID = "exam_reminders"

    private const val REMINDER_ID = 0
    private val privacyMutex = Mutex()

    private fun reminderTag(examId: String): String = "exam-reminder:$examId"

    internal fun postReminder(context: Context, examId: String, notification: Notification) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Remove the old untagged notification on upgrade; current reminders
        // use the full exam ID, so different exams cannot replace each other.
        manager.cancel(examId.hashCode())
        manager.notify(reminderTag(examId), REMINDER_ID, notification)
    }

    internal fun dismissReminder(context: Context, examId: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(reminderTag(examId), REMINDER_ID)
        manager.cancel(examId.hashCode())
    }

    internal suspend fun <T> withAppLockPrivacy(context: Context, post: (Boolean) -> T): T =
        privacyMutex.withLock {
            val hideDetails = try {
                ExamRepository(context.applicationContext).appLockEnabledFlow.first()
            } catch (_: IOException) {
                true
            }
            post(hideDetails)
        }

    internal suspend fun clearCalendarNotifications(context: Context) {
        privacyMutex.withLock {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return@withLock
            for (active in manager.activeNotifications) {
                if (active.notification.channelId == CHANNEL_ID ||
                    active.notification.channelId == TimetableSyncNotificationManager.CHANNEL_ID
                ) {
                    manager.cancel(active.tag, active.id)
                }
            }
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(NotificationManager::class.java)
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Prüfungserinnerungen",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Benachrichtigungen vor deinen Prüfungen"
        }
        manager.createNotificationChannel(channel)
    }
}
