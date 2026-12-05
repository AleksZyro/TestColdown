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
