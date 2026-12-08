package com.andrin.examcountdown.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.andrin.examcountdown.util.SchoolTime

class NextExamWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!handleWidgetRefreshTap(
                context, intent, NextExamWidgetProvider::class.java,
                legacyAction = "com.andrin.examcountdown.widget.NEXT_REFRESH",
                render = Companion::updateWidgets
            )
        ) {
            super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPreferences.clearConfig(context, it) }
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val now = SchoolTime.nowMillis()
            appWidgetIds.forEach { id ->
                val config = WidgetPreferences.readConfig(context, id)
                val options = appWidgetManager.getAppWidgetOptions(id)
                val (landscape, portrait) = nextWidgetOrientations(options)
                val scale = context.resources.configuration.fontScale
                val limit = maxOf(nextWidgetRowLimit(landscape, config, scale), nextWidgetRowLimit(portrait, config, scale))
                val items = WidgetContentLoader.loadUpcomingItems(context, id, 1 + limit, nextOnly = true, now = now)
                val views = WidgetPresentation.nextForLauncher(context, id, config, items, options, now)
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }
}
