package com.andrin.examcountdown.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
