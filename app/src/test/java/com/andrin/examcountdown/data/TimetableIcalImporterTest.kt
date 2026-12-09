package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TimetableIcalImporterTest {
    private val importer = TimetableIcalImporter()
    private val zone = ZoneId.of("Europe/Zurich")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    @Test
    fun importFromRaw_usesSchoolTimezoneWhenTzidMissing() = runBlocking {
        val lessonDate = LocalDate.now(zone).plusDays(2)
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:lesson-abc@centerboard.ch
            SUMMARY:mat_l24B_HeiCa
            DTSTART:${lessonDate.atTime(7, 45).format(dateTimeFormatter)}
            DTEND:${lessonDate.atTime(8, 30).format(dateTimeFormatter)}
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = importer.importFromRaw(raw)

        assertEquals(1, result.lessons.size)
        val expectedStart = lessonDate.atTime(7, 45).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedStart, result.lessons.first().startsAtEpochMillis)
    }

    @Test
    fun importFromRaw_distinguishesLessonTopicsFromNonLessonLabels() = runBlocking {
        val day = LocalDate.now(zone).plusDays(2)
        val start = day.atTime(9, 0).format(dateTimeFormatter)
        val end = day.atTime(9, 45).format(dateTimeFormatter)
        fun event(uid: String, title: String, description: String = "") = listOf(
            "BEGIN:VEVENT", "UID:$uid@centerboard.ch", "SUMMARY:$title", "DESCRIPTION:$description",
            "DTSTART:$start", "DTEND:$end", "END:VEVENT"
        ).joinToString("\n")
        val calendar = listOf(
            "BEGIN:VCALENDAR",
            event("politics", "Politik: Protestbewegungen"),
            event("software", "Informatik", "Testumgebung einrichten"),
            event("unit-testing", "Informatik", "Unit-Tests schreiben"),
            event("event-driven", "Informatik", "Event-Driven Architecture"),
            event("event-title", "Schulanlass"),
            event("description-exam", "Mathematik", "  Prüfung  "),
            event("plain-exam", "Mathematik Test"),
            event("compound-exam", "Einstufungstest Mathematik"),
            event("etP_fixture", "Mathematik", "Lineare Funktionen"),
            "END:VCALENDAR"
        ).joinToString("\n")

        assertEquals(
            setOf(
                "lesson:politics@centerboard.ch",
                "lesson:software@centerboard.ch",
                "lesson:unit-testing@centerboard.ch",
                "lesson:event-driven@centerboard.ch"
            ),
            importer.importFromRaw(calendar).lessons.map { it.id }.toSet()
        )
    }
}
