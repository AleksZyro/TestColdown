package com.andrin.examcountdown.data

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
