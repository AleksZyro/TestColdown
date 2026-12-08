package com.andrin.examcountdown.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andrin.examcountdown.data.BackupCrypto
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.data.writeDocumentText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keep one user-initiated export in memory until its document picker returns. */
internal class BackupDocumentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository by lazy { ExamRepository(application.applicationContext) }

    internal val backupDocument = BackupDocumentHandoff()

    internal fun prepareBackupDocument(mode: BackupExportMode, password: String) {
        if (!backupDocument.start()) return
        viewModelScope.launch {
            try {
                val json = repository.exportBackupJson()
                val payload = if (mode == BackupExportMode.ENCRYPTED) {
                    withContext(Dispatchers.Default) { BackupCrypto.encrypt(json, password) }
                } else {
                    json
                }
                backupDocument.ready(BackupDocumentRequest(mode, System.currentTimeMillis()), payload)
            } catch (cancelled: CancellationException) {
                backupDocument.finish()
                throw cancelled
            } catch (error: Exception) {
                backupDocumentFailed(error)
            }
        }
    }

    internal fun finishBackupDocument(uri: Uri?) {
        val payload = backupDocument.picked(cancelled = uri == null) ?: return
        if (uri == null) return
        viewModelScope.launch {
            try {
                val resolver = getApplication<Application>().contentResolver
                writeDocumentText({ resolver.openOutputStream(uri) }, payload)
                backupDocument.finish("Backup exportiert.")
            } catch (cancelled: CancellationException) {
                backupDocument.finish()
                throw cancelled
            } catch (error: Exception) {
                backupDocumentFailed(error)
            }
        }
    }

    internal fun backupDocumentFailed(error: Exception) {
        val detail = error.message?.takeIf { it.isNotBlank() } ?: "Unbekannter Fehler"
        backupDocument.finish("Backup fehlgeschlagen: $detail")
    }
}
