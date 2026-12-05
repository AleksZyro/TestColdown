package com.andrin.examcountdown.data

// VALARM and other nested components can have their own DESCRIPTION.
// Only direct VEVENT properties belong to the event displayed in the app.
internal fun directIcalEventLines(lines: Iterable<String>): Sequence<String> = sequence {
    var inEvent = false
    var nestedDepth = 0
    for (line in lines) {
        when {
            line == "BEGIN:VEVENT" -> {
                inEvent = true
                nestedDepth = 0
                yield(line)
            }
            line == "END:VEVENT" -> {
                inEvent = false
                nestedDepth = 0
                yield(line)
            }
            !inEvent -> yield(line)
            line.startsWith("BEGIN:", ignoreCase = true) -> nestedDepth++
            nestedDepth == 0 -> yield(line)
            line.startsWith("END:", ignoreCase = true) -> nestedDepth--
        }
    }
}
