package com.andrin.examcountdown.data

import java.util.Locale

// VALARM and other nested components can have their own DESCRIPTION.
// Only direct VEVENT properties belong to the event displayed in the app.
// RFC 5545 component delimiters can use mixed case. Normalize the markers
// while preserving the spelling and case of property values.
internal fun directIcalEventLines(lines: Iterable<String>): Sequence<String> = sequence {
    var inEvent = false
    var nestedDepth = 0
    for (line in lines) {
        when {
            line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                inEvent = true
                nestedDepth = 0
                yield("BEGIN:VEVENT")
            }
            line.equals("END:VEVENT", ignoreCase = true) -> {
                inEvent = false
                nestedDepth = 0
                yield("END:VEVENT")
            }
            !inEvent -> yield(line)
            line.startsWith("BEGIN:", ignoreCase = true) -> nestedDepth++
            nestedDepth == 0 -> yield(line)
            line.startsWith("END:", ignoreCase = true) -> nestedDepth--
        }
    }
}

// Recognise schedule-affecting recurrence rules during a connection preview,
// without expanding dates or treating an already supplied occurrence as missing.
internal fun containsUnexpandedIcalRecurrences(lines: Iterable<String>): Boolean {
    var active = false
    var rule = false
    var cancelled = false
    for (line in directIcalEventLines(lines)) {
        when (line) {
            "BEGIN:VEVENT" -> {
                active = true
                rule = false
                cancelled = false
            }
            "END:VEVENT" -> {
                if (active && rule && !cancelled) return true
                active = false
            }
            else -> if (active) {
                val field = parseIcalContentLine(line) ?: continue
                when (field.key) {
                    "RRULE", "RDATE", "EXDATE", "EXRULE" -> rule = rule || field.value.isNotBlank()
                    "STATUS" -> cancelled = cancelled || field.value.trim().equals("CANCELLED", ignoreCase = true)
                }
            }
        }
    }
    return false
}

private data class IcalEventRevision(
    val lines: List<String>,
    val uid: String?,
    val sequence: Int?,
    val recurring: Boolean,
    val cancelled: Boolean,
    val start: IcalContentLine?,
    val end: IcalContentLine?,
    val duration: String?,
    val hasSummary: Boolean
)

private val recurrenceProperties = setOf("RRULE", "RDATE", "EXDATE", "EXRULE", "RECURRENCE-ID")

// Use SEQUENCE from RFC 5545 §3.8.7.4 for authored revisions of a standalone event.
// Leave equal sequence numbers and recurring sets in their existing order.
internal fun latestStandaloneIcalEventLines(
    lines: List<String>,
    validSchedule: (IcalContentLine, IcalContentLine?, String?) -> Boolean
): Sequence<String> = sequence {
    // No revision beyond the default zero can supersede a component in this feed.
    if (lines.none {
            (it.startsWith("SEQUENCE:", ignoreCase = true) || it.startsWith("SEQUENCE;", ignoreCase = true)) &&
                (parseIcalContentLine(it)?.value?.trim()?.toIntOrNull() ?: 0) > 0
        }) {
        yieldAll(directIcalEventLines(lines))
        return@sequence
    }
    val events = mutableListOf<IcalEventRevision>()
    var current: MutableList<String>? = null
    for (line in directIcalEventLines(lines)) {
        when (line) {
            "BEGIN:VEVENT" -> current = mutableListOf(line)
            "END:VEVENT" -> {
                current?.let { entry ->
                    entry.add(line)
                    val properties = entry.mapNotNull(::parseIcalContentLine)
                    val numbers = properties.filter { it.key == "SEQUENCE" }
                    val sequence = when (numbers.size) {
                        0 -> 0
                        1 -> numbers.single().value.trim().toIntOrNull()?.takeIf { it >= 0 }
                        else -> null
                    }
                    events.add(IcalEventRevision(
                        lines = entry,
                        uid = properties.lastOrNull { it.key == "UID" }?.value?.takeIf { it.isNotBlank() },
                        sequence = sequence,
                        recurring = properties.any { it.key in recurrenceProperties },
                        cancelled = properties.any {
                            it.key == "STATUS" && it.value.trim().equals("CANCELLED", ignoreCase = true)
                        },
                        start = properties.lastOrNull { it.key == "DTSTART" },
                        end = properties.lastOrNull { it.key == "DTEND" },
                        duration = properties.lastOrNull { it.key == "DURATION" }?.value,
                        hasSummary = properties.lastOrNull { it.key == "SUMMARY" }?.value?.isNotBlank() == true
                    ))
                }
                current = null
            }
            else -> current?.add(line)
        }
    }

    val latest = events.filter { it.uid != null }.groupBy { it.uid }.mapNotNull { (uid, versions) ->
        if (versions.size < 2 || versions.any { it.recurring || it.sequence == null }) return@mapNotNull null
        val highest = versions.maxOf { it.sequence ?: 0 }
        // An incomplete update must not remove an otherwise usable component.
        val usableLatest = versions.any { revision ->
            revision.sequence == highest && (revision.cancelled ||
                (revision.hasSummary && revision.start?.let {
                    validSchedule(it, revision.end, revision.duration)
                } == true))
        }
        if (!usableLatest) return@mapNotNull null
        uid to highest
    }.toMap()

    for (event in events) {
        val minimum = latest[event.uid]
        if (minimum == null || event.sequence == minimum) yieldAll(event.lines)
    }
}

internal data class IcalContentLine(
    val key: String,
    val value: String,
    val params: Map<String, String>
)

// RFC 5545 §3.1: ':' and ';' inside a quoted parameter are data,
// not delimiters. Never alter the spelling of text after the value separator.
internal fun parseIcalContentLine(line: String): IcalContentLine? {
    val separator = findUnquotedSeparator(line, ':')
    if (separator <= 0) return null
    val property = line.substring(0, separator)
    val key = property.substringBefore(';').uppercase(Locale.ROOT)
    val params = buildMap {
        var start = property.indexOf(';')
        while (start >= 0) {
            val next = findUnquotedSeparator(property, ';', start + 1)
            val field = property.substring(start + 1, if (next < 0) property.length else next)
            val equals = field.indexOf('=')
            if (equals > 0) {
                val name = field.substring(0, equals).uppercase(Locale.ROOT)
                put(name, field.substring(equals + 1).removeSurrounding("\""))
            }
            start = next
        }
    }
    return IcalContentLine(key, line.substring(separator + 1), params)
}

private fun findUnquotedSeparator(text: String, separator: Char, from: Int = 0): Int {
    var quoted = false
    for (index in from until text.length) {
        val char = text[index]
        if (char == '"') quoted = !quoted
        else if (!quoted && char == separator) return index
    }
    return -1
}

// RFC 5545 §3.3.11: consume an escaped backslash as a single pair before
// looking for a later escape. Keep unknown pairs literally for older feeds.
internal fun decodeIcalText(value: String): String = buildString(value.length) {
    var index = 0
    while (index < value.length) {
        val ch = value[index++]
        if (ch != '\\' || index == value.length) {
            append(ch)
            continue
        }
        val escaped = when (value[index]) {
            'n', 'N' -> '\n'
            '\\', ',', ';' -> value[index]
            else -> null
        }
        if (escaped == null) {
            append(ch)
        } else {
            append(escaped)
            index++
        }
    }
}.trim()

// Preserve IDs for existing records and reminders, including older feeds
// whose missing UID was replaced with a seed containing title and location.
internal fun legacyIcalIdentityText(value: String): String =
    value.replace("\\n", "\n")
        .replace("\\N", "\n")
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")
        .trim()
