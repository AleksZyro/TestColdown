package com.andrin.examcountdown.ui

internal fun manualExamReminderError(
    enabled: Boolean,
    hasRelativeInput: Boolean,
    relativeLeadTimes: List<Long>,
    exactReminderAt: Long?,
    examStartsAt: Long,
    now: Long
): String? {
    return when {
        !enabled -> null
        hasRelativeInput && relativeLeadTimes.isEmpty() -> "Gib eine gültige Vorlaufzeit in Minuten ein."
        relativeLeadTimes.isEmpty() && exactReminderAt == null -> "Wähle mindestens eine Erinnerungszeit."
        exactReminderAt != null && exactReminderAt <= now -> "Erinnerungszeit liegt in der Vergangenheit"
        exactReminderAt != null && exactReminderAt >= examStartsAt -> "Erinnerung muss vor Prüfungsbeginn liegen"
        else -> null
    }
}
