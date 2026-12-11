package com.andrin.examcountdown.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IcalExamClassifierTest {
    @Test
    fun matchesNormalisedCompoundsAndDescriptionFallback() {
        assertTrue(looksLikeGenericIcalExam("Pru\u0308fungs-Termin", null))
        assertTrue(looksLikeGenericIcalExam("Mathematikprüfungen", "Raum geändert"))
        assertTrue(looksLikeGenericIcalExam("Mathematik", "Schriftliches Assessment"))
    }

    @Test
    fun excludedTitleWinsAndIncidentalWordsDoNotMatch() {
        assertFalse(looksLikeGenericIcalExam("Unterricht", "Test"))
        assertFalse(looksLikeGenericIcalExam("Physik", "Sprechstunde zum Test"))
        assertFalse(looksLikeGenericIcalExam("Protest zur Raumüberprüfung", null))
        assertTrue(looksLikeGenericIcalExam("Mathematikprüfung", "Stunde verschoben"))
    }
}
