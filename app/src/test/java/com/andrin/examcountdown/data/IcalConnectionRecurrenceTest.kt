package com.andrin.examcountdown.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IcalConnectionRecurrenceTest {
    private fun calendar(vararg body: String): String =
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0") + body + "END:VCALENDAR").joinToString("\r\n")

    @Test
    fun noticesAnUnexpandedRuleEvenWhenThereAreNoExamResults() = runBlocking {
        val raw = calendar("begin:vevent", "UID:synthetic", "SUMMARY:Fiktiver Wandertag",
            "DTSTART:20990102T090000Z", "rrule:FREQ=WEEKLY;", " COUNT=3", "end:vevent")
        val preview = IcalImporter().importFromRaw(raw, inspectRecurrences = true)
        assertTrue(preview.exams.isEmpty())
        assertTrue(preview.hasUnexpandedRecurrences)
        assertFalse(IcalImporter().importFromRaw(raw).hasUnexpandedRecurrences)
    }

    @Test
    fun reportsExclusionsButNotNestedAlarmOrAnExplicitOccurrenceOrCancellation() = runBlocking {
        val raw = calendar(
            "BEGIN:VEVENT", "UID:one", "SUMMARY:Fiktive Übung", "DTSTART:20990102T090000Z",
            "RECURRENCE-ID:20990102T090000Z", "BEGIN:VALARM", "RRULE:FREQ=WEEKLY", "END:VALARM", "END:VEVENT",
            "BEGIN:VEVENT", "UID:two", "RRULE:FREQ=WEEKLY", "STATUS:CANCELLED", "END:VEVENT"
        )
        assertFalse(IcalImporter().importFromRaw(raw, inspectRecurrences = true).hasUnexpandedRecurrences)
        val actual = calendar("BEGIN:VEVENT", "UID:three", "DTSTART:20990102T090000Z",
            "EXDATE;VALUE=DATE:20990103", "END:VEVENT")
        assertTrue(IcalImporter().importFromRaw(actual, inspectRecurrences = true).hasUnexpandedRecurrences)
    }

    @Test
    fun previewKeepsCountsAndShowsOneNonBlockingWarningWhenNeeded() {
        val plain = formatIcalConnectionPreview(1, 3, 0, false, 1, false)
        assertEquals("Verbindung erfolgreich. 1 Prüfungen, 3 Lektionen gefunden.", plain)
        val warning = formatIcalConnectionPreview(1, 3, 2, true, 2, true)
        assertTrue(warning.startsWith("Verbindung erfolgreich. 1 Prüfungen, 3 Lektionen und 2 Events aus 2 Links gefunden."))
        assertEquals(1, Regex("Serienregeln").findAll(warning).count())
        assertTrue(warning.contains("Originalkalender"))
    }
}
