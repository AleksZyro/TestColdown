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
