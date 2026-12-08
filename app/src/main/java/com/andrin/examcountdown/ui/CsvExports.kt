package com.andrin.examcountdown.ui

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.util.formatCountdown
import com.andrin.examcountdown.util.formatExamDate
import com.andrin.examcountdown.util.formatExamDateShort
import com.andrin.examcountdown.util.formatTimeRange

internal fun buildExamsCsv(exams: List<Exam>): String {
    val header = "Fach,Titel,Datum,Ort,Countdown"
    val rows = exams
        .sortedBy { it.startsAtEpochMillis }
        .map { exam ->
            listOf(
                exam.subject.orEmpty(),
                exam.title,
                formatExamDate(exam.startsAtEpochMillis),
                exam.location.orEmpty(),
                formatCountdown(exam.startsAtEpochMillis)
            ).joinToString(",") { csvEscape(it) }
        }
    return buildString {
        appendLine(header)
        rows.forEach { appendLine(it) }
    }
}

internal fun buildTimetableCsv(lessons: List<TimetableLesson>): String {
    val header = "Titel,Start,Ende,Uhrzeit,Ort,Verschoben,Raum geändert"
    val rows = lessons
        .sortedBy { it.startsAtEpochMillis }
        .map { lesson ->
            listOf(
                lesson.title,
                formatExamDateShort(lesson.startsAtEpochMillis),
                formatExamDateShort(lesson.endsAtEpochMillis),
                formatTimeRange(lesson.startsAtEpochMillis, lesson.endsAtEpochMillis),
                lesson.location.orEmpty(),
                if (lesson.isMoved) "Ja" else "Nein",
                if (lesson.isLocationChanged) "Ja" else "Nein"
            ).joinToString(",") { csvEscape(it) }
        }
    return buildString {
        appendLine(header)
        rows.forEach { appendLine(it) }
    }
}

private val spreadsheetPrefixes = setOf('=', '+', '-', '@', '＝', '＋', '－', '＠')

internal fun csvEscape(raw: String): String {
    val normalized = raw.replace("\r", " ").replace("\n", " ")
    val firstVisible = normalized.firstOrNull { char ->
        !char.isWhitespace() && !char.isISOControl() && Character.getType(char) != Character.FORMAT.toInt()
    }
    // CSV quotes delimit the cell but do not designate a spreadsheet text type.
    // A visible prefix also stays literal if an editor trims or re-opens the field.
    val value = if (firstVisible != null && firstVisible in spreadsheetPrefixes) "Text: " + normalized else normalized
    return "\"" + value.replace("\"", "\"\"") + "\""
}
