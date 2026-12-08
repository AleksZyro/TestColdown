package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupDocumentHandoffTest {
    private val request = BackupDocumentRequest(BackupExportMode.ENCRYPTED, 123)
    private val backup = "fictional backup bytes"

    @Test fun thePickerRequestIsDeliveredOnlyOnceAndWritingReservesTheExportSlot() {
        val handoff = BackupDocumentHandoff()
        assertTrue(handoff.start())
        assertFalse(handoff.start())
        handoff.ready(request, backup)
        assertEquals(request, handoff.request.value)
        assertFalse(handoff.claim(request.copy(timestamp = 456)))
        assertTrue(handoff.claim(request))
        assertFalse(handoff.claim(request))
        assertNull(handoff.request.value)
        assertEquals(backup, handoff.picked(cancelled = false))
        assertNull(handoff.picked(cancelled = false))
        assertFalse(handoff.start())
        handoff.finish("completed")
        assertEquals("completed", handoff.notice.value)
        handoff.clearNotice("older message")
        assertEquals("completed", handoff.notice.value)
        handoff.clearNotice("completed")
        assertNull(handoff.notice.value)
        assertTrue(handoff.start())
    }

    @Test fun cancellingThePickerDiscardsThePayloadWithoutReportingASave() {
        val handoff = BackupDocumentHandoff()
        assertTrue(handoff.start())
        handoff.ready(request, backup)
        assertTrue(handoff.claim(request))
        assertNull(handoff.picked(cancelled = true))
        assertFalse(handoff.isBusy)
        assertNull(handoff.request.value)
        assertNull(handoff.notice.value)
    }

    @Test fun aRestoredPickerResultWithoutAnInMemoryPayloadExplicitlyAsksForRetry() {
        val reconstructedProcess = BackupDocumentHandoff()
        assertNull(reconstructedProcess.picked(cancelled = false))
        assertEquals("Backup nicht geschrieben. Bitte starte den Export erneut.", reconstructedProcess.notice.value)
        assertTrue(reconstructedProcess.start())
    }
}
