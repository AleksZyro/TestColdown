package com.andrin.examcountdown.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamAndStudySnapshotTest {
    @Test
    fun oneCommitContainsTheExamAndStudySessionsWhileKeepingExistingData() = runBlocking {
        val preferences = RecordingDataStore()
        val store = ExamSnapshotStore(preferences, Json)
        val existingExam = Exam(id = "ical:existing", title = "Importiert", startsAtEpochMillis = 20_000L)
        val manualEvent = session("manual-existing", 10_000L)
        store.addExam(existingExam)
        store.addCustomEvents(listOf(manualEvent))
        preferences.writes.clear()

        val newExam = Exam(id = "new", title = "Mathematik", startsAtEpochMillis = 100_000L)
        val planned = listOf(session("study-2", 70_000L), session("study-1", 40_000L))
        store.addExam(newExam, planned)

        assertEquals(1, preferences.writes.size)
        assertTrue(preferences.writes.single()[stringPreferencesKey("exams_json")]!!.contains("new"))
        val scoped = scopeStudySessions(newExam.id, planned)
        assertTrue(preferences.writes.single()[stringPreferencesKey("events_json")]!!.contains(scoped[1].id))
        assertEquals(listOf(existingExam, newExam), store.readSnapshot(preferences.data))
        assertEquals(listOf(manualEvent, scoped[1], scoped[0]), store.readEventsSnapshot(preferences.data))
    }

    @Test
    fun failedWriteDoesNotLeaveAnExamOrAnyStudySessions() = runBlocking {
        val preferences = RecordingDataStore()
        val store = ExamSnapshotStore(preferences, Json)
        val initial = session("existing", 10_000L)
        store.addCustomEvents(listOf(initial))
        val before = preferences.data.value
        preferences.failWrites = true

        val result = runCatching {
            store.addExam(
                Exam(id = "new", title = "Mathematik", startsAtEpochMillis = 100_000L),
                listOf(session("study", 40_000L))
            )
        }

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(before, preferences.data.value)
        assertTrue(store.readSnapshot(preferences.data).isEmpty())
        assertEquals(listOf(initial), store.readEventsSnapshot(preferences.data))
    }

    @Test
    fun repeatingAPreviouslySavedPlanDoesNotDuplicateOrOverwriteIt() = runBlocking {
        val preferences = RecordingDataStore()
        val store = ExamSnapshotStore(preferences, Json)
        val exam = Exam(id = "exam-a", title = "Mathematik", startsAtEpochMillis = 100_000L)
        val original = session("temporary-1", 40_000L)
        store.addExam(exam, listOf(original))
        val stored = store.readEventsSnapshot(preferences.data).single()
        store.updateEvent(stored.copy(description = "Eigene Notiz"))

        val repeat = original.copy(id = "temporary-2", title = "Neuer Titel")
        assertEquals(0, store.addStudySessions(exam.id, listOf(repeat, repeat)))
        assertEquals(listOf(stored.copy(description = "Eigene Notiz")), store.readEventsSnapshot(preferences.data))

        assertEquals(1, store.addStudySessions("exam-b", listOf(repeat)))
        assertEquals(2, store.readEventsSnapshot(preferences.data).size)
    }

    @Test
    fun savingWithoutAPlanDoesNotCreateAnEventsRecord() = runBlocking {
        val preferences = RecordingDataStore()
        val store = ExamSnapshotStore(preferences, Json)
        store.addExam(Exam(id = "new", title = "Mathematik", startsAtEpochMillis = 100_000L))
        assertFalse(preferences.writes.single().contains(stringPreferencesKey("events_json")))
    }

    private fun session(id: String, start: Long) = SchoolEvent(
        id = id, title = "Lernen", type = SchoolEventType.INFO, startsAtEpochMillis = start,
        endsAtEpochMillis = start + 1_000L, source = "manual"
    )

    internal class RecordingDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        val writes = mutableListOf<Preferences>()
        var failWrites = false

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            val next = transform(data.value)
            if (failWrites) throw IOException("Synthetic write failure")
            writes += next
            data.value = next
            return next
        }
    }
}
