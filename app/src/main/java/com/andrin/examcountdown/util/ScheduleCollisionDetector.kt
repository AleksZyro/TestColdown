package com.andrin.examcountdown.util

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.TimetableLesson
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId

enum class CollisionSource {
    LESSON,
    EVENT
}

data class CollisionRules(
    val includeLessonCollisions: Boolean = true,
    val includeEventCollisions: Boolean = true,
    val onlyDifferentSubject: Boolean = true,
    val requireExactTimeOverlap: Boolean = false
)

data class ExamCollision(
    val examId: String,
    val examTitle: String,
    val examStartsAtEpochMillis: Long,
    val source: CollisionSource,
    val sourceId: String,
    val sourceTitle: String,
    val sourceStartsAtEpochMillis: Long,
    val sourceEndsAtEpochMillis: Long,
    val sourceIsAllDay: Boolean
)

fun detectExamCollisions(
    exams: List<Exam>,
    lessons: List<TimetableLesson>,
    events: List<SchoolEvent>,
    zoneId: ZoneId = ZoneId.of("Europe/Zurich"),
    rules: CollisionRules = CollisionRules()
): List<ExamCollision> {
    if (exams.isEmpty()) return emptyList()

    val collisions = mutableListOf<ExamCollision>()

    exams.forEach { exam ->
        val examAt = exam.startsAtEpochMillis
        if (examAt <= 0L) return@forEach

        if (rules.includeLessonCollisions) {
            lessons.forEach { lesson ->
                val hasValidRange = lesson.endsAtEpochMillis > lesson.startsAtEpochMillis
                val overlaps = hasValidRange && examAt in lesson.startsAtEpochMillis until lesson.endsAtEpochMillis
                if (overlaps && !looksLikeExamSlotLabel(lesson.title) &&
                    (!rules.onlyDifferentSubject || !isLikelySameSubjectLesson(exam, lesson))
                ) {
                    collisions += ExamCollision(
                        examId = exam.id,
                        examTitle = exam.title,
                        examStartsAtEpochMillis = examAt,
                        source = CollisionSource.LESSON,
                        sourceId = lesson.id,
                        sourceTitle = lesson.title,
                        sourceStartsAtEpochMillis = lesson.startsAtEpochMillis,
                        sourceEndsAtEpochMillis = lesson.endsAtEpochMillis,
                        sourceIsAllDay = false
                    )
                }
            }
        }

        if (rules.includeEventCollisions) {
            events.forEach { event ->
                val conflicts = when {
                    event.isAllDay && rules.requireExactTimeOverlap -> false
                    event.isAllDay -> {
                        isAllDayConflict(
                            examAtMillis = examAt,
                            eventStartMillis = event.startsAtEpochMillis,
                            eventEndMillis = event.endsAtEpochMillis,
                            zoneId = zoneId
                        )
                    }
                    else -> examAt in event.startsAtEpochMillis until event.endsAtEpochMillis
                }

                if (conflicts) {
                    collisions += ExamCollision(
                        examId = exam.id,
                        examTitle = exam.title,
                        examStartsAtEpochMillis = examAt,
                        source = CollisionSource.EVENT,
                        sourceId = event.id,
                        sourceTitle = event.title,
                        sourceStartsAtEpochMillis = event.startsAtEpochMillis,
                        sourceEndsAtEpochMillis = event.endsAtEpochMillis,
                        sourceIsAllDay = event.isAllDay
                    )
                }
            }
        }
    }

    return collisions
        .distinctBy { collision ->
            "${collision.examId}|${collision.source}|${collision.sourceId}|${collision.sourceStartsAtEpochMillis}|${collision.sourceEndsAtEpochMillis}"
        }
        .sortedWith(
            compareBy<ExamCollision>(
                { it.examStartsAtEpochMillis },
                { it.examTitle.lowercase() },
                { it.source.ordinal },
                { it.sourceStartsAtEpochMillis }
            )
        )
}

private val subjectWord = Regex("""[\p{L}\p{N}][\p{L}\p{M}\p{N}]*""")

private fun subjectWords(text: String): List<String> =
    subjectWord.findAll(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase())
        .map { it.value }
        .toList()

private fun structuredLabelEnd(title: String): Int =
    title.indexOfFirst { it == '·' || it == '_' }

private fun isLikelySameSubjectLesson(exam: Exam, lesson: TimetableLesson): Boolean {
    val examSubject = subjectWords(exam.subject.orEmpty())
    if (examSubject.isEmpty()) return false

    // Imported lesson titles place the subject before class and teacher.
    // Accept the raw underscore-separated form too, but never match metadata.
    val delimiter = structuredLabelEnd(lesson.title)
    if (delimiter >= 0) {
        return subjectWords(lesson.title.substring(0, delimiter)) == examSubject
    }

    // Unstructured titles can still contain the subject as complete words.
    // A short code like IT is not evidence that Politik is the same subject.
    return subjectWords(lesson.title).windowed(examSubject.size).any { it == examSubject }
}

private val examSlotWords = setOf(
    "prüfung", "pruefung", "prüfungen", "pruefungen",
    "prüfungstermin", "pruefungstermin", "nachprüfung", "nachpruefung",
    "kurzprüfung", "kurzpruefung", "aufnahmeprüfung", "aufnahmepruefung",
    "exam", "exams", "test", "tests"
)

private fun looksLikeExamSlotLabel(text: String): Boolean {
    val end = structuredLabelEnd(text)
    val label = if (end >= 0) text.substring(0, end) else text
    return subjectWords(label).any { it in examSlotWords }
}

fun collisionsByExam(collisions: List<ExamCollision>): Map<String, List<ExamCollision>> {
    return collisions
        .groupBy { it.examId }
        .mapValues { (_, entries) ->
            entries.sortedWith(
                compareBy<ExamCollision>(
                    { it.source.ordinal },
                    { it.sourceStartsAtEpochMillis },
                    { it.sourceTitle.lowercase() }
                )
            )
        }
}

private fun isAllDayConflict(
    examAtMillis: Long,
    eventStartMillis: Long,
    eventEndMillis: Long,
    zoneId: ZoneId
): Boolean {
    if (eventEndMillis <= eventStartMillis) return false
    val examDate = Instant.ofEpochMilli(examAtMillis).atZone(zoneId).toLocalDate()
    val eventStartDate = Instant.ofEpochMilli(eventStartMillis).atZone(zoneId).toLocalDate()
    val eventEndDateExclusive = Instant.ofEpochMilli(eventEndMillis).atZone(zoneId).toLocalDate()
    return examDate >= eventStartDate && examDate < eventEndDateExclusive
}
