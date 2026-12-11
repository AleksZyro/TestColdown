package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSnapshotStoreTest {
    @Test
    fun importedExamsAreReplacedAndExamsAndCalendarEventsCanBeDeletedIndependently() = runBlocking {
        val data = ExamAndStudySnapshotTest.RecordingDataStore()
        val store = ExamSnapshotStore(data, Json)
        val manual = Exam(id = "manual", title = "Mathematik", startsAtEpochMillis = 300L)
        val oldImported = Exam(id = "ical:old", title = "Physik", startsAtEpochMillis = 400L)
        val newImported = oldImported.copy(id = "ical:new", startsAtEpochMillis = 200L)
        val study = SchoolEvent(id = "study", title = "Lernen", startsAtEpochMillis = 100L, endsAtEpochMillis = 150L)
        val otherEvent = study.copy(id = "other", title = "Treffen")

        store.addExam(manual, listOf(study))
        store.addCustomEvents(listOf(otherEvent))
        store.replaceIcalImportedExams(listOf(oldImported))
        store.replaceIcalImportedExams(listOf(newImported))
        assertEquals(listOf(newImported, manual), store.readSnapshot(data.data))
        assertEquals(2, store.readEventsSnapshot(data.data).size)

        val edited = manual.copy(title = "Algebra")
        assertTrue(store.updateManualExam(manual, edited))
        assertFalse(store.updateManualExam(manual, manual.copy(title = "Veralteter Stand")))
        assertEquals(listOf(newImported, edited), store.readSnapshot(data.data))

        store.deleteExam(manual.id)
        assertEquals(listOf(newImported), store.readSnapshot(data.data))
        val storedStudy = scopeStudySessions(manual.id, listOf(study)).single()
        assertTrue(storedStudy in store.readEventsSnapshot(data.data))
        store.deleteEvent(storedStudy.id)
        assertEquals(listOf(otherEvent), store.readEventsSnapshot(data.data))
    }
}
