package com.andrin.examcountdown.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.R
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.util.SchoolTime
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class WidgetHostRefreshTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun bothProvidersAskAndroidForPeriodicUpdates() {
        for (providerXml in listOf(R.xml.next_exam_widget_info, R.xml.exam_list_widget_info)) {
            context.resources.getXml(providerXml).use { xml ->
                var event = xml.eventType
                while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) event = xml.next()
                assertEquals("appwidget-provider", xml.name)
                assertEquals(1_800_000, xml.getAttributeIntValue(
                    "http://schemas.android.com/apk/res/android", "updatePeriodMillis", 0
                ))
            }
        }
    }

    @Test fun schedulerBroadcastMovesBothWidgetsPastTheFirstExamWithoutACalendar() = runBlocking {
        val repository = ExamRepository(context)
        val start = Instant.parse("2026-12-08T08:00:00Z").toEpochMilli()
        val first = Exam(id = "widget-first", title = "Mathematik", startsAtEpochMillis = start + 60_000L)
        val second = Exam(id = "widget-second", title = "Geschichte", startsAtEpochMillis = start + 600_000L)
        repository.addExam(first)
        repository.addExam(second)
        var now = start
        SchoolTime.nowProvider = { now }
        try {
            val manager = shadowOf(AppWidgetManager.getInstance(context))
            val next = manager.createWidget(NextExamWidgetProvider::class.java, R.layout.widget_next_exam)
            val list = manager.createWidget(ExamListWidgetProvider::class.java, R.layout.widget_exam_list)
            val nextProvider = NextExamWidgetProvider()
            val listProvider = ExamListWidgetProvider()

            fun refreshBoth() {
                nextProvider.onReceive(context, hostUpdate(next))
                listProvider.onReceive(context, hostUpdate(list))
            }
            fun assertFirstVisible(title: String) {
                assertEquals(title, manager.getViewFor(next).findViewById<TextView>(R.id.nextExamTitle).text.toString())
                val rows = manager.getViewFor(list).findViewById<ViewGroup>(R.id.listRows)
                assertEquals(title, rows.getChildAt(0).findViewById<TextView>(R.id.widgetRowTitle).text.toString())
            }

            refreshBoth()
            assertFirstVisible(first.title)
            now = first.startsAtEpochMillis + 1L
            refreshBoth()
            assertFirstVisible(second.title)
        } finally {
            SchoolTime.resetNowProviderForTest()
            repository.deleteExam(first.id)
            repository.deleteExam(second.id)
        }
    }

    private fun hostUpdate(id: Int): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
}
