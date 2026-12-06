package com.andrin.examcountdown.ui.tabs

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.util.SchoolTime
import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal const val SUBJECT_FILTER_ALL = "Alle Fächer"

internal enum class ExamWindowFilter(val title: String, val maxDaysAhead: Int?) {
    ALL("Alle", null), NEXT_7("7 Tage", 7), NEXT_30("30 Tage", 30), NEXT_90("90 Tage", 90)
}

internal enum class ExamSortMode(val title: String) {
    NEXT_FIRST("Nächste"), LATEST_FIRST("Späteste"), SUBJECT_AZ("Fach A-Z"), TITLE_AZ("Titel A-Z")
}

internal data class ExamFilters(
    val query: String = "",
    val subject: String = SUBJECT_FILTER_ALL,
    val window: ExamWindowFilter = ExamWindowFilter.ALL,
    val sort: ExamSortMode = ExamSortMode.NEXT_FIRST
)

internal data class ExamWorkload(val next7: Int, val next30: Int)

private fun schoolWindowEnd(now: Long, days: Int, zone: ZoneId): Long =
    Instant.ofEpochMilli(now).atZone(zone).plusDays(days.toLong()).toInstant().toEpochMilli()

internal fun examWorkload(exams: List<Exam>, now: Long): ExamWorkload {
    val in7Days = schoolWindowEnd(now, 7, SchoolTime.schoolZone)
    val in30Days = schoolWindowEnd(now, 30, SchoolTime.schoolZone)
    return ExamWorkload(
        exams.count { it.startsAtEpochMillis in now..in7Days },
        exams.count { it.startsAtEpochMillis in now..in30Days }
    )
}

internal data class ExamSearchDetails(val title: String, val subject: String?)

private val searchWordSeparator = Regex("[\\s\\p{Z}]+")
private val searchDiacritics = Regex("\\p{M}+")

private val germanUmlaut = Regex("([aou])\u0308")

private data class ExamSearchForms(val folded: String, val expanded: String) {
    fun includes(term: ExamSearchForms): Boolean =
        folded.contains(term.folded) || expanded.contains(term.expanded)
}

private fun searchForms(text: String): ExamSearchForms {
    val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace("ß", "ss")
    return ExamSearchForms(
        folded = decomposed.replace(searchDiacritics, ""),
        expanded = germanUmlaut.replace(decomposed) { "${it.groupValues[1]}e" }
            .replace(searchDiacritics, "")
    )
}

internal fun filterExams(
    exams: List<Exam>,
    details: Map<String, ExamSearchDetails>,
    filters: ExamFilters,
    now: Long,
    zone: ZoneId = SchoolTime.schoolZone
): List<Exam> {
    val searchTerms = filters.query.split(searchWordSeparator).map(::searchForms).filter { it.folded.isNotEmpty() }
    val end = filters.window.maxDaysAhead?.let { schoolWindowEnd(now, it, zone) }
    fun title(exam: Exam) = (details[exam.id]?.title ?: exam.title).lowercase(Locale.ROOT)
    fun subject(exam: Exam) = (details[exam.id]?.subject ?: exam.subject).orEmpty()
    val result = exams.filter { exam ->
        val matchesSubject = filters.subject == SUBJECT_FILTER_ALL ||
            subject(exam).equals(filters.subject, ignoreCase = true)
        if (!matchesSubject || (end != null && exam.startsAtEpochMillis !in now..end)) {
            return@filter false
        }
        if (searchTerms.isEmpty()) return@filter true
        val fields = listOf(subject(exam), title(exam), exam.location.orEmpty()).map(::searchForms)
        searchTerms.all { term -> fields.any { field -> field.includes(term) } }
    }
    return when (filters.sort) {
        ExamSortMode.NEXT_FIRST -> result.sortedBy { it.startsAtEpochMillis }
        ExamSortMode.LATEST_FIRST -> result.sortedByDescending { it.startsAtEpochMillis }
        ExamSortMode.SUBJECT_AZ -> sortBySchoolLabel(result, ::subject, ::title)
        ExamSortMode.TITLE_AZ -> sortBySchoolLabel(result, ::title, ::subject)
    }
}

private fun sortBySchoolLabel(
    exams: List<Exam>,
    primary: (Exam) -> String,
    secondary: (Exam) -> String
): List<Exam> {
    // Keep school ordering stable even if the device uses another language.
    val labels = Collator.getInstance(Locale.forLanguageTag("de-CH")).apply {
        strength = Collator.PRIMARY
    }
    return exams.sortedWith(
        compareBy<Exam, String>(labels, primary)
            .then(compareBy<Exam, String>(labels, secondary))
            .thenBy { it.startsAtEpochMillis }
            .thenBy { it.id }
    )
}

/** Reveal the saved exam without removing filters it already satisfies. */
internal fun filtersRevealingExam(
    exam: Exam,
    details: Map<String, ExamSearchDetails>,
    filters: ExamFilters,
    now: Long,
    zone: ZoneId = SchoolTime.schoolZone
): ExamFilters {
    val defaults = ExamFilters(sort = filters.sort)
    fun includes(only: ExamFilters) = filterExams(listOf(exam), details, only, now, zone).isNotEmpty()
    return filters.copy(
        query = filters.query.takeIf { includes(defaults.copy(query = it)) }.orEmpty(),
        subject = filters.subject.takeIf { includes(defaults.copy(subject = it)) } ?: SUBJECT_FILTER_ALL,
        window = filters.window.takeIf { includes(defaults.copy(window = it)) } ?: ExamWindowFilter.ALL
    )
}

/** The spotlight is chronological even when the remaining list is sorted by subject or title. */
internal fun nextUpcomingExam(exams: List<Exam>, now: Long): Exam? =
    exams.filter { it.startsAtEpochMillis >= now }
        .minWithOrNull(compareBy<Exam> { it.startsAtEpochMillis }.thenBy { it.id })


internal fun examSpotlightHeading(visibleExam: Exam, nextOverall: Exam?): String =
    if (visibleExam.id == nextOverall?.id) "Nächste Prüfung" else "Nächste Prüfung im Filter"
