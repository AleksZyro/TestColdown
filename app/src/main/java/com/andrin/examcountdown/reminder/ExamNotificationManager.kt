package com.andrin.examcountdown.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object ExamNotificationManager {
    const val CHANNEL_ID = "exam_reminders"

    private const val REMINDER_ID = 0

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
