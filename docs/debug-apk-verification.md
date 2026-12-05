# Debug-APK aus GitHub prüfen

Das Artefakt `ExamCountdown-debug-apk` aus «Build Android APK» enthält
`app-debug.apk`, `BUILD-INFO.txt`, `SIGNATURE.txt`, `SHA256SUMS.txt` und diese Anleitung.
`BUILD-INFO.txt` nennt den tatsächlich gebauten Commit und bei Pull Requests
zusätzlich deren Head. `SIGNATURE.txt` ist die Ausgabe der APK-Signaturprüfung.

Nach dem Entpacken kannst du `sha256sum --check SHA256SUMS.txt` ausführen
oder unter Windows `Get-FileHash -Algorithm SHA256 .\app-debug.apk` mit der
Prüfsumme vergleichen. Das CI-Artefakt ist ein Debug-Build, keine veröffentlichte
Beta und kein geprüfter Updatepfad. Installiere es nicht über eine App mit
anderem Signaturschlüssel; sichere vorhandene Daten vor einem Wechsel.
