package com.andrin.examcountdown.integration

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ManualExamEditIntegrationTest {
    private val repository = ExamRepository(
        appContext = ApplicationProvider.getApplicationContext(),
        preferencesDataStoreOverride = InMemoryPreferencesDataStore()
    )

    @Test
    fun manualEditKeepsIdAndLeavesImportedExamsAndStudySessionsAlone() = runBlocking {
        val original = Exam(id = "manual", title = "Mathe", startsAtEpochMillis = 1_000L)
        val imported = Exam(id = "ical:physics", title = "Physik", startsAtEpochMillis = 2_000L)
        val session = SchoolEvent(id = "study", title = "Lernen", startsAtEpochMillis = 500L, endsAtEpochMillis = 600L)
        repository.addExam(original)
        repository.replaceIcalImportedExams(listOf(imported))
        repository.addCustomEvents(listOf(session))

        val updated = original.copy(title = "Algebra", startsAtEpochMillis = 3_000L)
        assertTrue(repository.updateManualExam(original, updated))
        assertEquals(listOf(imported, updated), repository.readSnapshot())
        assertEquals(listOf(session), repository.readEventsSnapshot())
        assertTrue(repository.updateManualExam(updated, updated))
        assertFalse(repository.updateManualExam(original, original.copy(title = "Veraltet")))
        assertEquals(listOf(imported, updated), repository.readSnapshot())
    }

    @Test
    fun manualEditCannotOverwriteACalendarExamChangeIdOrResurrectDeletedExam() = runBlocking {
        val original = Exam(id = "manual", title = "Mathe", startsAtEpochMillis = 1_000L)
        val imported = Exam(id = "ical:physics", title = "Physik", startsAtEpochMillis = 2_000L)
        repository.addExam(original)
        repository.replaceIcalImportedExams(listOf(imported))

        assertFalse(repository.updateManualExam(imported, imported.copy(title = "Nicht erlaubt")))
        assertFalse(repository.updateManualExam(original, original.copy(id = "another")))
        repository.deleteExam(original.id)
        assertFalse(repository.updateManualExam(original, original.copy(title = "Gelöscht")))
        assertEquals(listOf(imported), repository.readSnapshot())
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val mutex = Mutex()
        private val state = MutableStateFlow<Preferences>(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            return mutex.withLock {
                val updated = transform(state.value)
                state.value = updated
                updated
            }
        }
    }

}
