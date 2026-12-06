package com.andrin.examcountdown.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

private const val JSON_BACKUP_MIME = "application/json"
private const val ENCRYPTED_BACKUP_MIME = "application/octet-stream"

internal fun backupImportMimeTypes(): Array<String> =
    arrayOf(JSON_BACKUP_MIME, "text/plain", ENCRYPTED_BACKUP_MIME)

internal data class BackupDocumentRequest(val mode: BackupExportMode, val timestamp: Long)

internal class CreateBackupDocument : ActivityResultContract<BackupDocumentRequest, Uri?>() {
    override fun createIntent(context: Context, input: BackupDocumentRequest): Intent {
        val (mimeType, extension) = when (input.mode) {
            BackupExportMode.ENCRYPTED -> ENCRYPTED_BACKUP_MIME to "ecbkp"
            BackupExportMode.UNENCRYPTED -> JSON_BACKUP_MIME to "json"
        }
        return Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_TITLE, "examcountdown-backup-${input.timestamp}.$extension")
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}
