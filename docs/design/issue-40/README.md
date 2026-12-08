# TestColdown: Prüfungsübersicht für Issue #40

**Designvorschlag, keine Änderung an der Android-App.** [Prototyp](prototype.html) herunterladen und lokal im Browser öffnen. Der Stand vom 4. Dezember 2026 und alle Prüfungen sind fiktiv. Der Prototyp hat keinen Kalenderzugriff und speichert nichts in der App.

![Prüfungsübersicht in Dunkel](screenshots/exam-list-dark.png)

[Helle Ansicht](screenshots/exam-list-light.png) · [320 CSS-Pixel bei 200 % Schrift](screenshots/exam-list-large-text.png)

## Entscheidung

Die Liste ist die Startansicht, nicht eine Sammlung gleich wichtiger Karten. Die nächste passende Prüfung bleibt eine reguläre Prüfungszeile und hebt sich mit blauem Hintergrund und Zeitangabe ab. Kein Grün. Unter dem Kopf steht die Anzahl anstehender Prüfungen mit Enddatum des Zeitfensters. Datum in einer festen Lesespalte, Titel als stärkste Zeile, danach Fach, Uhrzeit und Raum. Bei sehr schmaler Ansicht darf das Datum über den Titel rücken.

- **Kopf:** Plus als Hauptaktion, daneben Suche und Filter. Der bestehende Kalenderabgleich bleibt als eigene klar benannte Aktion erreichbar; er ist nicht Teil des Webentwurfs.
- **Filter:** Aktive Einschränkungen bleiben sichtbar und können einzeln entfernt werden. Eine leere Suche ist nicht dasselbe wie eine leere Prüfungsliste. Sortierung verändert nicht die Definition der nächsten Prüfung. Monatsabschnitte nur bei chronologischer Sortierung.
- **Detail:** Titel und Zeitangabe erscheinen oben. Fach, Datum, Zeit und Raum folgen als beschriftete Angaben in Lesereihenfolge. Vorhandene Lernplanung und Erinnerungen folgen darunter. Ändern und Löschen stehen im Aktionsmenü, soweit die Prüfungsquelle sie erlaubt. Bei einem Kalenderimport erklärt ein Texthinweis, welche Angaben aus dem Kalender kommen. Statusanzeigen kombinieren Text und Symbol.
- **Speichern:** Ist die neue Prüfung durch Suche oder Fachfilter ausgeblendet, erst den erfolgreichen Speichervorgang melden. «Prüfung anzeigen» entfernt nur die Einschränkungen, die diese Prüfung verbergen.
- **Stundenplan:** Direkt unter der 7-Tage-Zusammenfassung steht höchstens die nächste Lektion mit Wochentag, Uhrzeit und Fach. «Stundenplan öffnen» führt in die bestehende Ansicht. Fehlen Stundenplandaten, erhält die Zeile nur diesen Link. Die Prüfungen behalten ihre Reihenfolge. Dieser Teil ist spezifiziert und im Webprototyp noch nicht dargestellt.
- **Navigation:** Prüfungen, Stundenplan, Agenda, Notenrechner und Einstellungen bleiben in den bestehenden Tabs. Bei schmalen Fenstern kann der kompakte Name verwendet werden. Screenreader erhalten den vollständigen Namen. Nach «Zurück» aus einem Detail bleibt die bisherige Listenposition erhalten. Widgets bleiben in den Einstellungen erreichbar.

## Bausteine und Farben

| Rolle | Hell | Dunkel |
|---|---|---|
| Oberfläche | #FBFCFF | #151E31 |
| Text | #14223B | #F0F4FF |
| Sekundärtext | #465774 | #B8C6E1 |
| Akzent | #2049B7 | #A9C0FF |
| Blaue Markierung | #E9EFFF | #27395E |
| Trennlinie | #D8E0EF | #384661 |
| Eingabefeld-Rand | #687A99 | #788AA8 |
| Text auf Hauptaktion | #FFFFFF | #14223B |
| Warntext auf Oberfläche | #805900 | #F8C764 |
| Fehlertext auf Oberfläche | #A92B3B | #FF9AA5 |

- Startwerte für Compose: 16 dp Seitenabstand, 8–12 dp Zwischenraum, 8–12 dp Radius. Seitenfläche und Listenzeilen bleiben bei 0 dp Elevation. Dialoge heben sich mit 6 dp tonaler Elevation ab. Trennlinien strukturieren die Liste.
- Typografie: 28 sp für den Titel der Ansicht, 16 sp und halbfett für Prüfungstitel, 14 sp für Datum und Metadaten. Texte nicht abschneiden; Schriftvergrösserung geht vor Fixhöhen.
- Plus, Lupe, Filter und Zeilenmenü verwenden benannte Aktionen mit mindestens 48 dp Berührungsfläche. «Nächste», «Kein Treffer» und Konflikthinweise brauchen Text, nicht nur Farbe. Amber kennzeichnet prüfbare Warnungen wie Terminkollisionen. Rot kennzeichnet Fehler wie einen fehlgeschlagenen Import. Statussymbol und kurzer Text stehen zusammen. Die geplanten Warn- und Fehlerfarben erreichen auf der jeweiligen Oberfläche mindestens 6:1 Textkontrast.
- Eingabefelder erhalten einen eigenen, sichtbareren Rand: Die Feldgrenze braucht mindestens 3:1 Kontrast zum angrenzenden Hintergrund. Trennlinien zwischen Prüfungen bleiben dezent.

