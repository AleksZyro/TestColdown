package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IcalEventStatusTest {
    private val day = LocalDate.now(ZoneId.of("Europe/Zurich")).plusDays(2)
        .format(DateTimeFormatter.BASIC_ISO_DATE)

    @Test fun cancelledExamsAreOmittedAndAlarmDescriptionDoesNotHideAnActiveExam() = runBlocking {
        val calendar = calendar(
            event("active-mathe", "Mathematik Prüfung", "CONFIRMED", "Termin-Erinnerung"),
            event("etP_cancelled@centerboard.ch", "Physik Prüfung", "CANCELLED")
        )

        val result = IcalImporter().importFromRaw(calendar)

        assertEquals(listOf("Mathematik Prüfung"), result.exams.map { it.title })
    }

    @Test fun cancelledLessonsAreOmittedAndNestedAlarmsDoNotChangeLessonClassification() = runBlocking {
        val calendar = calendar(
            event("lesson-active@centerboard.ch", "mat_l24B_HeiCa", "CONFIRMED", "Prüfungserinnerung"),
            event("lesson-cancelled@centerboard.ch", "phy_l24B_HeiCa", "cancelled")
        )

        val result = TimetableIcalImporter().importFromRaw(calendar)

        assertEquals(listOf("lesson:lesson-active@centerboard.ch"), result.lessons.map { it.id })
    }

    @Test fun cancelledSchoolEventsAreOmittedAndTentativeSchoolEventRemains() = runBlocking {
        val calendar = calendar(
            event("etT_active@centerboard.ch", "Projektwoche", "TENTATIVE", "Prüfung am selben Tag"),
            event("etT_cancelled@centerboard.ch", "Sporttag", "CANCELLED")
        )

        val result = SchoolEventIcalImporter().importFromRaw(calendar)

        assertEquals(listOf("Projektwoche"), result.events.map { it.title })
    }

    @Test fun mixedCaseComponentDelimitersAreAcceptedAcrossAllImports() = runBlocking {
        val calendar = calendar(
            event("etP_math@centerboard.ch", "Mathematik Prüfung", "CONFIRMED", "Termin-Erinnerung"),
            event("lesson-mixed@centerboard.ch", "mat_l24B_HeiCa", "CONFIRMED", "Prüfungserinnerung"),
            event("etT_trip@centerboard.ch", "Projektwoche Basel", "TENTATIVE"),
            event("etT_cancelled@centerboard.ch", "Sporttag", "CANCELLED")
        ).replace("BEGIN:VEVENT", "begin:vevent")
            .replace("END:VEVENT", "End:VEvent")
            .replace("BEGIN:VALARM", "BeGiN:VaLaRm")
            .replace("END:VALARM", "end:valarm")
            .replace("SUMMARY:", "Summary:")

        assertEquals(listOf("Mathematik Prüfung"), IcalImporter().importFromRaw(calendar).exams.map { it.title })
        assertEquals(listOf("lesson:lesson-mixed@centerboard.ch"), TimetableIcalImporter().importFromRaw(calendar).lessons.map { it.id })
        assertEquals(listOf("Projektwoche Basel"), SchoolEventIcalImporter().importFromRaw(calendar).events.map { it.title })
    }

    @Test fun aQuotedTimezoneWithOtherQuotedParametersKeepsTheCorrectInstant() = runBlocking {
        val calendar = calendar(
            event("etP_math@centerboard.ch", "Mathematik Prüfung", "CONFIRMED"),
            event("lesson-ny@centerboard.ch", "mat_l24B_HeiCa", "CONFIRMED"),
            event("etT_trip@centerboard.ch", "Projektwoche Basel", "TENTATIVE")
        ).replace("DTSTART:", """DTSTART;X-NOTE="a:b;c";TZID="America/New_York":""")
            .replace("DTEND:", """DTEND;TZID="America/New_York":""")
        val start = LocalDate.parse(day, DateTimeFormatter.BASIC_ISO_DATE).atTime(LocalTime.of(9, 0))
            .atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli()

        assertEquals(start, IcalImporter().importFromRaw(calendar).exams.single().startsAtEpochMillis)
        assertEquals(start, TimetableIcalImporter().importFromRaw(calendar).lessons.single().startsAtEpochMillis)
        assertEquals(start, SchoolEventIcalImporter().importFromRaw(calendar).events.single().startsAtEpochMillis)
    }

    @Test fun colonInsideAltRepDoesNotLeakIntoTheEventDescription() = runBlocking {
        val calendar = calendar(
            event("exam-altrep", "Mathematik Prüfung", "CONFIRMED")
                .replace("END:VEVENT", """DESCRIPTION;ALTREP="cid:meeting@example.org":Raum A
END:VEVENT""")
        )

        assertEquals(listOf("Mathematik Prüfung"), IcalImporter().importFromRaw(calendar).exams.map { it.title })
    }

    @Test fun mixedCaseCalendarEnvelopeUsesTheSameMarkerRulesAsParsing() = runBlocking {
        val raw = calendar(event("exam-envelope", "Mathematik Prüfung", "CONFIRMED"))
            .replace("BEGIN:VCALENDAR", "begin:vcalendar")
            .replace("END:VCALENDAR", "End:VCalendar")
            .replace("END:VEVENT", "end:vevent")

        assertEquals(listOf("Mathematik Prüfung"), IcalImporter().importFromRaw(raw).exams.map { it.title })
    }

    @Test fun truncatedMixedCaseEventIsRejectedRatherThanTreatedAsEmpty() = runBlocking {
        val raw = calendar(event("exam-truncated", "Mathematik Prüfung", "CONFIRMED"))
            .replace("BEGIN:VEVENT", "begin:vevent")
            .replace("END:VEVENT", "")

        val error = runCatching { IcalImporter().importFromRaw(raw) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertEquals("Unvollständige iCal-Antwort", error?.message)
    }

    @Test fun reversedEventBoundariesAreRejectedEvenWhenTheCountsMatch() = runBlocking {
        val raw = "BEGIN:VCALENDAR\nVERSION:2.0\nEnd:VEvent\nbegin:vevent\nEND:VCALENDAR"
        val error = runCatching { IcalImporter().importFromRaw(raw) }.exceptionOrNull()
        assertEquals("Unvollständige iCal-Antwort", error?.message)
    }

    @Test fun eventCannotCloseBeforeItsAlarm() = runBlocking {
        val raw = calendar(event("exam-bad-alarm", "Mathematik Prüfung", "CONFIRMED", "Erinnerung"))
            .replace("END:VALARM\nEND:VEVENT", "END:VEVENT\nEND:VALARM")
        val error = runCatching { IcalImporter().importFromRaw(raw) }.exceptionOrNull()
        assertEquals("Unvollständige iCal-Antwort", error?.message)
    }

    @Test fun validCalendarWithOnlyACancelledEventAndTimezoneCanStillReplaceAnOldSnapshot() = runBlocking {
        val raw = calendar(
            "BEGIN:VTIMEZONE\nTZID:Europe/Zurich\nBEGIN:STANDARD\nEND:STANDARD\nEND:VTIMEZONE",
            event("etP_cancelled@centerboard.ch", "Mathematik Prüfung", "CANCELLED", "Frühere Erinnerung")
        )
        assertTrue(IcalImporter().importFromRaw(raw).exams.isEmpty())
    }

    @Test fun aNewerExamRevisionWinsRegardlessOfOrderAndKeepsTheId() = runBlocking {
        val old = event("etP_exam@centerboard.ch", "Mathematik Prüfung", "CONFIRMED")
        val moved = event("etP_exam@centerboard.ch", "Mathematik Prüfung verschoben", "CONFIRMED")
            .withRevision(3).replace("T090000", "T130000").replace("T100000", "T140000")
        val expected = IcalImporter().importFromRaw(calendar(moved)).exams.single()

        assertEquals(IcalImporter().importFromRaw(calendar(old)).exams.single().id, expected.id)
        for (records in listOf(listOf(old, moved), listOf(moved, old))) {
            val actual = IcalImporter().importFromRaw(calendar(*records.toTypedArray())).exams.single()
            assertEquals(expected.title, actual.title)
            assertEquals(expected.startsAtEpochMillis, actual.startsAtEpochMillis)
        }
    }

    @Test fun cancellationWithANewerSequenceDoesNotResurrectAnEarlierComponent() = runBlocking {
        val active = listOf(
            event("etP_same@centerboard.ch", "Mathematik Prüfung", "CONFIRMED"),
            event("lesson-same@centerboard.ch", "mat_l24B_HeiCa", "CONFIRMED"),
            event("etT_same@centerboard.ch", "Projektwoche", "CONFIRMED")
        )
        // A cancellation need not reproduce the original title to supersede the older revision.
        val cancellations = listOf("etP_same", "lesson-same", "etT_same").map { id ->
            "BEGIN:VEVENT\nUID:$id@centerboard.ch\nSEQUENCE:4\nSTATUS:CANCELLED\nEND:VEVENT"
        }
        val raw = calendar(*(active + cancellations).toTypedArray())

        assertTrue(IcalImporter().importFromRaw(raw).exams.isEmpty())
        assertTrue(TimetableIcalImporter().importFromRaw(raw).lessons.isEmpty())
        assertTrue(SchoolEventIcalImporter().importFromRaw(raw).events.isEmpty())
    }

    @Test fun anOlderCancellationDoesNotDeleteANewerRevision() = runBlocking {
        val confirmed = event("etP_again@centerboard.ch", "Mathematik Prüfung", "CONFIRMED").withRevision(4)
        val oldCancel = event("etP_again@centerboard.ch", "Mathematik Prüfung", "CANCELLED").withRevision(3)
        val raw = calendar(oldCancel, confirmed)
        assertEquals(1, IcalImporter().importFromRaw(raw).exams.size)
    }

    @Test fun recurrenceExceptionsAreNotTreatedAsRevisionsOfTheMaster() = runBlocking {
        val master = event("etP_series@centerboard.ch", "Mathematik Prüfung", "CONFIRMED")
            .replace("END:VEVENT", "RRULE:FREQ=WEEKLY;COUNT=3\nEND:VEVENT")
        val exception = event("etP_series@centerboard.ch", "Mathematik Prüfung entfällt", "CANCELLED")
            .withRevision(4)
            .replace("END:VEVENT", "RECURRENCE-ID:${day}T090000\nEND:VEVENT")
        val raw = calendar(master, exception)
        assertEquals(1, IcalImporter().importFromRaw(raw).exams.size)
    }

    @Test fun malformedUpdatesKeepEarlierUsableComponents() = runBlocking {
        val exam = event("etP_safe@centerboard.ch", "Mathematik Prüfung", "CONFIRMED")
        val lesson = event("lesson-safe@centerboard.ch", "mat_l24B_HeiCa", "CONFIRMED")
        val nextExam = exam.withRevision(2).replace("T090000", "T999999")
        val nextLesson = lesson.withRevision(2).replace("T100000", "T999999")
        val raw = calendar(exam, lesson, nextExam, nextLesson)

        assertEquals(1, IcalImporter().importFromRaw(raw).exams.size)
        assertEquals(1, TimetableIcalImporter().importFromRaw(raw).lessons.size)
    }

    private fun String.withRevision(sequence: Int): String =
        replace("END:VEVENT", "SEQUENCE:$sequence\nEND:VEVENT")

    private fun calendar(vararg entries: String): String =
        "BEGIN:VCALENDAR\nVERSION:2.0\n" + entries.joinToString("\n") + "\nEND:VCALENDAR"

    private fun event(uid: String, title: String, status: String, alarmDescription: String? = null): String =
        buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:$uid")
            appendLine("SUMMARY:$title")
            appendLine("DTSTART:${day}T090000")
            appendLine("DTEND:${day}T100000")
            appendLine("STATUS:$status")
            if (alarmDescription != null) {
                appendLine("BEGIN:VALARM")
                appendLine("TRIGGER:-PT15M")
                appendLine("ACTION:DISPLAY")
                appendLine("DESCRIPTION:$alarmDescription")
                appendLine("END:VALARM")
            }
            append("END:VEVENT")
        }
}
