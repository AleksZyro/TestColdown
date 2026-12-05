# TestColdown · Prüfungs-Countdown für Android

Plane Prüfungen und Erinnerungen, behalte deinen Stundenplan im Blick und berechne deine Noten. Du kannst Prüfungen von Hand erfassen oder einen Schulkalender per iCal verbinden.

**Android 8+ · separate Test-App · Beta 15**

[**Beta 15 APK herunterladen (23,7 MB)**](https://testcoldown-work-30min.andrin875272.chatgpt.site/releases/ExamCountdown-test-v1.6.15-beta.15.apk) · [App-Ansichten](https://testcoldown-work-30min.andrin875272.chatgpt.site/#ansichten) · [Kurzanleitung](docs/kurzanleitung-schueler.md)

> **Schon eine ältere Testversion installiert?** [Sichere zuerst deine Daten](#installation-auf-android). Beim Wechsel von Beta 14 ist das Testzertifikat anders.

## Schnellstart ohne Schulkalender

1. Installiere die [Android-Testversion](#installation-auf-android). Wenn du bereits eine frühere Beta nutzt, sichere zuerst deine Daten.
2. Wenn die Kalendereinrichtung erscheint, tippe auf `Später`. Öffne unten `Prüfungen` und tippe auf `Neue Prüfung`.
3. Lege eine Beispielprüfung mit Titel, Datum und Uhrzeit an. Schalte bei Bedarf `Benachrichtigung aktiv` ein, wähle eine Vorlaufzeit und tippe auf `Speichern`.

Auf Android 13 oder neuer kannst du unter `Optionen → Kalender → Erinnerungen → Test senden` die Benachrichtigungen bei Bedarf erlauben und den Empfang prüfen.

## So sieht TestColdown aus

<img src="docs/screenshots/beta15-pruefungen.png" width="280" alt="TestColdown Beta 15: Beispielprüfung Lineare Funktionen mit Countdown und Lernplanung">

*Prüfungsübersicht der Beta 15 mit Beispieldaten. [Weitere App- und Widget-Ansichten](https://testcoldown-work-30min.andrin875272.chatgpt.site/#ansichten).*

## Funktionen

- **Prüfungen:** Termine erfassen, filtern und sortieren; nächste Prüfung, Countdown und Lernplanung im Blick behalten.
- **Plan und Agenda:** Unterricht, Räume und Termine als Liste, Woche oder Kalender sehen.
- **Noten:** Schnitt, Zielnote und Punkte berechnen.
- **Erinnerungen und Widgets:** Prüfungsbenachrichtigungen planen und den nächsten Termin auf dem Startbildschirm sehen.
- **Kalender und Daten:** Schulkalender optional per iCal synchronisieren, Prüfungen als CSV/PDF exportieren und App-Daten sichern.

## Installation auf Android

Für neue Installationen ist die [**feste Beta 15**](https://github.com/Momik-jpg/TestColdown/releases/tag/test-v1.6.15-beta.15) der richtige Einstieg. Die Einstellungen findest du in der unteren Leiste unter `Optionen`.

1. Bei vorhandener Test-App zuerst unter `Optionen → Daten` eine Sicherung exportieren und aufbewahren.
2. Die [feste Beta-15-APK](https://testcoldown-work-30min.andrin875272.chatgpt.site/releases/ExamCountdown-test-v1.6.15-beta.15.apk) herunterladen. Alternativ: [Download-Seite](https://testcoldown-work-30min.andrin875272.chatgpt.site/#installation).
3. APK öffnen. Falls Android danach fragt, für den verwendeten Browser die Installation erlauben.
4. Das Zertifikat der veröffentlichten APK in den Versionsdaten prüfen. Ein direktes Update benötigt dasselbe Zertifikat. Falls das Zertifikat verschieden ist, die alte Test-App erst nach dem Export deinstallieren. **Eine Deinstallation löscht lokale Daten.** Danach installieren und die Sicherung importieren.

> **Von Beta 14 auf Beta 15:** Die Testzertifikate sind verschieden. Exportiere zuerst unter `Optionen → Daten → Sicherung exportieren` eine Sicherung und bewahre sie auf. Erst danach Beta 14 deinstallieren, Beta 15 installieren und die Sicherung importieren. Der persönliche iCal-Abolink ist auch in einer passwortgeschützten Sicherung nicht enthalten. Halte ihn vor der Deinstallation privat bereit oder rufe ihn erneut im Schulportal ab. Gib ihn nach der Neuinstallation unter `Optionen → Kalender → Kalender verbinden` wieder ein.

Version `1.6.15-beta.15`, Code 38, Paket `com.andrin.examcountdown.preview`, Android 8+. Ein direktes Update benötigt dieselbe Paketkennung und dasselbe Zertifikat. Die Test-App ist unabhängig von der Produktions-App.

Die [Versionshinweise zur Beta 15](https://github.com/Momik-jpg/TestColdown/releases/tag/test-v1.6.15-beta.15) enthalten Quellstand, Prüfsumme und Hinweise zum Wechsel von einer älteren Beta. Ältere Vorabversionen bleiben als Archiv verfügbar.

## Vorschau selbst bauen

```bash
./gradlew :app:testDebugUnitTest :app:lintPreview :app:assemblePreview --no-daemon
```

Die separate Test-APK liegt unter `.build/app/outputs/apk/preview/app-preview.apk`. Der Testschlüssel ersetzt keine mit dem Produktionsschlüssel signierte App.

## Ersteinrichtung
Ohne Kalender folge dem [Schnellstart](#schnellstart-ohne-schulkalender).

Öffne unten `Optionen → Kalender → Kalender verbinden`, füge deinen Abolink bei `iCal-URL 1` ein und tippe auf `Importieren`. Im Erststartdialog kannst du stattdessen `Weiter` → `Testen` → `Weiter` → `Fertig` wählen. [Anleitung für schulNetz](docs/ical-link-anleitung-mit-bild.md).

## Erinnerungen
- Wähle bei aktivierten Benachrichtigungen mindestens eine Vorlaufzeit pro Prüfung. Ein exakter Zeitpunkt vor Prüfungsbeginn ist zusätzlich möglich.
- Stille Zeiten und die Testnachricht findest du unter `Optionen → Kalender → Erinnerungen`.

## Sicherheit und Datenschutz
- Vollständige Hinweise: [Datenschutz](PRIVACY.md), auch offline in der App.
- iCal-Links werden lokal verschlüsselt gespeichert.
- Es werden nur `https`-Links akzeptiert.
- Sensible URL-Daten werden in Fehlermeldungen redigiert.
- Grosse iCal-Antworten werden begrenzt.
- Optionaler App-Schutz per PIN und Biometrie.
- Optionaler Screenshot-Schutz über `FLAG_SECURE`.

## Entwicklung
### Voraussetzungen
- JDK 17
- Android SDK (Compile/Target SDK 34)

### Wichtige Befehle
```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew :app:lintDebug
```

### Signierter Release-Build (AAB)
1. `keystore.properties.example` nach `keystore.properties` kopieren.
2. Keystore-Werte eintragen.
3. Build starten:
   ```bash
   ./gradlew bundlePlayRelease
   ```
4. Ergebnis: `dist/ExamCountdown-release.aab`

## Dokumentation
- Barrierefreie Bedienung: [Schrift, Kontrast, TalkBack und Widgets](docs/accessibility.md)
- Lizenzen: [Bibliotheken und Nachweise](THIRD_PARTY_NOTICES.md)
- Fantasy-Illustrationen: [Herkunft und Nutzung](docs/graphics-provenance.md)
- Lernwelt-Design, Bedienung und Prüfungen: `docs/study-world-overhaul.md`
- Schüler-Kurzanleitung: `docs/kurzanleitung-schueler.md`
- iCal-Link-Anleitung mit Bild: `docs/ical-link-anleitung-mit-bild.md`
- Troubleshooting: `docs/troubleshooting.md`
- School-Ready Betrieb/QA: `docs/school-ready.md`
- No-Regression-Checkliste: `docs/no-regression-checkliste.md`

<details>
<summary>Ältere Beta-Dokumentation</summary>

[Gestaltung und Menü Beta 11](docs/beta11-coherent-design.md) · [Kalenderstart und Abnahme Beta 10](docs/beta10-calendar-start.md) · [Notenrechner Beta 9](docs/beta9-calculator-feedback.md) · [Lernwelt Beta 8](docs/immersive-learning-world-beta8.md) · [Widget-Vorschauen](docs/widget-overhaul.md) · [Bedienprüfung](docs/usability-polish.md)

</details>

## Lizenz

Neue eigene Ergänzungen ab Beta 12: [Nutzungslizenz](LICENSE) mit Verboten gegen Verkauf, Werbung, Betrug und Datensammlung durch Anbieter. Kostenlose private und Bildungsnutzung ist erlaubt.

[Genauer Umfang](docs/license-scope.md): Frühere MIT-Rechte und Bibliothekslizenzen bleiben bestehen. Der Quellcode ist einsehbar; die neuen Einschränkungen entsprechen keiner OSI-Open-Source-Lizenz.
