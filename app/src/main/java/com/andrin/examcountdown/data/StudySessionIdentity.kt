package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.SchoolEvent
import java.security.MessageDigest

/** Scope planned sessions to their exam without rewriting existing manual calendar events. */
internal fun scopeStudySessions(examId: String, sessions: List<SchoolEvent>): List<SchoolEvent> {
    if (sessions.isEmpty()) return emptyList()
    val scope = MessageDigest.getInstance("SHA-256").digest(examId.toByteArray(Charsets.UTF_8))
        .joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
    return sessions.map { session ->
        session.copy(id = "manual-study:exam:$scope:${session.startsAtEpochMillis}:${session.endsAtEpochMillis}")
    }.distinctBy { it.id }
}

internal data class StudyCalendarPreview(
    val newCount: Int,
    val possibleLegacyOverlapCount: Int
)

private val legacyStudyId = Regex("manual-study:[0-9]+:[0-9]+")

internal fun previewStudyCalendar(
    examId: String,
    planned: List<SchoolEvent>,
    calendar: List<SchoolEvent>
): StudyCalendarPreview {
    val existingIds = calendar.mapTo(HashSet()) { it.id }
    val newSessions = scopeStudySessions(examId, planned).filter { it.id !in existingIds }
    val legacySlots = calendar.asSequence()
        .filter { legacyStudyId.matches(it.id) }
        .map { it.startsAtEpochMillis to it.endsAtEpochMillis }
        .toHashSet()
    // A legacy slot has no exam identity. Warn, but do not merge, move or
    // suppress it as it may belong to a different exam with the same time.
    return StudyCalendarPreview(
        newCount = newSessions.size,
        possibleLegacyOverlapCount = newSessions.count {
            (it.startsAtEpochMillis to it.endsAtEpochMillis) in legacySlots
        }
    )
}
