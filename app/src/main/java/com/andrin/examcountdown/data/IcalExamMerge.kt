package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.Exam

private data class IcalExamSlot(val subject: String, val title: String, val startsAt: Long)

internal fun mergeIcalExams(items: List<Exam>): List<Exam> {
    val slotsById = mutableMapOf<String, IcalExamSlot>()
    val bySlot = linkedMapOf<IcalExamSlot, MutableList<Exam>>()
    for (item in items) {
        val slot = IcalExamSlot(item.subject.orEmpty().trim().lowercase(), item.title.trim().lowercase(), item.startsAtEpochMillis)
        val otherSlot = slotsById.putIfAbsent(item.id, slot)
        // An ID reused at a different time is not evidence for this exam's room.
        if (otherSlot != null && otherSlot != slot) continue
        bySlot.getOrPut(slot, ::mutableListOf).add(item)
    }

    return bySlot.values.map { copies ->
        val first = copies.first()
        if (!first.location.isNullOrBlank()) return@map first
        val rooms = copies.mapNotNull { it.location?.trim()?.takeIf(String::isNotEmpty) }
            .distinctBy { it.lowercase() }
        // Keep identity, order and reminders from the first source. Don't
        // guess a room when the two sources disagree on its value.
        rooms.singleOrNull()?.let { first.copy(location = it) } ?: first
    }.sortedBy { it.startsAtEpochMillis }
}
