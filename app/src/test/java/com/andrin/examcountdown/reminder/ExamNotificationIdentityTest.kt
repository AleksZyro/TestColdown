package com.andrin.examcountdown.reminder

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.NotificationChannel
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.worker.ExamReminderWorker
import com.andrin.examcountdown.worker.ReminderPostResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ExamNotificationIdentityTest {
    private val first = "fixture-Aa"
    private val second = "fixture-BB"
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager get() = app.getSystemService(NotificationManager::class.java)

    @Before
    fun notificationPermission() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.cancelAll()
        assertEquals(first.hashCode(), second.hashCode())
    }

    @Test
    fun notificationsForDifferentExamsCanCoexistEvenWhenTheirHashesCollide() {
        show(first, "Erste")
        show(second, "Zweite")
        assertEquals(setOf("Erste", "Zweite"), titles())
        show(first, "Erste aktualisiert")
        assertEquals(setOf("Erste aktualisiert", "Zweite"), titles())
    }

    @Test
    fun snoozingEachNotificationStillTargetsThatNotificationExam() {
        show(first, "Erste")
        val firstAction = manager.activeNotifications.single().notification.actions.first().actionIntent
        show(second, "Zweite")
        val secondAction = manager.activeNotifications.single {
            it.notification.extras.getString(Notification.EXTRA_TITLE) == "Zweite"
        }.notification.actions.first().actionIntent

        assertNotEquals(firstAction, secondAction)
        val firstIntent = shadowOf(firstAction).savedIntent
        assertEquals(first, firstIntent.getStringExtra(ExamReminderWorker.KEY_EXAM_ID))
        assertFalse(firstIntent.hasExtra("title"))
        assertFalse(firstIntent.hasExtra("location"))
        assertEquals(second, shadowOf(secondAction).savedIntent.getStringExtra(ExamReminderWorker.KEY_EXAM_ID))
    }

    @Test
    fun dismissingAnExamKeepsTheOtherTaggedReminderAndClearsItsLegacyEntry() {
        show(first, "Erste")
        show(second, "Zweite")
        val legacy = Notification.Builder(app, ExamNotificationManager.CHANNEL_ID)
            .setContentTitle("Alte Erinnerung")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        manager.notify(first.hashCode(), legacy)

        ExamNotificationManager.dismissReminder(app, first)

        assertEquals(setOf("Zweite"), titles())
    }

    @Test
    fun appDisabledIsNotReportedAsSubmittedEvenWithPermissionGranted() {
        shadowOf(manager).setNotificationsEnabled(false)
        try {
            assertEquals(ReminderPostResult.AppNotificationsDisabled, show(first, "Test"))
            assertEquals(emptySet<String?>(), titles())
        } finally {
            shadowOf(manager).setNotificationsEnabled(true)
        }
    }

    @Test
    fun disabledReminderChannelIsDistinguishedFromAppPermission() {
        manager.createNotificationChannel(NotificationChannel(
            ExamNotificationManager.CHANNEL_ID, "Prüfungserinnerungen",
            NotificationManager.IMPORTANCE_NONE
        ))
        assertEquals(ReminderPostResult.ReminderChannelDisabled, show(first, "Test"))
        assertEquals(emptySet<String?>(), titles())
    }

    @Test
    fun enabledNotificationsAreSubmitted() {
        assertEquals(ReminderPostResult.Submitted, show(first, "Test"))
        assertEquals(setOf("Test"), titles())
    }

    @Test
    fun privateReminderHasNoExamDetailsOrSnoozeActions() {
        val result = ExamReminderWorker.showImmediateNotification(
            context = app,
            examId = first,
            title = "Vertrauliche Prüfung",
            location = "Geheimer Raum",
            startsAtMillis = System.currentTimeMillis() + 90L * 60L * 1000L,
            reminderLabel = "Privater Hinweis",
            hideDetails = true
        )
        val notification = manager.activeNotifications.single().notification

        assertEquals(ReminderPostResult.Submitted, result)
        assertEquals("Prüfungserinnerung", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Öffne die App für Details.", notification.extras.getString(Notification.EXTRA_TEXT))
        assertFalse(notification.extras.containsKey(Notification.EXTRA_BIG_TEXT))
        assertEquals(0, notification.actions?.size ?: 0)
    }

    private fun show(id: String, title: String): ReminderPostResult =
        ExamReminderWorker.showImmediateNotification(
            context = app,
            examId = id,
            title = title,
            location = null,
            startsAtMillis = System.currentTimeMillis() + 90L * 60L * 1000L,
            reminderLabel = null
        )

    private fun titles(): Set<String?> = manager.activeNotifications.map {
        it.notification.extras.getString(Notification.EXTRA_TITLE)
    }.toSet()
}
