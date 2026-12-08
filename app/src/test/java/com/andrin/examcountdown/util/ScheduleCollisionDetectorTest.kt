package com.andrin.examcountdown.util

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import com.andrin.examcountdown.model.TimetableLesson
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleCollisionDetectorTest {
    private val zone = ZoneId.of("Europe/Zurich")

    @Test
    fun detectsLessonAndAllDayEventCollisionForExam() {
        val examStart = LocalDate.now(zone).plusDays(2)
            .atTime(10, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonStart = LocalDate.now(zone).plusDays(2)
            .atTime(9, 45)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonEnd = LocalDate.now(zone).plusDays(2)
            .atTime(10, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val allDayStart = LocalDate.now(zone).plusDays(2)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val allDayEnd = LocalDate.now(zone).plusDays(3)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val exam = Exam(
            id = "exam-1",
            title = "Mathematik Prüfung",
            startsAtEpochMillis = examStart
        )
        val lesson = TimetableLesson(
            id = "lesson-1",
            title = "MAT · L24B · HeiCa",
            startsAtEpochMillis = lessonStart,
            endsAtEpochMillis = lessonEnd
        )
        val event = SchoolEvent(
            id = "event-1",
            title = "Sporttag",
            type = SchoolEventType.SCHOOL,
            startsAtEpochMillis = allDayStart,
            endsAtEpochMillis = allDayEnd,
            isAllDay = true
        )

        val collisions = detectExamCollisions(
            exams = listOf(exam),
            lessons = listOf(lesson),
            events = listOf(event),
            zoneId = zone
        )

        assertEquals(2, collisions.size)
        assertTrue(collisions.any { it.source == CollisionSource.LESSON })
        assertTrue(collisions.any { it.source == CollisionSource.EVENT })
    }

    @Test
    fun ignoresNonOverlappingEntries() {
        val examStart = LocalDate.now(zone).plusDays(2)
            .atTime(14, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonStart = LocalDate.now(zone).plusDays(2)
            .atTime(8, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonEnd = LocalDate.now(zone).plusDays(2)
            .atTime(8, 45)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val collisions = detectExamCollisions(
            exams = listOf(
                Exam(
                    id = "exam-2",
                    title = "Englisch",
                    startsAtEpochMillis = examStart
                )
            ),
            lessons = listOf(
                TimetableLesson(
                    id = "lesson-2",
                    title = "ENG · L24B",
                    startsAtEpochMillis = lessonStart,
                    endsAtEpochMillis = lessonEnd
                )
            ),
            events = emptyList(),
            zoneId = zone
        )

        assertTrue(collisions.isEmpty())
    }

    @Test
    fun canDisableEventCollisions() {
        val examStart = LocalDate.now(zone).plusDays(2)
            .atTime(10, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val allDayStart = LocalDate.now(zone).plusDays(2)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val allDayEnd = LocalDate.now(zone).plusDays(3)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val collisions = detectExamCollisions(
            exams = listOf(
                Exam(
                    id = "exam-3",
                    title = "Geschichte",
                    startsAtEpochMillis = examStart
                )
            ),
            lessons = emptyList(),
            events = listOf(
                SchoolEvent(
                    id = "event-2",
                    title = "Sporttag",
                    type = SchoolEventType.SCHOOL,
                    startsAtEpochMillis = allDayStart,
                    endsAtEpochMillis = allDayEnd,
                    isAllDay = true
                )
            ),
            zoneId = zone,
            rules = CollisionRules(includeEventCollisions = false)
        )

        assertTrue(collisions.isEmpty())
    }

    @Test
    fun onlyDifferentSubjectRuleCanBeDisabled() {
        val examStart = LocalDate.now(zone).plusDays(2)
            .atTime(9, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonStart = LocalDate.now(zone).plusDays(2)
            .atTime(8, 45)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val lessonEnd = LocalDate.now(zone).plusDays(2)
            .atTime(9, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val exam = Exam(
            id = "exam-4",
            title = "Staatskunde",
            subject = "EGSP",
            startsAtEpochMillis = examStart
        )
        val lesson = TimetableLesson(
            id = "lesson-4",
            title = "EGSP · I24B · SutPe",
            startsAtEpochMillis = lessonStart,
            endsAtEpochMillis = lessonEnd
        )

        val defaultCollisions = detectExamCollisions(
            exams = listOf(exam),
            lessons = listOf(lesson),
            events = emptyList(),
            zoneId = zone
        )
        val strictCollisions = detectExamCollisions(
            exams = listOf(exam),
            lessons = listOf(lesson),
            events = emptyList(),
            zoneId = zone,
            rules = CollisionRules(onlyDifferentSubject = false)
        )

        assertTrue(defaultCollisions.isEmpty())
        assertEquals(1, strictCollisions.size)
        assertEquals(CollisionSource.LESSON, strictCollisions.first().source)
    }

    @Test
    fun shortSubjectCodeDoesNotHideOverlappingLessonsViaSubstringOrMetadata() {
        val at = LocalDate.of(2026, 12, 8).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val exam = Exam(id = "it-exam", title = "Informatik", subject = "IT", startsAtEpochMillis = at)
        val lessons = listOf(
            "other-title" to "Politik · I24B · AaaBb",
            "other-metadata" to "FR · IT · B24",
            "other-raw-metadata" to "FR_IT_B24",
            "same-subject" to "ＩＴ · I24B · AaaBb",
            "same-raw-subject" to "IT_I24B_B24",
            "same-subject-plain" to "Einführung IT (B24)"
        ).map { (id, title) ->
            TimetableLesson(id = id, title = title, startsAtEpochMillis = at - 60000, endsAtEpochMillis = at + 60000)
        }

        val collisions = detectExamCollisions(listOf(exam), lessons, emptyList(), zone)

        assertEquals(setOf("other-title", "other-metadata", "other-raw-metadata"), collisions.map { it.sourceId }.toSet())
    }

    @Test
    fun multiwordSubjectsMatchExactWordsAcrossPunctuation() {
        val at = LocalDate.of(2026, 12, 8).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val exam = Exam(id = "media-exam", title = "Gestaltung", subject = "Digitale Medien", startsAtEpochMillis = at)
        val lessons = listOf(
            "same" to "Digitale-Medien · I24B · B24",
            "different" to "Digitale Medienkunde · I24B · B24"
        ).map { (id, title) ->
            TimetableLesson(id = id, title = title, startsAtEpochMillis = at - 60000, endsAtEpochMillis = at + 60000)
        }

        val collisions = detectExamCollisions(listOf(exam), lessons, emptyList(), zone)

        assertEquals(listOf("different"), collisions.map { it.sourceId })
    }

    @Test
    fun onlyRealExamLabelsSuppressLessonCollisions() {
        val at = LocalDate.of(2026, 12, 8).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val exam = Exam(id = "it-exam", title = "Informatik", subject = "IT", startsAtEpochMillis = at)
        val lessons = listOf(
            "ordinary-word" to "Politik – Protestbewegungen",
            "teacher-name" to "Deutsch · I24B · Test",
            "raw-metadata" to "Soziologie_I24B_Exam",
            "real-slot" to "Mathematik Prüfung",
            "real-structured-slot" to "Nachpruefung · I24B · B23",
            "real-test-slot" to "FR-Test · I24B · B23"
        ).map { (id, title) ->
            TimetableLesson(id = id, title = title, startsAtEpochMillis = at - 60000, endsAtEpochMillis = at + 60000)
        }

        val collisions = detectExamCollisions(listOf(exam), lessons, emptyList(), zone)

        assertEquals(setOf("ordinary-word", "teacher-name", "raw-metadata"), collisions.map { it.sourceId }.toSet())
    }

    @Test
    fun exactTimeOverlapIgnoresAllDayEvents() {
        val examStart = LocalDate.now(zone).plusDays(4)
            .atTime(11, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val allDayStart = LocalDate.now(zone).plusDays(4)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val allDayEnd = LocalDate.now(zone).plusDays(5)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val collisions = detectExamCollisions(
            exams = listOf(
                Exam(
                    id = "exam-5",
                    title = "Deutsch",
                    startsAtEpochMillis = examStart
                )
            ),
            lessons = emptyList(),
            events = listOf(
                SchoolEvent(
                    id = "event-5",
                    title = "Ferientag",
                    type = SchoolEventType.HOLIDAY,
                    startsAtEpochMillis = allDayStart,
                    endsAtEpochMillis = allDayEnd,
                    isAllDay = true
                )
            ),
            zoneId = zone,
            rules = CollisionRules(requireExactTimeOverlap = true)
        )

        assertTrue(collisions.isEmpty())
    }
}
