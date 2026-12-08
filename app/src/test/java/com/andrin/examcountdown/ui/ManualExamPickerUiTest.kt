package com.andrin.examcountdown.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Looper
import android.widget.TextView
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class ManualExamPickerUiTest {
    @Test fun springGapDoesNotSaveAShiftedTimeAndExplainsWhy() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        val now = Instant.parse("2027-03-27T09:00:00Z").toEpochMilli()
        var selected: Long? = null
        try {
            openDateTimePicker(activity, now) { selected = it }
            val date = ShadowDialog.getLatestDialog() as DatePickerDialog
            date.updateDate(2027, 2, 28)
            date.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()

            val time = ShadowDialog.getLatestDialog() as TimePickerDialog
            time.updateTime(2, 30)
            time.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()

            assertNull(selected)
            assertEquals(
                "Diese Uhrzeit gibt es in Zürich wegen der Zeitumstellung nicht. Wähle eine andere Uhrzeit.",
                (ShadowDialog.getLatestDialog() as AlertDialog).findViewById<TextView>(android.R.id.message)?.text?.toString()
            )
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
