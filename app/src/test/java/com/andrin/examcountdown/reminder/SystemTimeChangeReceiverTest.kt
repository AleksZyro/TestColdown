package com.andrin.examcountdown.reminder

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemTimeChangeReceiverTest {
    private val receiver = SystemTimeChangeReceiver()

    @Test
    fun timezone_and_clock_changes_request_a_replan() {
        assertTrue(receiver.shouldReschedule(Intent.ACTION_TIMEZONE_CHANGED))
        assertTrue(receiver.shouldReschedule(Intent.ACTION_TIME_CHANGED))
    }

    @Test
    fun unrelated_broadcasts_are_ignored() {
        assertFalse(receiver.shouldReschedule(Intent.ACTION_BOOT_COMPLETED))
        assertFalse(receiver.shouldReschedule(null))
    }
}
