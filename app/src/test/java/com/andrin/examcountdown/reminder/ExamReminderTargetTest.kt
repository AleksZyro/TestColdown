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
        startsAtEpochMillis = 10_000L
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

    @Test fun deletionUsesTheExistingSnoozeWorkName() {
        assertEquals("exam-reminder-snooze-exam-1", snoozeWorkName(exam.id))
    }
}
