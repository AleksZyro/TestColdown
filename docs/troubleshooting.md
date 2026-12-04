# Troubleshooting

## Schwarzer Emulator
1. AVD im Android Device Manager auswählen.
2. `Cold Boot Now` ausführen.
3. Falls weiterhin schwarz: Grafikmodus auf `Software` stellen.
4. Emulator neu starten.

## iCal-Sync schlägt fehl
- Prüfen, ob die URL mit `https://` beginnt.
- Internetverbindung prüfen.
- Bei `HTTP 410`: Link in schulNetz neu erstellen.
- Bei `HTTP 401/403`: Zugriffsrechte prüfen oder neuen Link erzeugen.
- Bei `HTTP 304`: Kein Fehler, es wurden nur keine Änderungen gefunden.

## Keine Events importiert
- In der Kalender-Konfiguration `Events zusätzlich importieren` aktivieren.
- Danach erneut synchronisieren.

## Erststart erscheint erneut
- Ohne Schulkalender: Wenn die Einrichtung erscheint, tippe auf `Später`. Unter `Prüfungen → Neue Prüfung` kannst du Termine manuell erfassen.
- Mit Schulkalender: Öffne bei Bedarf `Optionen → Kalender → Kalender verbinden`. Teste den Link und schliesse die Einrichtung mit `Fertig` ab.

## Benachrichtigungen kommen nicht
- Unter `Optionen → Kalender → Erinnerungen` auf `Test senden` tippen. Android-Benachrichtigungen erlauben, wenn die Systemabfrage erscheint.
- Dort auch die stillen Zeiten prüfen.
- Bei der Prüfung `Benachrichtigung aktiv` einschalten und mindestens eine Vorlaufzeit wählen. Eine exakte Erinnerungszeit ist zusätzlich möglich und muss vor der Prüfung liegen.
- Vergangene Erinnerungszeiten werden nicht neu geplant. Android kann die Zustellung verzögern.
