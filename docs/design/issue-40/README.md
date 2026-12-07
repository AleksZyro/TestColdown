# TestColdown: Prüfungsübersicht für Issue #40

**Designvorschlag, keine Änderung an der Android-App.** [Prototyp](prototype.html) herunterladen und lokal im Browser öffnen. Der Stand vom 4. Dezember 2026 und alle Prüfungen sind fiktiv. Der Prototyp hat keinen Kalenderzugriff und speichert nichts in der App.

![Prüfungsübersicht in Dunkel](screenshots/exam-list-dark.png)

[Helle Ansicht](screenshots/exam-list-light.png) · [320 CSS-Pixel bei 200 % Schrift](screenshots/exam-list-large-text.png)

## Entscheidung

Die Liste ist die Startansicht, nicht eine Sammlung gleich wichtiger Karten. Die nächste passende Prüfung bleibt eine reguläre Prüfungszeile und hebt sich mit blauem Hintergrund und Zeitangabe ab. Kein Grün. Unter dem Kopf steht die Anzahl anstehender Prüfungen mit Enddatum des Zeitfensters. Datum in einer festen Lesespalte, Titel als stärkste Zeile, danach Fach, Uhrzeit und Raum. Bei sehr schmaler Ansicht darf das Datum über den Titel rücken.

- **Kopf:** Plus als Hauptaktion, daneben Suche und Filter. Der bestehende Kalenderabgleich bleibt als eigene klar benannte Aktion erreichbar; er ist nicht Teil des Webentwurfs.
- **Filter:** Aktive Einschränkungen bleiben sichtbar und können einzeln entfernt werden. Eine leere Suche ist nicht dasselbe wie eine leere Prüfungsliste. Sortierung verändert nicht die Definition der nächsten Prüfung. Monatsabschnitte nur bei chronologischer Sortierung.
- **Detail:** Titel zuerst; Datum, Uhrzeit, Fach und Raum mit klaren Beschriftungen. An der nativen Stelle bleiben Lernplanung, Änderungen, Erinnerungen und Löschen erreichbar, soweit die jeweilige Prüfungsquelle sie erlaubt.
- **Speichern:** Ist die neue Prüfung durch Suche oder Fachfilter ausgeblendet, erst den erfolgreichen Speichervorgang melden. «Prüfung anzeigen» entfernt nur die Einschränkungen, die diese Prüfung verbergen.
- **Weitere Ansichten:** Stundenplan, Noten, Widgets und Einstellungen bleiben in der vorhandenen Tab-Navigation. Später als getrennten Schritt prüfen, ob ein kurzer nächster Stundenplantermin unter der Prüfungszusammenfassung hilft. Diese Ansicht gehört noch nicht zum Entwurf.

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

- Startwerte für Compose: 16 dp Seitenabstand, 8–12 dp Zwischenraum, 8–12 dp Radius, Trennlinien statt einer Schattenkarte pro Zeile.
- Typografie: 28 sp für den Titel der Ansicht, 16 sp und halbfett für Prüfungstitel, 14 sp für Datum und Metadaten. Texte nicht abschneiden; Schriftvergrösserung geht vor Fixhöhen.
- Plus, Lupe, Filter und Zeilenmenü verwenden benannte Aktionen mit mindestens 48 dp Berührungsfläche. «Nächste», «Kein Treffer» und Konflikthinweise brauchen Text, nicht nur Farbe. Amber und Rot bleiben Warnungen vorbehalten; die Warnfarben sind erst mit der nativen Palette festzulegen.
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

## Umsetzung in kleinen Compose-PRs

1. Aktuelle Ausgabe sichern; Licht/Dunkel-Tokens und wiederverwendbare Kopfaktionen einführen, ohne Datenflüsse zu verändern.
2. In der Prüfungsliste bestehende Auswahl, Suche und Sortierung beibehalten. Eine stabile Prüfungs-ID pro Zeile verwenden, auch wenn die Markierung wechselt. Datumsspalte, Lesereihenfolge und 7-Tage-Zusammenfassung ergänzen.
3. Detail und leere/gefilterte/fehlgeschlagene Zustände mit der vorhandenen Persistenz und Kalenderlogik verbinden. Die heutige Lernplan-/Löschlogik nicht ersetzen.
4. In der nativen App Hell/Dunkel, 320 dp und zwei grössere Breiten, 200 % Schrift, kurzes Querformat, TalkBack, Fokus und stabile IDs prüfen. Ergänzend Zürcher Tageswechsel und Sommerzeit testen. Erst danach tatsächliche App-Screenshots als solche kennzeichnen.

## Was tatsächlich geprüft wurde

[Browser-Protokoll des ursprünglichen Layoutstands](browser-check.json): Chromium bei 320 und 390 CSS-Pixeln in Hell und Dunkel. Geprüft: keine horizontale Überbreite oder abgeschnittenen Texte in den geprüften Elementen, 48-Pixel-Kopfaktionen, Sortierung und Jahreswechsel, leere Treffer, Hinzufügen bei aktivem Fachfilter, Rückkehr zum Ziel per Tastatur, 200 % CSS-Schrift und scrollbar bleibender Dialog im kurzen Fenster. Das ersetzt keine native Prüfung.

[Kontrastprotokoll des aktuellen Prototyps](contrast-check.json): Die Ränder von Suche, Fachfilter, Sortierung und den fünf Feldern im Hinzufügen-Dialog erreichen in Chromium und WebKit bei 320 und 390 CSS-Pixeln mindestens 3,95:1 in Hell und 4,16:1 in Dunkel. Zuvor waren es in Chromium mindestens 1,21:1 bzw. 1,54:1. Der [reproduzierbare Messlauf](contrast-check.cjs) liest die berechneten Browserfarben und misst den Rand gegen Feldfläche und umgebende Oberfläche. Das ist eine Teilprüfung nach [WCAG 2.2, Nicht-Text-Kontrast](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html), keine Abnahme des gesamten Prototyps oder der Android-App.

Für die oben angegebenen Haupt-/Sekundärtext-, Akzent- und Hauptaktions-Paare ergeben sich rechnerisch mindestens 6,37:1. Das ist eine Auswahl von Paaren gegen den [WCAG-Kontrast-Richtwert](https://www.w3.org/TR/WCAG22/#contrast-minimum), keine formale AA-Abnahme. Die 48-dp-Zielfläche folgt der [Compose-Empfehlung](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
