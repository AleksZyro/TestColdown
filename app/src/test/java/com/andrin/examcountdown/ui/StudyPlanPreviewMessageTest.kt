package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPlanPreviewMessageTest {
    @Test
    fun previewSaysWhenPlansAlreadyExistOrOnlySomeAreNew() {
        assertEquals("Diese Lern-Sessions stehen schon im Kalender.", studyPlanPreviewMessage(3, 3, 0))
        assertEquals("1 Termin ist neu. Bestehende Lern-Sessions bleiben unverändert.", studyPlanPreviewMessage(3, 3, 1))
        assertEquals("2 Termine sind neu. Bestehende Lern-Sessions bleiben unverändert.", studyPlanPreviewMessage(3, 3, 2))
    }

    @Test
    fun legacyOverlapNoticeExplainsThatADuplicateCanBeAdded() {
        assertNull(studyPlanLegacyOverlapMessage(0))
        assertTrue(studyPlanLegacyOverlapMessage(1)!!.contains("zusätzlicher Eintrag"))
        assertTrue(studyPlanLegacyOverlapMessage(2)!!.startsWith("2 geplante Termine"))
    }

    @Test
    fun insufficientTimeAndValidationDoNotLookLikeSuccessfulSaves() {
        assertEquals("Es passen nur 1 von 3 Sessions in den Zeitraum.", studyPlanPreviewMessage(1, 3, 1))
        assertEquals("Aktuell würden keine Lern-Sessions vor der Prüfung entstehen.", studyPlanPreviewMessage(0, 3, 0))
        assertNull(studyPlanPreviewMessage(null, 3, null))
    }
}
