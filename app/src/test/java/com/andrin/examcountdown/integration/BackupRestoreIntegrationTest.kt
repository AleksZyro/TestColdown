package com.andrin.examcountdown.integration

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.data.AppBackup
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.model.Exam
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupRestoreIntegrationTest {
    @Test
    fun openingAndDiscardingAPreviewCannotChangeTheStore() = runBlocking {
        val store = TestPreferences()
        val repository = ExamRepository(ApplicationProvider.getApplicationContext(), store)
        val original = Exam(id = "before", title = "Vorhanden", startsAtEpochMillis = 1_000L)
        val incoming = Exam(id = "after", title = "Aus Sicherung", startsAtEpochMillis = 2_000L)
        repository.addExam(original)
        val writes = store.writes
        val raw = Json.encodeToString(AppBackup(exams = listOf(incoming, incoming)))

        // Inspect a valid backup without applying it.
        val prepared = repository.prepareBackupRestore(raw)
        assertEquals(listOf(incoming), prepared.exams)
        assertEquals(writes, store.writes)
        assertEquals(listOf(original), repository.readSnapshot())

        // Only the confirmation path applies the same prepared data.
        repository.restoreBackup(prepared)
        assertEquals(writes + 1, store.writes)
        assertEquals(prepared.exams, repository.readSnapshot())
    }

    @Test
    fun unrelatedJsonIsRejectedBeforeChangingTheStoredSnapshot() = runBlocking {
        val store = TestPreferences()
        val repository = ExamRepository(ApplicationProvider.getApplicationContext(), store)
        val initial = Exam(id = "synthetic-original", title = "Unveränderte Prüfung", startsAtEpochMillis = 1793000000000)
        repository.addExam(initial)
        val originalWrites = store.writes

        for (raw in listOf("{}", """{"title":"Falsche Datei"}""", """{"schemaVersion":10}""")) {
            val result = runCatching { repository.importBackupJson(raw) }
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertEquals(originalWrites, store.writes)
            assertEquals(listOf(initial), repository.readSnapshot())
        }
    }

    @Test
    fun overLimitBackupDoesNotReplaceTheExistingExamsPartially() = runBlocking {
        val store = TestPreferences()
        val repository = ExamRepository(ApplicationProvider.getApplicationContext(), store)
        val original = Exam(id = "synthetic-original", title = "Unverändert", startsAtEpochMillis = 1793000000000L)
        repository.addExam(original)
        val writes = store.writes
        val tooMany = List(5_001) { index -> original.copy(id = "synthetic-$index", title = "Test") }
        val raw = Json.encodeToString(AppBackup(exams = tooMany))

        val result = runCatching { repository.importBackupJson(raw) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(writes, store.writes)
        assertEquals(listOf(original), repository.readSnapshot())
    }

    @Test
    fun restoringABackupKeepsReleaseNotesAlreadyViewedOnThisInstallation() = runBlocking {
        val store = TestPreferences()
        val repository = ExamRepository(ApplicationProvider.getApplicationContext(), store)
        repository.setLastSeenVersion("fixture-version")
        val previous = Exam(id = "previous", title = "Vorhanden", startsAtEpochMillis = 1_000L)
        val restored = Exam(id = "restored", title = "Aus Sicherung", startsAtEpochMillis = 2_000L)
        repository.addExam(previous)

        val prepared = repository.prepareBackupRestore(Json.encodeToString(AppBackup(exams = listOf(restored))))
        repository.restoreBackup(prepared)

        assertEquals("fixture-version", repository.lastSeenVersionFlow.first())
        assertEquals(listOf(restored), repository.readSnapshot())
    }

    private class TestPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow<Preferences>(emptyPreferences())
        var writes = 0
            private set

        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(state.value).also {
                state.value = it
                writes++
            }
    }
}
