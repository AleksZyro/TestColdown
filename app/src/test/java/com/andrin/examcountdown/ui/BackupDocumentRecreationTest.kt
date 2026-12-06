package com.andrin.examcountdown.ui

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupDocumentRecreationTest {
    @Test fun anOpenFilePickerKeepsItsBackupWhenTheOwnerActivityIsRecreated() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val destination = Uri.parse("content://test.fixture/backup.ecbkp")
        val written = ByteArrayOutputStream()
        val resolver = activity.get().applicationContext.contentResolver
        shadowOf(resolver).registerOutputStream(destination, written)
        try {
            val before = ViewModelProvider(activity.get())[BackupDocumentViewModel::class.java]
            val request = BackupDocumentRequest(BackupExportMode.ENCRYPTED, 123)
            assertTrue(before.backupDocument.start())
            before.backupDocument.ready(request, "fixture bytes")
            assertTrue(before.backupDocument.claim(request))

            activity.recreate()

            val after = ViewModelProvider(activity.get())[BackupDocumentViewModel::class.java]
            assertSame(before, after)
            assertNull(after.backupDocument.request.value)
            after.finishBackupDocument(destination)
            waitForSavedDestination(after)
            assertEquals("fixture bytes", written.toString(Charsets.UTF_8.name()))
            assertEquals("Backup exportiert.", after.backupDocument.notice.value)
        } finally {
            activity.pause().stop().destroy()
        }
    }

    private fun waitForSavedDestination(viewModel: BackupDocumentViewModel) {
        val timeout = System.nanoTime() + 5_000_000_000L
        while (viewModel.backupDocument.notice.value == null && System.nanoTime() < timeout) {
            shadowOf(Looper.getMainLooper()).idle()
            if (viewModel.backupDocument.notice.value == null) Thread.sleep(10)
        }
    }
}
