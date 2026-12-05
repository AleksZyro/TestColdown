package com.andrin.examcountdown.reminder

import com.andrin.examcountdown.model.Exam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExamReminderTargetTest {
    private val exam = Exam(
        id = "exam-1",
        title = "Mathematik",
        location = "B24",
        startsAtEpochMillis = 10_000L,
        reminderLeadTimesMinutes = listOf(30L)
    )

    @Test fun deletedExamIsIgnored() {
        val anotherExamAtSameTime = exam.copy(id = "exam-2")
        assertNull(selectReminderExam(listOf(anotherExamAtSameTime), exam.id, 10_000L, 9_000L))
    }

    @Test fun snoozeWithOldStartIsIgnoredAfterRescheduling() {
        val moved = exam.copy(startsAtEpochMillis = 12_000L)
        assertNull(selectReminderExam(listOf(moved), exam.id, 10_000L, 9_000L))
    }

    @Test fun delayedWorkDoesNotNotifyAfterExamHasStarted() {
        assertNull(selectReminderExam(listOf(exam), exam.id, 10_000L, 10_000L))
    }

    @Test fun sameExamAndStartUseTheCurrentTitleAndRoom() {
        val updated = exam.copy(title = "Lineare Algebra", location = "B27")
        assertEquals(updated, selectReminderExam(listOf(updated), exam.id, 10_000L, 9_000L))
    }

    @Test fun sameIdAndStartWithRemindersDisabledIsSkipped() {
        val disabled = exam.copy(reminderLeadTimesMinutes = emptyList())
        assertNull(selectReminderExam(listOf(disabled), exam.id, 10_000L, 9_000L))
    }

    @Test fun restoreInvalidatesRemovedMovedAndDisabledReminderTargets() {
        val removed = exam.copy(id = "removed")
        val moved = exam.copy(id = "moved")
        val disabled = exam.copy(id = "disabled")
        val changedTime = exam.copy(id = "changed-time", reminderAtEpochMillis = 7_000L)
        val retained = exam.copy(id = "retained")
        val restored = listOf(
            moved.copy(startsAtEpochMillis = 12_000L),
            disabled.copy(reminderLeadTimesMinutes = listOf(-1L, 0L)),
            changedTime.copy(reminderAtEpochMillis = 8_000L),
            retained.copy(title = "Physik", reminderLeadTimesMinutes = listOf(30L, 0L))
        )
        assertEquals(
            listOf("removed", "moved", "disabled", "changed-time"),
            reminderIdsInvalidatedByRestore(listOf(removed, moved, disabled, changedTime, retained), restored)
        )
    }

    @Test fun equivalentLegacyAndModernReminderSchedulesDoNotInvalidateSnoozes() {
        val legacy = exam.copy(reminderMinutesBefore = 30L, reminderLeadTimesMinutes = emptyList())
        assertEquals(emptyList<String>(), reminderIdsInvalidatedByRestore(listOf(legacy), listOf(exam)))
    }

    @Test fun exactReminderAloneStillAllowsSnoozeBeforeExam() {
        val exactOnly = exam.copy(reminderAtEpochMillis = 8_000L, reminderLeadTimesMinutes = emptyList())
        assertEquals(exactOnly, selectReminderExam(listOf(exactOnly), exam.id, 10_000L, 9_000L))
    }

    @Test fun deletionUsesTheExistingSnoozeWorkName() {
        assertEquals("exam-reminder-snooze-exam-1", snoozeWorkName(exam.id))
    }
}
