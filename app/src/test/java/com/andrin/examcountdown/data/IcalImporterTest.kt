package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Test

class IcalImporterTest {
    private val importer = IcalImporter()

    @Test
    fun parseExamSummary_extractsSubjectFromSchulnetzPattern() {
        val parsed = importer.parseExamSummaryForDisplay("egsp_l24B_SutPe Staatskunde")

        assertEquals("EGSP", parsed.subject)
        assertEquals("Staatskunde", parsed.title)
    }

    @Test
    fun parseExamSummary_extractsSubjectFromColonPattern() {
        val parsed = importer.parseExamSummaryForDisplay("Mathematik: Prüfung 2")

        assertEquals("Mathematik", parsed.subject)
        assertEquals("Prüfung 2", parsed.title)
    }

    @Test
    fun parseExamSummary_handlesBlankInput() {
        val parsed = importer.parseExamSummaryForDisplay("   ")

        assertNull(parsed.subject)
        assertEquals("Prüfung", parsed.title)
    }

    @Test
    fun importFromRaw_usesSchoolTimezoneWhenTzidMissing() = runBlocking {
        val zone = ZoneId.of("Europe/Zurich")
        val date = LocalDate.now(zone).plusDays(2)
        val formatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:test-1
            SUMMARY:Mathematik Prüfung
            DTSTART:${date.atTime(8, 0).format(formatter)}
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = importer.importFromRaw(raw)

        assertEquals(1, result.exams.size)
        val expectedMillis = date.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedMillis, result.exams.first().startsAtEpochMillis)
    }

    @Test
    fun importFromRaw_missingTz_usesZurichEvenWhenDeviceTimezoneDiffers() = runBlocking {
        val original = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        try {
            val zone = ZoneId.of("Europe/Zurich")
            val date = LocalDate.of(2099, 1, 1)
            val formatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
            val raw = """
                BEGIN:VCALENDAR
                BEGIN:VEVENT
                UID:test-device-tz
                SUMMARY:Englisch Prüfung
                DTSTART:${date.atTime(9, 15).format(formatter)}
                END:VEVENT
                END:VCALENDAR
            """.trimIndent()

            val result = importer.importFromRaw(raw)

            assertEquals(1, result.exams.size)
            val expectedMillis = date.atTime(9, 15).atZone(zone).toInstant().toEpochMilli()
            assertEquals(expectedMillis, result.exams.first().startsAtEpochMillis)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun genericExamLabelsRespectWordsAndDoNotUseTheRoomAsEvidence() = runBlocking {
        fun event(uid: String, summary: String, location: String = "", description: String = "") =
            listOf(
                "BEGIN:VEVENT", "UID:$uid", "SUMMARY:$summary", "DTSTART:20990101T110000Z",
                "LOCATION:$location", "DESCRIPTION:$description", "END:VEVENT"
            ).joinToString("\n")
        val raw = listOf(
            "BEGIN:VCALENDAR",
            event("a@fixture.invalid", "Prüfungstermin Mathematik"),
            event("b@fixture.invalid", "Mathematik Prüfung", "Eventraum", "Hinweis zum Termin"),
            event("c@fixture.invalid", "Protestbewegungen"),
            event("d@fixture.invalid", "Sportstunde", "Testzentrum"),
            event("e@fixture.invalid", "Fachbewertung", description = "Mathematik Prüfung"),
            event("f@fixture.invalid", "Unterricht", description = "Hinweis: Prüfung am Freitag"),
            event("g@fixture.invalid", "Mathematikprüfung"),
            event("h@fixture.invalid", "Überprüfung der Anlage"),
            event("i@fixture.invalid", "Protest"),
            event("etP_classification@centerboard.ch", "Staatskunde"),
            event("etT_classification@centerboard.ch", "Mathematik Prüfung"),
            "END:VCALENDAR"
        ).joinToString("\n")

        val result = importer.importFromRaw(raw)

        assertEquals(
            setOf("ical:a@fixture.invalid", "ical:b@fixture.invalid", "ical:e@fixture.invalid", "ical:g@fixture.invalid",
                "ical:etP_classification@centerboard.ch"),
            result.exams.map { it.id }.toSet()
        )
    }

    @Test
    fun importFromRaw_rejectsHtmlResponse() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                importer.importFromRaw("<html><body>Sign in</body></html>")
            }
        }
    }

    @Test
    fun importFromRaw_rejectsUnclosedCalendar() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                importer.importFromRaw("BEGIN:VCALENDAR\nBEGIN:VEVENT\nSUMMARY:Mathematik Prüfung")
            }
        }
    }
}
