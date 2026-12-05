package com.andrin.examcountdown.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.R
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.util.SchoolTime
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class WidgetTapRefreshTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val legacyAction = "com.andrin.examcountdown.widget.NEXT_REFRESH"
    private val provider = NextExamWidgetProvider::class.java

    @Test fun refreshTapPaintsOnlyTheRequestedWidgetBeforeCalendarSync() = runBlocking {
        val repository = ExamRepository(context)
        val start = Instant.parse("2026-12-08T08:00:00Z").toEpochMilli()
        val one = Exam(id = "tap-first", title = "Physik", startsAtEpochMillis = start + 60_000L)
        val two = Exam(id = "tap-second", title = "Deutsch", startsAtEpochMillis = start + 600_000L)
        repository.addExam(one)
        repository.addExam(two)
        var now = start
        SchoolTime.nowProvider = { now }
        try {
            val manager = AppWidgetManager.getInstance(context)
            val widgets = shadowOf(manager)
            val target = widgets.createWidget(provider, R.layout.widget_next_exam)
            val neighbour = widgets.createWidget(provider, R.layout.widget_next_exam)
            NextExamWidgetProvider.updateWidgets(context, manager, intArrayOf(target, neighbour))
            fun shown(id: Int): String = widgets.getViewFor(id)
                .findViewById<TextView>(R.id.nextExamTitle).text.toString()

            assertEquals(one.title, shown(target))
            now = one.startsAtEpochMillis + 1L
            var requestedSync = false
            assertTrue(handleWidgetRefreshTap(
                context, refreshIntent(target), provider, legacyAction,
                render = NextExamWidgetProvider.Companion::updateWidgets,
                requestCalendarSync = {
                    // A completely local render already happened; no calendar response is required.
                    assertEquals(two.title, shown(target))
                    requestedSync = true
                }
            ))
            assertTrue(requestedSync)
            assertEquals(one.title, shown(neighbour))
        } finally {
            SchoolTime.resetNowProviderForTest()
            repository.deleteExam(one.id)
            repository.deleteExam(two.id)
        }
    }

    @Test fun missingAndWrongProviderIdsDoNotRefreshOrTriggerSync() {
        val widgets = shadowOf(AppWidgetManager.getInstance(context))
        val otherProviderId = widgets.createWidget(ExamListWidgetProvider::class.java, R.layout.widget_exam_list)

        fun run(intent: Intent): Boolean = handleWidgetRefreshTap(
            context, intent, provider, legacyAction,
            render = { _, _, _ -> error("Unexpected render") },
            requestCalendarSync = { error("Unexpected sync") }
        )

        assertTrue(run(refreshIntent(otherProviderId)))
        assertTrue(run(Intent(WidgetIntents.ACTION_REFRESH)))
        assertFalse(run(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)))
    }

    @Test fun legacyActionWithoutIdOnlyRefreshesWidgetsOfItsOwnProvider() {
        val widgets = shadowOf(AppWidgetManager.getInstance(context))
        val first = widgets.createWidget(provider, R.layout.widget_next_exam)
        val second = widgets.createWidget(provider, R.layout.widget_next_exam)
        widgets.createWidget(ExamListWidgetProvider::class.java, R.layout.widget_exam_list)
        var rendered = emptySet<Int>()
        assertTrue(handleWidgetRefreshTap(
            context, Intent(legacyAction), provider, legacyAction,
            render = { _, _, ids -> rendered = ids.toSet() },
            requestCalendarSync = {}
        ))
        assertEquals(setOf(first, second), rendered)
    }

    private fun refreshIntent(id: Int): Intent =
        Intent(WidgetIntents.ACTION_REFRESH).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
}
