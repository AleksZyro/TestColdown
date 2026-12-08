# iCal: Serientermine

Die App importiert Termine, die der Kalender einzeln als `VEVENT` liefert. Sie
berechnet keine zusätzlichen Wiederholungen aus `RRULE` oder `RDATE` und keine
Ausnahmen aus `EXDATE` oder `EXRULE`. Ein Serientermin kann deshalb mit nur
seinem Starttermin erscheinen oder vom Originalkalender abweichen.
Bei Schulterminen können separat gelieferte Änderungen mit `RECURRENCE-ID` ihren
konkreten Termin ersetzen. Das ist keine vollständige Serienunterstützung.

Unter «Testen» beim Verbinden weist die App auf Serienregeln hin, wenn sie solche
in einem nicht abgesagten Kalendertermin findet. Die Verbindung kann trotzdem
erfolgreich sein. Vergleiche Serientermine mit dem Originalkalender oder verwende
einen Export, der die Termine einzeln enthält. Der Verbindungstest speichert
diesen Hinweis nicht und ändert weder den Import noch die Synchronisierung.
