package com.andrin.examcountdown.reminder

import android.content.BroadcastReceiver
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.andrin.examcountdown.widget.ExamListWidgetProvider
import com.andrin.examcountdown.widget.NextExamWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Recalculate wall-clock reminders when Android changes the system clock or zone. */
class SystemTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!shouldReschedule(intent?.action)) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ExamReminderScheduler.syncFromStoredExamsNow(appContext)
                refreshWidgets(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal fun shouldReschedule(action: String?): Boolean = when (action) {
        Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> true
        else -> false
    }

    private fun refreshWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        listOf(NextExamWidgetProvider::class.java, ExamListWidgetProvider::class.java)
            .forEach { provider ->
                val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                if (ids.isNotEmpty()) {
                    context.sendBroadcast(
                        Intent(context, provider)
                            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    )
                }
            }
    }
}
