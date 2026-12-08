package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class IcalTextEscapesTest {
    private val zone = ZoneId.of("Europe/Zurich")
    private val day = LocalDate.now(zone).plusDays(2).format(DateTimeFormatter.BASIC_ISO_DATE)
    private val expectedRoom = """Trakt A\Nord; Raum 4, 1"""
    private val escapedRoom = """Trakt A\\Nord\; Raum 4\, 1"""

    @Test
    fun examLocationDistinguishesLiteralBackslashFromNewline() = runBlocking {
        val result = IcalImporter().importFromRaw(calendar("opaque@fixture.invalid", "Mathematikprüfung"))
        assertEquals(expectedRoom, result.exams.single().location)
    }

    @Test
    fun timetableLocationDistinguishesLiteralBackslashFromNewline() = runBlocking {
        val result = TimetableIcalImporter().importFromRaw(calendar("lesson-fixture@centerboard.ch", "Mathematik"))
        assertEquals(expectedRoom, result.lessons.single().location)
    }

    @Test
    fun schoolEventDecodesRealNewlinesWithoutChangingLiteralBackslashes() = runBlocking {
        val result = SchoolEventIcalImporter().importFromRaw(
            calendar("occasion@fixture.invalid", "Ausflug",
                """Zeile eins\nZeile zwei\NOrdner A\\notiz\; Plan\, B\q Ende\""")
        ).events.single()
        assertEquals(expectedRoom, result.location)
        assertEquals("Zeile eins\nZeile zwei\nOrdner A\\notiz; Plan, B\\q Ende\\", result.description)
    }

    @Test
    fun oldImportsKeepTheirIdentifiersEvenWhenUidContainsAnEscape() = runBlocking {
        // A changed persisted ID could duplicate an existing import or invalidate its reminders.
        val result = IcalImporter().importFromRaw(
            calendar("""opaque\\North@fixture.invalid""", "Mathematikprüfung")
        )
        assertEquals("""ical:opaque\_orth@fixture.invalid""", result.exams.single().id)
    }

    @Test
    fun uidlessExamsAndSchoolEventsKeepTheirExistingFallbackIdentifiers() = runBlocking {
        val date = LocalDate.parse(day, DateTimeFormatter.BASIC_ISO_DATE)
        val start = date.atTime(11, 0).atZone(zone).toInstant().toEpochMilli()
        val end = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val oldRoomSeed = """Trakt_A\_ord;_Raum_4,_1"""
        val exam = IcalImporter().importFromRaw(calendar(null, "Mathematikprüfung")).exams.single()
        val event = SchoolEventIcalImporter().importFromRaw(calendar(null, "Ausflug")).events.single()
        assertEquals(expectedRoom, exam.location)
        assertEquals(expectedRoom, event.location)
        assertEquals("ical:Mathematikprüfung|$start|$oldRoomSeed", exam.id)
        assertEquals("ical-event:Ausflug|$start|$end|$oldRoomSeed", event.id)
    }

    private fun calendar(uid: String?, title: String, detail: String = "") = listOfNotNull(
        "BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Synthetic fixture//EN",
        "BEGIN:VEVENT", uid?.let { "UID:$it" }, "SUMMARY:$title", "DESCRIPTION:$detail",
        "LOCATION:$escapedRoom",
        "DTSTART;TZID=Europe/Zurich:${day}T110000",
        "DTEND;TZID=Europe/Zurich:${day}T120000", "END:VEVENT", "END:VCALENDAR"
    ).joinToString("\r\n")
}
