package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.Exam
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IcalExamMergeTest {
    private suspend fun imported(uid: String, room: String? = null, time: String = "090000"): Exam {
        val raw = listOfNotNull(
            "BEGIN:VCALENDAR", "VERSION:2.0", "BEGIN:VEVENT", "UID:$uid@fixture.invalid",
            "SUMMARY:Mathematik: Prüfung", "DTSTART:20990102T${time}Z",
            room?.let { "LOCATION:$it" }, "END:VEVENT", "END:VCALENDAR"
        ).joinToString("\n")
        return IcalImporter().importFromRaw(raw).exams.single()
    }

    @Test
    fun fillsTheRoomAcrossFeedsWithoutChangingTheFirstExamsIdentity() = runBlocking {
        val original = imported("calendar-one").copy(reminderLeadTimesMinutes = listOf(30))
        val duplicate = imported("calendar-two", "B24")
        assertEquals(original.copy(location = "B24"), mergeIcalExams(listOf(original, duplicate)).single())
    }

    @Test
    fun matchingUidWithSameStartMayFillRoomButMovedCopyMustNot() = runBlocking {
        val original = imported("same")
        val duplicate = imported("same", "B24")
        val moved = imported("same", "C28", "130000")
        assertEquals(original.copy(location = "B24"), mergeIcalExams(listOf(original, moved, duplicate)).single())
        assertEquals(original, mergeIcalExams(listOf(original, moved)).single())
    }

    @Test
    fun contradictoryRoomsDoNotFillAnEmptyRoomOrReplaceAnExistingOne() = runBlocking {
        val empty = imported("primary")
        val a = imported("copy-a", "B24")
        val b = imported("copy-b", "C28")
        assertNull(mergeIcalExams(listOf(empty, a, b)).single().location)
        assertEquals(a, mergeIcalExams(listOf(a, b, empty)).single())
        val sameRoom = imported("copy-normalized", "b24")
        assertEquals(empty.copy(location = "B24"), mergeIcalExams(listOf(empty, a, sameRoom)).single())
    }

    @Test
    fun sameExamLabelAtDifferentTimesKeepsBothExamsInTimeOrder() = runBlocking {
        val first = imported("calendar-one", "B24", "083000")
        val second = imported("calendar-two", "C28", "093000")
        assertEquals(listOf(first, second), mergeIcalExams(listOf(second, first)))
    }
}
