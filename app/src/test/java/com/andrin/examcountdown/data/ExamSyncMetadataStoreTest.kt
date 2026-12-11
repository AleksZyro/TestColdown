package com.andrin.examcountdown.data

import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExamSyncMetadataStoreTest {
    @Test
    fun successClearsTheErrorAndLaterFailureKeepsTheLastSuccessfulSync() = runBlocking {
        val data = ExamAndStudySnapshotTest.RecordingDataStore()
        val store = ExamSyncMetadataStore()
        store.markSyncError(data, " Zeitüberschreitung ")
        assertEquals("Zeitüberschreitung", store.syncStatusFlow(data.data).first().lastSyncError)

        store.markSyncSuccess(data, " Aktualisiert ")
        val success = store.syncStatusFlow(data.data).first()
        assertNotNull(success.lastSyncAtMillis)
        assertEquals("Aktualisiert", success.lastSyncSummary)
        assertNull(success.lastSyncError)

        store.markSyncError(data, "Offline")
        assertEquals(success.copy(lastSyncError = "Offline"), store.syncStatusFlow(data.data).first())
    }

    @Test
    fun roundTripsMetadataAndClearsOldValues() = runBlocking {
        val data = ExamAndStudySnapshotTest.RecordingDataStore()
        val store = ExamSyncMetadataStore()
        val diagnostics = SyncDiagnostics(
            lastAttemptAtMillis = 1_000L, lastDurationMillis = 10L, lastHttpStatusCode = 304,
            lastDeltaNotModified = true, importedExams = 2, lastErrorReason = "Temporär"
        )
        store.saveIcalSyncCacheHeaders(data, IcalSyncCacheHeaders(" tag ", " date ", false))
        assertEquals(IcalSyncCacheHeaders("tag", "date", false), store.readIcalSyncCacheHeaders(data.data))
        store.saveSyncDiagnostics(data, diagnostics)
        assertEquals(diagnostics, store.syncDiagnosticsFlow(data.data).first())

        store.saveIcalSyncCacheHeaders(data, IcalSyncCacheHeaders(" ", null))
        assertEquals(IcalSyncCacheHeaders(), store.readIcalSyncCacheHeaders(data.data))
        data.edit(store::clearSyncMetadata)
        assertEquals(SyncDiagnostics(), store.syncDiagnosticsFlow(data.data).first())
        assertEquals(SyncStatus(), store.syncStatusFlow(data.data).first())
    }
}
