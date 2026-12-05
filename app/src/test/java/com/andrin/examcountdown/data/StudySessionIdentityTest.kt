package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.SchoolEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudySessionIdentityTest {
    private val generated = SchoolEvent(
        id = "manual-study:seed-a:0", title = "Lernen: Prüfung",
        startsAtEpochMillis = 1_000L, endsAtEpochMillis = 6_000L, source = "manual"
    )

    @Test
    fun changingTheTemporaryIdOrTitleDoesNotDuplicateTheSameExamSlot() {
        val original = scopeStudySessions("exam-a", listOf(generated)).single()
        val regenerated = generated.copy(id = "manual-study:seed-b:4", title = "Lernen: Neuer Titel")
        val merged = scopeStudySessions("exam-a", listOf(generated, regenerated)).single()
        assertEquals(original, merged)
        assertEquals(original.id, scopeStudySessions("exam-a", listOf(regenerated)).single().id)
        assertTrue(merged.id.startsWith("manual-study:exam:"))
    }

    @Test
    fun previewCountsOnlyMissingSlotsForTheRequestedExam() {
        val later = generated.copy(startsAtEpochMillis = 20_000L, endsAtEpochMillis = 25_000L)
        val planned = listOf(generated, later)
        val existing = scopeStudySessions("exam-a", listOf(generated))
        assertEquals(1, previewStudyCalendar("exam-a", planned, existing).newCount)
        assertEquals(2, previewStudyCalendar("exam-b", planned, existing).newCount)
        assertEquals(0, previewStudyCalendar("exam-a", listOf(generated), existing).newCount)
    }

    @Test
    fun legacyWarningOnlyAppliesToMatchingNewSlotsWithoutGuessingTheExam() {
        val legacy = generated.copy(id = "manual-study:1788264000000:0", description = "Eigene Notiz")
        val userEvent = generated.copy(id = "manual-other")
        val anotherTime = legacy.copy(endsAtEpochMillis = generated.endsAtEpochMillis + 1_000L)
        val calendar = listOf(legacy, userEvent, anotherTime)
        assertEquals(StudyCalendarPreview(1, 1), previewStudyCalendar("exam-a", listOf(generated), calendar))
        assertEquals(StudyCalendarPreview(1, 1), previewStudyCalendar("exam-b", listOf(generated), calendar))
        assertEquals(StudyCalendarPreview(1, 0), previewStudyCalendar("exam-a", listOf(generated), listOf(userEvent, anotherTime)))
        val withSaved = calendar + scopeStudySessions("exam-a", listOf(generated))
        assertEquals(StudyCalendarPreview(0, 0), previewStudyCalendar("exam-a", listOf(generated), withSaved))
        assertEquals("Eigene Notiz", calendar.first().description)
    }

    @Test
    fun aDifferentExamOrTimeSlotRemainsADifferentEvent() {
        val original = scopeStudySessions("exam-a", listOf(generated)).single()
        val otherExam = scopeStudySessions("exam-b", listOf(generated)).single()
        val longer = generated.copy(endsAtEpochMillis = 7_000L)
        val otherLength = scopeStudySessions("exam-a", listOf(longer)).single()
        assertNotEquals(original.id, otherExam.id)
        assertNotEquals(original.id, otherLength.id)
        assertEquals(longer.copy(id = otherLength.id), otherLength)
    }
}
