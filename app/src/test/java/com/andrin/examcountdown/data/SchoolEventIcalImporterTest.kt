package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.SchoolEventType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolEventIcalImporterTest {
    private val importer = SchoolEventIcalImporter()
    private val dateFormatter = DateTimeFormatter.BASIC_ISO_DATE
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val zone = ZoneId.of("Europe/Zurich")

    @Test
    fun importFromRaw_importsOnlyNonExamAndNonLessonEvents() = runBlocking {
        val eventDate = LocalDate.now(zone).plusDays(3)
        val lessonDate = LocalDate.now(zone).plusDays(2)
        val examDate = LocalDate.now(zone).plusDays(1)

        val raw = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:etP_001@centerboard.ch
            SUMMARY:mat_l24B_HeiCa Mathematik Prüfung 1
            DTSTART;TZID=Europe/Zurich:${examDate.atTime(8, 0).format(dateTimeFormatter)}
            DTEND;TZID=Europe/Zurich:${examDate.atTime(9, 0).format(dateTimeFormatter)}
            END:VEVENT
            BEGIN:VEVENT
            UID:abc123@centerboard.ch
            SUMMARY:frw_l24B_MeiLu
            DTSTART;TZID=Europe/Zurich:${lessonDate.atTime(7, 45).format(dateTimeFormatter)}
            DTEND;TZID=Europe/Zurich:${lessonDate.atTime(8, 30).format(dateTimeFormatter)}
            END:VEVENT
            BEGIN:VEVENT
            UID:ett_900@centerboard.ch
            SUMMARY:Projektwoche
            DESCRIPTION:Schulanlass
            DTSTART;VALUE=DATE:${eventDate.format(dateFormatter)}
            DTEND;VALUE=DATE:${eventDate.plusDays(2).format(dateFormatter)}
            LOCATION:AKSA
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = importer.importFromRaw(raw)

        assertEquals(1, result.events.size)
        assertEquals("Projektwoche", result.events.first().title)
        assertTrue(result.events.first().isAllDay)
        assertEquals(SchoolEventType.SCHOOL, result.events.first().type)
    }

    @Test
    fun importFromRaw_classifiesHolidayEvent() = runBlocking {
        val start = LocalDate.now(zone).plusDays(10)
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:holiday-1
            SUMMARY:Frühlingsferien
            DTSTART;VALUE=DATE:${start.format(dateFormatter)}
            DTEND;VALUE=DATE:${start.plusDays(7).format(dateFormatter)}
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = importer.importFromRaw(raw)

        assertEquals(1, result.events.size)
        assertEquals(SchoolEventType.HOLIDAY, result.events.first().type)
    }

    @Test
    fun importFromRaw_usesSchoolTimezoneWhenTzidMissing() = runBlocking {
        val eventDate = LocalDate.now(zone).plusDays(5)
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:event-no-tz
            SUMMARY:Infoveranstaltung
            DTSTART:${eventDate.atTime(9, 0).format(dateTimeFormatter)}
            DTEND:${eventDate.atTime(10, 0).format(dateTimeFormatter)}
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = importer.importFromRaw(raw)

        assertEquals(1, result.events.size)
        val expectedStart = eventDate.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedStart, result.events.first().startsAtEpochMillis)
    }

    @Test
    fun importFromRaw_dstTimedEventInZurich_hasCorrectStartAndEnd() = runBlocking {
        val dstImporter = SchoolEventIcalImporter {
            LocalDate.of(2026, 3, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        }
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:dst-timed
            SUMMARY:DST Schulanlass
            DTSTART;TZID=Europe/Zurich:20260329T003000
            DTEND;TZID=Europe/Zurich:20260329T043000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = dstImporter.importFromRaw(raw)

        assertEquals(1, result.events.size)
        val event = result.events.first()
        val expectedStart = LocalDateTime.of(2026, 3, 29, 0, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val expectedEnd = LocalDateTime.of(2026, 3, 29, 4, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        assertEquals(expectedStart, event.startsAtEpochMillis)
        assertEquals(expectedEnd, event.endsAtEpochMillis)
        assertFalse(event.isAllDay)
    }

    @Test
    fun importFromRaw_dstAllDayEventInZurich_usesLocalDayBoundaryForEnd() = runBlocking {
        val dstImporter = SchoolEventIcalImporter {
            LocalDate.of(2026, 3, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        }
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:dst-allday
            SUMMARY:Sportferien
            DTSTART;VALUE=DATE:20260328
            DTEND;VALUE=DATE:20260330
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = dstImporter.importFromRaw(raw)

        assertEquals(1, result.events.size)
        val event = result.events.first()
        val expectedStart = LocalDate.of(2026, 3, 28)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val expectedEnd = LocalDate.of(2026, 3, 30)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        assertTrue(event.isAllDay)
        assertEquals(expectedStart, event.startsAtEpochMillis)
        assertEquals(expectedEnd, event.endsAtEpochMillis)
    }

    @Test
    fun importFromRaw_keepsExplicitOccurrencesWithSameUidAndStableIdentityWhenMoved() = runBlocking {
        val now = LocalDate.of(2026, 12, 7).atStartOfDay(zone).toInstant().toEpochMilli()
        val importer = SchoolEventIcalImporter { now }
        fun fixture(secondStart: String) = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:outside-activity-series
            RECURRENCE-ID;TZID=Europe/Zurich:20261208T120000
            SUMMARY:Schulanlass Treffpunkt
            DTSTART;TZID=Europe/Zurich:20261208T120000
            DTEND;TZID=Europe/Zurich:20261208T130000
            END:VEVENT
            BEGIN:VEVENT
            UID:outside-activity-series
            RECURRENCE-ID;TZID=Europe/Zurich:20261215T120000
            SUMMARY:Schulanlass Treffpunkt
            DTSTART;TZID=Europe/Zurich:${secondStart}
            DTEND;TZID=Europe/Zurich:20261215T150000
            END:VEVENT
            BEGIN:VEVENT
            UID:outside-activity-series
            RECURRENCE-ID;TZID=Europe/Zurich:20261222T120000
            STATUS:CANCELLED
            SUMMARY:Schulanlass Treffpunkt
            DTSTART;TZID=Europe/Zurich:20261222T120000
            DTEND;TZID=Europe/Zurich:20261222T130000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val before = importer.importFromRaw(fixture("20261215T120000")).events
        val after = importer.importFromRaw(fixture("20261215T140000")).events
        assertEquals(2, before.size)
        assertEquals(2, after.size)
        assertEquals(2, before.map { it.id }.distinct().size)
        assertEquals(before.map { it.id }, after.map { it.id })
        assertTrue(before.last().startsAtEpochMillis < after.last().startsAtEpochMillis)
    }

    @Test
    fun importFromRaw_explicitOverrideReplacesMasterStartAndLatestCancellationWins() = runBlocking {
        val now = LocalDate.of(2026, 12, 7).atStartOfDay(zone).toInstant().toEpochMilli()
        val importer = SchoolEventIcalImporter { now }
        val raw = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:series-fixture
            SUMMARY:Schulanlass früherer Start
            DTSTART;TZID=Europe/Zurich:20261208T120000
            DTEND;TZID=Europe/Zurich:20261208T130000
            RRULE:FREQ=WEEKLY;COUNT=3
            END:VEVENT
            BEGIN:VEVENT
            UID:series-fixture
            RECURRENCE-ID;TZID=Europe/Zurich:20261208T120000
            SEQUENCE:1
            SUMMARY:Schulanlass neuer Start
            DTSTART;TZID=Europe/Zurich:20261208T140000
            DTEND;TZID=Europe/Zurich:20261208T150000
            END:VEVENT
            BEGIN:VEVENT
            UID:series-fixture
            RECURRENCE-ID;TZID=Europe/Zurich:20261215T120000
            SEQUENCE:2
            STATUS:CANCELLED
            END:VEVENT
            BEGIN:VEVENT
            UID:series-fixture
            RECURRENCE-ID;TZID=Europe/Zurich:20261215T120000
            SEQUENCE:1
            SUMMARY:Schulanlass abgesagt
            DTSTART;TZID=Europe/Zurich:20261215T120000
            DTEND;TZID=Europe/Zurich:20261215T130000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val imported = importer.importFromRaw(raw).events
        assertEquals(1, imported.size)
        assertEquals("Schulanlass neuer Start", imported.single().title)
        assertEquals(LocalDateTime.of(2026, 12, 8, 14, 0).atZone(zone).toInstant().toEpochMilli(),
            imported.single().startsAtEpochMillis)
    }
}
