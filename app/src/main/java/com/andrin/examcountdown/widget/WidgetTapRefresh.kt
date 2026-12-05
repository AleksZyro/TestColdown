package com.andrin.examcountdown.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.andrin.examcountdown.worker.IcalSyncScheduler

internal fun handleWidgetRefreshTap(
    context: Context,
    intent: Intent,
    provider: Class<out AppWidgetProvider>,
    legacyAction: String,
    render: (Context, AppWidgetManager, IntArray) -> Unit,
    requestCalendarSync: (Context) -> Unit = IcalSyncScheduler::syncNow
): Boolean {
    val legacy = intent.action == legacyAction
    if (!legacy && intent.action != WidgetIntents.ACTION_REFRESH) return false

    val appContext = context.applicationContext
    val manager = AppWidgetManager.getInstance(appContext)
    val installed = manager.getAppWidgetIds(ComponentName(appContext, provider))
    val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    val targets = when {
        id != AppWidgetManager.INVALID_APPWIDGET_ID -> if (id in installed) intArrayOf(id) else intArrayOf()
        legacy -> installed // Old refresh buttons did not always carry an ID.
        else -> intArrayOf()
    }

    if (targets.isNotEmpty()) {
        // Paint the current local snapshot before asking for network-dependent calendar work.
        render(appContext, manager, targets)
        requestCalendarSync(appContext)
    }
    return true
}
