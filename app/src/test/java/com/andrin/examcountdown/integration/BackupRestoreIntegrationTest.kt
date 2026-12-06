package com.andrin.examcountdown.integration

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.andrin.examcountdown.data.AppBackup
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.data.SecureIcalUrlStore
import com.andrin.examcountdown.model.Exam
import java.util.UUID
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

    @Test
    fun oldBackupCannotReplaceTwoExistingCalendarConnections() = runBlocking {
        val repository = repositoryWithTestCalendar(TestPreferences())
        val existing = listOf(
            "https://calendar.example.invalid/fixture-a.ics",
            "https://calendar.example.invalid/fixture-b.ics"
        )
        repository.saveIcalUrls(existing)
        val exported = repository.exportBackupJson()
        assertTrue(existing.none { it in exported })
        val incoming = Exam(id = "restored", title = "Aus Sicherung", startsAtEpochMillis = 2_000L)
        repository.importBackupJson(Json.encodeToString(AppBackup(
            exams = listOf(incoming),
            iCalUrl = "https://calendar.example.invalid/older.ics"
        )))

        assertEquals(existing, repository.readIcalUrls())
        assertEquals(listOf(incoming), repository.readSnapshot())
    }

    @Test
    fun localLegacyCalendarIsMigratedInsteadOfAdoptingTheBackupsCalendar() = runBlocking {
        val store = TestPreferences()
        val retained = "https://calendar.example.invalid/local-legacy.ics"
        val legacyKey = stringPreferencesKey("ical_url")
        store.updateData { mutablePreferencesOf(legacyKey to retained) }
        val repository = repositoryWithTestCalendar(store)
        val raw = Json.encodeToString(AppBackup(
            exams = emptyList(),
            iCalUrl = "https://calendar.example.invalid/other-legacy.ics"
        ))

        repository.importBackupJson(raw)

        assertEquals(listOf(retained), repository.readIcalUrls())
        assertEquals(null, store.data.first()[legacyKey])
    }

    @Test
    fun aLegacyBackupStillConnectsItsCalendarOnAnUnconfiguredInstallation() = runBlocking {
        val repository = repositoryWithTestCalendar(TestPreferences())
        val legacy = "https://calendar.example.invalid/first-legacy.ics"
        repository.importBackupJson(Json.encodeToString(AppBackup(exams = emptyList(), iCalUrl = legacy)))

        assertEquals(listOf(legacy), repository.readIcalUrls())
    }

    private fun repositoryWithTestCalendar(store: TestPreferences): ExamRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fixture = context.getSharedPreferences("backup-calendar-fixture-${UUID.randomUUID()}", Context.MODE_PRIVATE)
        return ExamRepository(context, store, SecureIcalUrlStore(securePreferencesOverride = fixture))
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
