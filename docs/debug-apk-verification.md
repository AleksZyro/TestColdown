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
