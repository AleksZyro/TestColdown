package com.andrin.examcountdown.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.DialogInterface
import android.os.Looper
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Instant
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class ExamDateTimePickerTest {
    @Test
    fun pickerShowsAndSavesZurichFieldsOnALosAngelesDevice() {
        withDeviceTimeZone("America/Los_Angeles") {
            val initial = Instant.parse("2026-12-08T07:15:00Z").toEpochMilli()
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            try {
                var chosen: Long? = null
                openDateTimePicker(controller.get(), initial) { chosen = it }
                val date = ShadowDialog.getLatestDialog() as DatePickerDialog
                assertEquals(8, date.datePicker.dayOfMonth)
                accept(date)
                val time = ShadowDialog.getLatestDialog() as TimePickerDialog
                time.updateTime(9, 5)
                accept(time)
                assertEquals(Instant.parse("2026-12-08T08:05:00Z").toEpochMilli(), chosen)
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }

    @Test
    fun springGapIsExplainedWithoutChangingTheExistingValue() {
        withDeviceTimeZone("UTC") {
            val initial = Instant.parse("2026-03-29T07:15:00Z").toEpochMilli()
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            try {
                var chosen: Long? = null
                openDateTimePicker(controller.get(), initial) { chosen = it }
                accept(ShadowDialog.getLatestDialog() as DatePickerDialog)
                val time = ShadowDialog.getLatestDialog() as TimePickerDialog
                time.updateTime(2, 15)
                accept(time)
                assertNull(chosen)
                val error = ShadowDialog.getLatestDialog() as AlertDialog
                assertEquals(
                    "Diese Uhrzeit gibt es in Zürich wegen der Zeitumstellung nicht. Wähle eine andere Uhrzeit.",
                    error.findViewById<TextView>(android.R.id.message)?.text?.toString()
                )
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }

    @Test
    fun autumnOverlapKeepsTheOffsetOfTheExistingValue() {
        withDeviceTimeZone("UTC") {
            val initial = Instant.parse("2026-10-25T01:20:00Z").toEpochMilli()
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            try {
                var chosen: Long? = null
                openDateTimePicker(controller.get(), initial) { chosen = it }
                accept(ShadowDialog.getLatestDialog() as DatePickerDialog)
                val time = ShadowDialog.getLatestDialog() as TimePickerDialog
                time.updateTime(2, 40)
                accept(time)
                assertEquals(Instant.parse("2026-10-25T01:40:00Z").toEpochMilli(), chosen)
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }

    private fun accept(dialog: AlertDialog) {
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun withDeviceTimeZone(zone: String, test: () -> Unit) {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            test()
        } finally {
            TimeZone.setDefault(before)
        }
    }
}
