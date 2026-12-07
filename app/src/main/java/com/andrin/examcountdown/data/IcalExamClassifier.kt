package com.andrin.examcountdown.data

import java.text.Normalizer
import java.util.Locale

internal fun looksLikeGenericIcalExam(summary: String, description: String?): Boolean {
    // The UID is a provider identifier, and a room name is not a category.
    // A clear title wins over incidental language in a description.
    val titleWords = keywordTokens(summary)
    if (titleWords.any { it in excludedEventWords }) return false
    if (titleWords.any(::isExamKeyword)) return true

    val detailWords = keywordTokens(description.orEmpty())
    return detailWords.none { it in excludedEventWords } && detailWords.any(::isExamKeyword)
}

private val eventWord = Regex("""[\p{L}\p{N}][\p{L}\p{M}\p{N}]*""")
private val examWords = setOf(
    "prüfung", "pruefung", "prüfungen", "pruefungen", "test", "tests", "klausur", "exam", "exams",
    "quiz", "lernkontrolle", "matura", "probe", "prüfungstermin", "pruefungstermin", "assessment",
    "nachprüfung", "nachpruefung", "aufnahmeprüfung", "aufnahmepruefung", "kurzprüfung", "kurzpruefung",
    "kontrolle"
)
private val excludedEventWords = setOf(
    "lektion", "unterricht", "stunde", "stundenplan", "termin", "event", "anlass", "sprechstunde",
    "abgabe", "ferien", "urlaub", "ausflug", "meeting"
)

private fun keywordTokens(text: String): List<String> =
    eventWord.findAll(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT))
        .map { it.value }
        .toList()

private fun isExamKeyword(word: String): Boolean =
    word in examWords ||
        // Common compounds such as Mathematikprüfung still denote exams.
        // Do not apply a generic suffix rule to "test" (e.g. Protest).
        ((word.endsWith("prüfung") || word.endsWith("pruefung")) &&
            !word.endsWith("überprüfung") && !word.endsWith("ueberpruefung"))
