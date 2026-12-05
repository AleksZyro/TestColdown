package com.andrin.examcountdown.ui

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.reminder.selectReminderExam
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualExamEditsTest {
    private val original = Exam(
        id = "manual", title = "Mathe", subject = "Mathematik", location = "B24",
        startsAtEpochMillis = 2_000_000L, reminderAtEpochMillis = 1_000_000L,
        reminderMinutesBefore = 5L, reminderLeadTimesMinutes = listOf(30L)
    )

    @Test fun pickerUsesSwissSchoolTimeAcrossMidnight() {
        val visible = manualExamPickerDateTime(Instant.parse("2026-12-08T23:30:00Z").toEpochMilli())
        assertEquals(9, visible.dayOfMonth)
        assertEquals(0, visible.hour)
        assertEquals(Instant.parse("2026-12-09T08:15:00Z").toEpochMilli(),
            manualExamPickerSelection(visible, 2026, 12, 9, 9, 15))
    }

    @Test fun confirmingTheRepeatedAutumnHourPreservesTheOriginalOccurrence() {
        for (utc in listOf("2026-10-25T00:30:00Z", "2026-10-25T01:30:00Z")) {
            val epoch = Instant.parse(utc).toEpochMilli()
            val visible = manualExamPickerDateTime(epoch)
            assertEquals(2, visible.hour)
            assertEquals(epoch, manualExamPickerSelection(visible, 2026, 10, 25, 2, 30))
        }
    }

    @Test fun missingSpringHourIsRejectedInsteadOfMovingTheReminder() {
        val initial = manualExamPickerDateTime(Instant.parse("2027-03-27T09:00:00Z").toEpochMilli())
        assertNull(manualExamPickerSelection(initial, 2027, 3, 28, 2, 30))
        assertEquals(Instant.parse("2027-03-28T00:59:00Z").toEpochMilli(),
            manualExamPickerSelection(initial, 2027, 3, 28, 1, 59))
        assertEquals(Instant.parse("2027-03-28T01:00:00Z").toEpochMilli(),
            manualExamPickerSelection(initial, 2027, 3, 28, 3, 0))
    }

    @Test fun metadataEditPreservesIdAndExistingReminderRepresentation() {
        val updated = editedManualExam(
            original, " Mathematik ", " Algebra ", " B28 ", 2_000_000L, 1_000_000L, listOf(5L, 30L)
        )
        assertEquals(original.copy(title = "Algebra", location = "B28"), updated)
        assertEquals(updated, selectReminderExam(listOf(updated), original.id, 2_000_000L, 1_100_000L))
    }

    @Test fun scheduleChangeDoesNotLeaveLegacyReminderActive() {
        val updated = editedManualExam(
            original, " ", "Algebra", null, 3_000_000L, null, listOf(10L, 7L, 7L)
        )
        assertEquals(original.copy(
            title = "Algebra", subject = null, location = null, startsAtEpochMillis = 3_000_000L,
            reminderAtEpochMillis = null, reminderMinutesBefore = null, reminderLeadTimesMinutes = listOf(7L, 10L)
        ), updated)
        assertNull(selectReminderExam(listOf(updated), original.id, 2_000_000L, 1_100_000L))
    }

    @Test fun disablingRemindersClearsBothStoredFormats() {
        val updated = editedManualExam(original, null, "Algebra", null, 2_000_000L, null, emptyList())
        assertNull(updated.reminderAtEpochMillis)
        assertNull(updated.reminderMinutesBefore)
        assertEquals(emptyList<Long>(), updated.reminderLeadTimesMinutes)
        assertNull(selectReminderExam(listOf(updated), original.id, 2_000_000L, 1_100_000L))
    }

    @Test fun anUnchangedExactTimeDoesNotBlockEditingAfterItHasElapsed() {
        assertNull(manualExamReminderError(
            true, false, emptyList(), 1_000_000L, 2_000_000L, 1_100_000L, permitRetainedElapsedExact = true
        ))
        assertEquals("Erinnerung muss vor Prüfungsbeginn liegen", manualExamReminderError(
            true, false, emptyList(), 1_000_000L, 900_000L, 1_100_000L, permitRetainedElapsedExact = true
        ))
    }
}
