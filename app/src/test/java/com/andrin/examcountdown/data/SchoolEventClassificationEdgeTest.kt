package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SchoolEventClassificationEdgeTest {
    @Test
    fun hyphenatedExamAppointmentAndPluralCompoundsStayOutOfSchoolEvents() = runBlocking {
        val zone = ZoneId.of("Europe/Zurich")
        val today = LocalDate.now(zone)
        val day = today.plusDays(2).format(DateTimeFormatter.BASIC_ISO_DATE)
        val schoolImporter = SchoolEventIcalImporter { today.atStartOfDay(zone).toInstant().toEpochMilli() }
        fun event(uid: String, title: String, detail: String = "") = listOf(
            "BEGIN:VEVENT", "UID:$uid@fixture.invalid", "SUMMARY:$title", "DESCRIPTION:$detail",
            "DTSTART;TZID=Europe/Zurich:${day}T120000", "DTEND;TZID=Europe/Zurich:${day}T130000",
            "END:VEVENT"
        ).joinToString("\n")
        val raw = listOf(
            "BEGIN:VCALENDAR",
            event("hyphen", "Prüfungs-Termin: Mathematik"),
            event("detail", "Fachbewertung", "Pruefungs‑Termin: Englisch"),
            event("plural", "Mathematikprüfungen"),
            event("inspection", "Brandmelderüberprüfungen"),
            event("normal", "Termin im Testzentrum"),
            event("holiday", "Ferien", "Info zu Prüfungs-Termin"),
            "END:VCALENDAR"
        ).joinToString("\n")

        val exams = IcalImporter().importFromRaw(raw).exams.map { it.id }.toSet()
        assertEquals(setOf("ical:hyphen@fixture.invalid", "ical:detail@fixture.invalid",
            "ical:plural@fixture.invalid"), exams)
        val events = schoolImporter.importFromRaw(raw).events.map { it.title }.toSet()
        assertEquals(setOf("Brandmelderüberprüfungen", "Termin im Testzentrum", "Ferien"), events)
    }

    @Test
    fun examKeywordInOpaqueUidOrVenueDoesNotHideSchoolEvent() = runBlocking {
        val schoolZone = ZoneId.of("Europe/Zurich")
        val importer = SchoolEventIcalImporter {
            LocalDate.of(2026, 12, 7).atStartOfDay(schoolZone).toInstant().toEpochMilli()
        }
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:series-example
            SUMMARY:Projektwoche
            DTSTART;TZID=Europe/Zurich:20261208T120000
            DTEND;TZID=Europe/Zurich:20261208T130000
            END:VEVENT
            BEGIN:VEVENT
            UID:field-trip-fixture
            SUMMARY:Ausflug
            LOCATION:Testzentrum
            DTSTART;TZID=Europe/Zurich:20261209T120000
            DTEND;TZID=Europe/Zurich:20261209T130000
            END:VEVENT
            BEGIN:VEVENT
            UID:exam-classification-fixture
            SUMMARY:Mathematik Prüfung
            DTSTART;TZID=Europe/Zurich:20261210T120000
            DTEND;TZID=Europe/Zurich:20261210T130000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        assertEquals(listOf("Projektwoche", "Ausflug"), importer.importFromRaw(raw).events.map { it.title })
    }

    @Test
    fun examAndSchoolEventImportsAgreeWithoutOverridingSwissProviderTypes() = runBlocking {
        val zone = ZoneId.of("Europe/Zurich")
        val today = LocalDate.now(zone)
        val day = today.plusDays(2).format(DateTimeFormatter.BASIC_ISO_DATE)
        val schoolImporter = SchoolEventIcalImporter { today.atStartOfDay(zone).toInstant().toEpochMilli() }
        fun event(uid: String, summary: String, description: String = "", room: String = "") =
            listOf(
                "BEGIN:VEVENT", "UID:$uid", "SUMMARY:$summary", "DESCRIPTION:$description",
                "LOCATION:$room", "DTSTART;TZID=Europe/Zurich:${day}T120000",
                "DTEND;TZID=Europe/Zurich:${day}T130000", "END:VEVENT"
            ).joinToString("\n")
        val raw = listOf(
            "BEGIN:VCALENDAR",
            event("opaque-example@fixture.invalid", "Projektwoche"),
            event("field-trip@fixture.invalid", "Ausflug", room = "Testzentrum"),
            event("compound@fixture.invalid", "Informatikprüfung"),
            event("detail@fixture.invalid", "Fachbewertung", description = "Englisch Prüfung"),
            event("etP_fixture@centerboard.ch", "Staatskunde"),
            event("etT_fixture@centerboard.ch", "Protestbewegungen", room = "Testzentrum"),
            "END:VCALENDAR"
        ).joinToString("\n")

        val exams = IcalImporter().importFromRaw(raw).exams
        val events = schoolImporter.importFromRaw(raw).events
        assertEquals(setOf("ical:compound@fixture.invalid", "ical:detail@fixture.invalid",
            "ical:etP_fixture@centerboard.ch"), exams.map { it.id }.toSet())
        assertEquals(setOf("Projektwoche", "Ausflug", "Protestbewegungen"), events.map { it.title }.toSet())
    }
}
