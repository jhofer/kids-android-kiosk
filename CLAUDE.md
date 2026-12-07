# KidsPlayer – Hinweise für Claude

Android-Kiosk-App (Kotlin, Jetpack Compose, Material 3) für Kinder: Spotify-Alben als Kacheln.
Details zu Aufbau, Einrichtung und Konfiguration: `README.md`.

## Arbeitsweise

- Antworten und Commit-Messages auf **Deutsch**.
- **Dokumentation auf Englisch**, alles in `README.md` (keine weiteren Doku-Dateien, keine
  deutsche Zweitfassung). Ebenso englisch: `NOTICE`, `docs/`, Install-Skripte (Kommentare und
  Ausgaben), GitHub-Release-Notes. Die App-Oberfläche bleibt Deutsch; in der README deutsche
  Beschriftungen zitieren und übersetzen, z. B. „Spotify neu autorisieren“ (re-authorize Spotify).
  Screenshots liegen in `docs/screenshots/`.
- Direkt auf **`main`** committen und pushen, keine Feature-Branches.
- Nach jeder Änderung bauen und testen:
  `./gradlew assembleDebug testDebugUnitTest lintDebug`
- Was sich nicht prüfen lässt (z. B. nur auf echtem Gerät), als `TODO` markieren.

## Oberfläche

- **Hoch- und Querformat immer unterstützen.** Jede neue oder geänderte Oberfläche in beiden
  Ausrichtungen prüfen; im Querformat ist die Höhe knapp (keine hohen Kopfzeilen, Knöpfe lieber
  seitlich anordnen).
- Kinder-Oberfläche ohne Text, grosse Knöpfe (≥ 96 dp), Schutz gegen Mehrfachtippen (`ClickThrottle`).
- Nach UI-Änderungen **Emulator-Screenshots** (hoch und quer) an den Nutzer schicken.
  Emulator: AVD `kidsplayer34` (API 34); neuere System-Images stürzen auf diesem Rechner ab.
  Drehen: `adb shell settings put system user_rotation 1` (0 = hoch).

## Gerät

- Testgerät: Huawei P30 Pro (Android 10), Device Owner / Kiosk aktiv.
- Updates per `adb install -r` – nur mit demselben Debug-Keystore
  (`%USERPROFILE%\.android\debug.keystore`), sonst lehnt Android das Update ab.
- adb aus Git Bash: `export MSYS_NO_PATHCONV=1` für Gerätepfade.
