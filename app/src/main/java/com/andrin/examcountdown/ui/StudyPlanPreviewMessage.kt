package com.andrin.examcountdown.ui

/** Uses current calendar state for preview only; the transaction rechecks on save. */
internal fun studyPlanPreviewMessage(possible: Int?, requested: Int?, new: Int?): String? = when {
    possible == null || new == null -> null
    possible == 0 -> "Aktuell würden keine Lern-Sessions vor der Prüfung entstehen."
    requested != null && possible < requested ->
        "Es passen nur $possible von $requested Sessions in den Zeitraum."
    new == 0 -> "Diese Lern-Sessions stehen schon im Kalender."
    new == 1 && possible > 1 -> "1 Termin ist neu. Bestehende Lern-Sessions bleiben unverändert."
    new < possible -> "$new Termine sind neu. Bestehende Lern-Sessions bleiben unverändert."
    new == 1 -> "Es wird 1 Lern-Session erstellt."
    else -> "Es werden $new Lern-Sessions erstellt."
}
