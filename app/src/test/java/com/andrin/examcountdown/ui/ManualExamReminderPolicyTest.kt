package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualExamReminderPolicyTest {
    private val now = 1_000_000L
    private val start = now + 600_000L

    @Test fun exactTimeAloneIsAllowed() {
        assertNull(manualExamReminderError(true, false, emptyList(), now + 60_000L, start, now))
    }

    @Test fun noTimeAndInvalidRelativeInputHaveDistinctMessages() {
        assertEquals("Wähle mindestens eine Erinnerungszeit.",
            manualExamReminderError(true, false, emptyList(), null, start, now))
        assertEquals("Gib eine gültige Vorlaufzeit in Minuten ein.",
            manualExamReminderError(true, true, emptyList(), now + 60_000L, start, now))
    }

    @Test fun exactTimeMustBeInTheFutureAndBeforeTheExam() {
        assertEquals("Erinnerungszeit liegt in der Vergangenheit",
            manualExamReminderError(true, false, emptyList(), now, start, now))
        assertEquals("Erinnerung muss vor Prüfungsbeginn liegen",
            manualExamReminderError(true, false, emptyList(), start, start, now))
    }

    @Test fun disabledAndValidRelativeOnlySettingsStaySupported() {
        assertNull(manualExamReminderError(false, true, emptyList(), now, start, now))
        assertNull(manualExamReminderError(true, true, listOf(5L), null, start, now))
    }
}
