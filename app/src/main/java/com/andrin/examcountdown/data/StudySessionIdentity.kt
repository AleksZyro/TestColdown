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

internal fun countNewStudySessions(examId: String, planned: List<SchoolEvent>, existingIds: Set<String>): Int =
    scopeStudySessions(examId, planned).count { it.id !in existingIds }
