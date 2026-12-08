package com.andrin.examcountdown.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class IcalStrictDateTimeTest {
    private fun event(
        uid: String, title: String, start: String, end: String? = null, seq: Int = 0,
        domain: String = "fixture.invalid"
    ) =
        listOfNotNull(
            "BEGIN:VEVENT", "UID:$uid@$domain", "SEQUENCE:$seq",
            "SUMMARY:$title", "DTSTART:$start", end?.let { "DTEND:$it" }, "END:VEVENT"
        ).joinToString("\n")

    private fun calendar(vararg events: String) =
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0") + events + "END:VCALENDAR").joinToString("\n")

    @Test
    fun impossibleDatesDoNotReplaceAValidExamRevision() = runBlocking {
        val result = IcalImporter().importFromRaw(calendar(
            event("exam", "Mathematik Prüfung", "20960229T080000Z"),
            event("exam", "Mathematik Prüfung", "20960230T090000Z", seq = 2),
            event("midnight", "Physik Prüfung", "20990228T2400")
        ))
        assertEquals(listOf(Instant.parse("2096-02-29T08:00:00Z").toEpochMilli()),
            result.exams.map { it.startsAtEpochMillis })
    }

    @Test
    fun midnightIn24HourNotationDoesNotCreateAnExtraLesson() = runBlocking {
        val zone = ZoneId.of("Europe/Zurich")
        val date = LocalDate.now(zone).plusDays(2)
        val formatted = date.format(DateTimeFormatter.BASIC_ISO_DATE)
        val next = date.plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)
        val result = TimetableIcalImporter().importFromRaw(calendar(
            event("bad-hour", "eng_l24B_MeiLu", "${formatted}T2400Z", "${next}T0045Z", domain = "centerboard.ch"),
            event("valid", "frw_l24B_MeiLu", "${formatted}T0800", "${formatted}T0845", domain = "centerboard.ch")
        ))
        assertEquals(listOf(date.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()),
            result.lessons.map { it.startsAtEpochMillis })
    }

    @Test
    fun impossibleTimedEndDoesNotReplaceASchoolEvent() = runBlocking {
        val importer = SchoolEventIcalImporter { Instant.parse("2099-02-24T00:00:00Z").toEpochMilli() }
        val result = importer.importFromRaw(calendar(
            event("school", "Projektabend", "20990228T170000Z", "20990228T180000Z"),
            event("school", "Projektabend", "20990228T170000Z", "20990230T190000Z", seq = 2)
        ))
        assertEquals(listOf(Instant.parse("2099-02-28T18:00:00Z").toEpochMilli()),
            result.events.map { it.endsAtEpochMillis })
    }
}
