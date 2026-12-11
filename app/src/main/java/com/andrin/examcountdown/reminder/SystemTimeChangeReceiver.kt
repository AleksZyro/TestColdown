package com.andrin.examcountdown.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recalculate wall-clock reminders when Android changes the system clock or zone. */
class SystemTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> ExamReminderScheduler.syncFromStoredExams(
                context.applicationContext
            )
        }
    }
}
