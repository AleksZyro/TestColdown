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

private fun keywordTokens(text: String): List<String> {
    val words = eventWord.findAll(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT))
        .map { it.value }
        .toList()
    // The neutral keyword Termin is not on its own proof of an exam.
    // Only fold its known exam compound, e.g. Prüfungs-Termin.
    return buildList {
        var index = 0
        while (index < words.size) {
            val word = words[index++]
            if ((word == "prüfungs" || word == "pruefungs") && words.getOrNull(index) == "termin") {
                add(word + words[index++])
            } else {
                add(word)
            }
        }
    }
}

private fun isExamKeyword(word: String): Boolean {
    if (word in examWords) return true
    // Subjects can occur as singular or plural compounds. Inspections are
    // not exams, and "test" must not become a suffix rule (e.g. Protest).
    val singular = if (word.endsWith("prüfungen") || word.endsWith("pruefungen")) word.dropLast(2) else word
    return (singular.endsWith("prüfung") || singular.endsWith("pruefung")) &&
        !singular.endsWith("überprüfung") && !singular.endsWith("ueberpruefung")
}
