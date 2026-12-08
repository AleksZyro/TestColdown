package com.andrin.examcountdown.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupDocumentContractTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val contract = CreateBackupDocument()

    @Test
    fun encryptedBackupUsesItsOwnExtensionInsteadOfAskingForJson() {
        val intent = contract.createIntent(context, BackupDocumentRequest(BackupExportMode.ENCRYPTED, 123))
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
        assertEquals("application/octet-stream", intent.type)
        assertEquals("examcountdown-backup-123.ecbkp", intent.getStringExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun unencryptedBackupStillAsksForAJsonDocument() {
        val intent = contract.createIntent(context, BackupDocumentRequest(BackupExportMode.UNENCRYPTED, 123))
        assertEquals("application/json", intent.type)
        assertEquals("examcountdown-backup-123.json", intent.getStringExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun importPickerStillOffersLegacyFilesAlongsideNewEncryptedArchives() {
        val intent = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            .createIntent(context, backupImportMimeTypes())
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.action)
        assertEquals(
            setOf("application/json", "text/plain", "application/octet-stream"),
            intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toSet()
        )
    }

    @Test
    fun cancelledPickerDoesNotReturnAnOutputDestination() {
        val uri = Uri.parse("content://fixture.invalid/output")
        assertNull(contract.parseResult(Activity.RESULT_CANCELED, Intent().setData(uri)))
        assertEquals(uri, contract.parseResult(Activity.RESULT_OK, Intent().setData(uri)))
    }
}
