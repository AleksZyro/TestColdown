# Debug-APK aus GitHub prüfen

Das Artefakt `ExamCountdown-debug-apk` aus «Build Android APK» enthält
`app-debug.apk`, `BUILD-INFO.txt`, `SIGNATURE.txt`, `SHA256SUMS.txt` und diese Anleitung.
`BUILD-INFO.txt` nennt den tatsächlich gebauten Commit und bei Pull Requests
zusätzlich deren Head. Paketkennung, Versionscode und Versionsname stammen
direkt aus der gebauten APK. `SIGNATURE.txt` enthält die Ausgabe der Signaturprüfung.

Nach dem Entpacken kannst du `sha256sum --check SHA256SUMS.txt` ausführen
oder unter Windows `Get-FileHash -Algorithm SHA256 .\app-debug.apk` mit der
Prüfsumme vergleichen. Das CI-Artefakt ist ein Debug-Build, keine veröffentlichte
Beta und kein geprüfter Updatepfad. Dieses Debug-APK verwendet
`com.andrin.examcountdown`, dieselbe Paketkennung wie die Produktions-App.
Die veröffentlichte Beta 15 verwendet dagegen `com.andrin.examcountdown.preview`.
Teste das Debug-APK nur in einem leeren Emulator oder auf einem separaten
Testgerät ohne produktive App-Daten. Deinstalliere keine bestehende App für
diesen Test.

## Automatische Prüfung im Emulator

Bei Pull Requests aus diesem Repository installiert GitHub Actions genau das
Debug-APK aus dem jeweiligen Prüflauf in einem frischen Android-14-Emulator.
Der Test legt offline eine Beispielprüfung an und prüft, ob sie nach dem
Beenden und erneuten Starten der App weiterhin vorhanden ist. Screenshots
aus diesem Lauf liegen im Artefakt `ExamCountdown-android-smoke`.

Unter [Actions → Build Android APK](https://github.com/Momik-jpg/TestColdown/actions/workflows/build-apk.yml)
kannst du die Prüfung für einen Branch auch über **Run workflow** starten.