## Zustände

| Zustand | Erwartetes Verhalten |
|---|---|
| Noch keine Prüfungen | Zum Hinzufügen oder Kalenderverknüpfen einladen. |
| Keine Treffer | Aktive Filter zeigen; Suchtext oder Fach gezielt entfernen. |
| Kalenderabgleich läuft | Bestehende Liste zeigen. Status in Text ergänzen, keine Sperre für Lesen und Suchen. |
| Kalenderabgleich scheitert | Letzten verfügbaren Stand behalten, Ursache und Wiederholungsaktion getrennt zeigen. |
| Paralleltermine oder ungültige Kalenderdaten | Hinweis mit Text und Symbol; problematischen Termin nicht allein durch Farbe markieren. |
| Sehr grosse Schrift/Querformat | Reihen und Dialoginhalt umbrechen beziehungsweise scrollen. Speichern/Schliessen bleiben erreichbar. |

## Fokus und Bewegung

Die Reihenfolge folgt der Ansicht von oben nach unten. Nach Schliessen eines Dialogs kehrt der Fokus zur auslösenden Aktion zurück. Zeitangaben ändern sich ohne Fokuswechsel. Bei deaktivierten Systemanimationen entfällt die Bewegung zwischen Zuständen. Der Countdown blinkt nicht, und Statuswechsel haben standardmässig keinen Ton.

## Umsetzung in kleinen Compose-PRs

1. Aktuelle Ausgabe sichern; Licht/Dunkel-Tokens und wiederverwendbare Kopfaktionen einführen, ohne Datenflüsse zu verändern.
2. In der Prüfungsliste bestehende Auswahl, Suche und Sortierung beibehalten. Eine stabile Prüfungs-ID pro Zeile verwenden, auch wenn die Markierung wechselt. Datumsspalte, Lesereihenfolge und 7-Tage-Zusammenfassung ergänzen.
3. Stundenplan-Kurzzeile und Detail mit vorhandenen Ansichten verbinden. Leere, gefilterte und fehlgeschlagene Zustände mit den bisherigen Datenflüssen abbilden. Kalenderimport, Lernplan, Erinnerungen, Noten und Widget-Aktualisierung in den bisherigen Abläufen nachprüfen.
4. In der nativen App Hell/Dunkel, 320 dp und zwei grössere Breiten, 200 % Schrift, kurzes Querformat, TalkBack, Fokus und stabile IDs prüfen. Ergänzend Zürcher Tageswechsel und Sommerzeit testen. Erst danach tatsächliche App-Screenshots als solche kennzeichnen.

## Was tatsächlich geprüft wurde

[Browser-Protokoll des ursprünglichen Layoutstands](browser-check.json): Chromium bei 320 und 390 CSS-Pixeln in Hell und Dunkel. Geprüft: keine horizontale Überbreite oder abgeschnittenen Texte in den geprüften Elementen, 48-Pixel-Kopfaktionen, Sortierung und Jahreswechsel, leere Treffer, Hinzufügen bei aktivem Fachfilter, Rückkehr zum Ziel per Tastatur, 200 % CSS-Schrift und scrollbar bleibender Dialog im kurzen Fenster. Das ersetzt keine native Prüfung.

[Kontrastprotokoll des aktuellen Prototyps](contrast-check.json): Die Ränder von Suche, Fachfilter, Sortierung und den fünf Feldern im Hinzufügen-Dialog erreichen in Chromium und WebKit bei 320 und 390 CSS-Pixeln mindestens 3,95:1 in Hell und 4,16:1 in Dunkel. Zuvor waren es in Chromium mindestens 1,21:1 bzw. 1,54:1. Der [reproduzierbare Messlauf](contrast-check.cjs) liest die berechneten Browserfarben und misst den Rand gegen Feldfläche und umgebende Oberfläche. Das ist eine Teilprüfung nach [WCAG 2.2, Nicht-Text-Kontrast](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html), keine Abnahme des gesamten Prototyps oder der Android-App.

Für die oben angegebenen Haupt-/Sekundärtext-, Akzent- und Hauptaktions-Paare ergeben sich rechnerisch mindestens 6,37:1. Das ist eine Auswahl von Paaren gegen den [WCAG-Kontrast-Richtwert](https://www.w3.org/TR/WCAG22/#contrast-minimum), keine formale AA-Abnahme. Die 48-dp-Zielfläche folgt der [Compose-Empfehlung](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
