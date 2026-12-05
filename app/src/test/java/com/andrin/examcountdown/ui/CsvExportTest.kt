package com.andrin.examcountdown.ui

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.TimetableLesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExportTest {
    @Test fun spreadsheetControlPrefixesAreMarkedAsTextWithoutRunningSpreadsheetCode() {
        val values = listOf("=Titel", "+Fach", "-Hinweis", "@Ort", "  =Name", "\t+Beispiel", "\uFEFF@Zimmer", "＝Titel")
        for (value in values) {
            assertEquals(value, "\"Text: $value\"", csvEscape(value))
        }
    }

    @Test fun quotesCommasAndLineBreaksAreSafelyPreservedInASingleCell() {
        assertEquals("\"Fach, \"\"Teil 1\"\" Weiter\"", csvEscape("Fach, \"Teil 1\"\nWeiter"))
        assertEquals("\"\"", csvEscape(""))
        assertEquals("\"Prüfung – Nachtermin\"", csvEscape("Prüfung – Nachtermin"))
    }

    @Test fun bothExportersTreatImportedNamesAndRoomsAsText() {
        val exam = Exam("fixture-exam", "=Titel", subject = "+Fach", location = "@Ort", startsAtEpochMillis = 1_800_000_000_000L)
        val lesson = TimetableLesson("fixture-lesson", "  +Fach", location = "@Ort",
            startsAtEpochMillis = 1_800_000_000_000L, endsAtEpochMillis = 1_800_003_600_000L)

        val examRow = buildExamsCsv(listOf(exam)).lineSequence().drop(1).first()
        val lessonRow = buildTimetableCsv(listOf(lesson)).lineSequence().drop(1).first()
        assertTrue(examRow.startsWith("\"Text: +Fach\",\"Text: =Titel\","))
        assertTrue("\"Text: @Ort\"" in examRow)
        assertTrue(lessonRow.startsWith("\"Text:   +Fach\","))
        assertTrue("\"Text: @Ort\"" in lessonRow)
    }
}
