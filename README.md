# KidsPlayer

Ein altes Android-Handy wird zum kinderfreundlichen Musikplayer: grosse Cover-Kacheln, riesige
Knöpfe, keine Werbung, keine Suche. Die Musik kommt aus der **Spotify-App**, die KidsPlayer per
**Spotify App Remote SDK** fernsteuert. Im **Kiosk-Modus** (Device Owner + Lock-Task) läuft
ausschliesslich KidsPlayer (und Spotify im Hintergrund).

| | |
|---|---|
| Sprache / UI | Kotlin, Jetpack Compose, Material 3 |
| Build | Gradle Kotlin DSL, Version Catalog (`gradle/libs.versions.toml`) |
| SDK | minSdk 26, targetSdk 37, compileSdk 37.2 |
| Architektur | MVVM, ein App-Modul, manuelle DI (`AppContainer` in `KidsPlayerApp.kt`) |
| Bibliotheken | Coil 3, kotlinx.serialization, DataStore, Spotify Auth (Maven), Spotify App Remote (lokales AAR) |
| Lizenz | [MIT](LICENSE) – Open Source, Beiträge willkommen |

> KidsPlayer ist ein privates Hobbyprojekt und nicht mit Spotify verbunden.

<p align="center">
  <img src="docs/anleitung/01-uebersicht.png" width="200" alt="Übersicht">
  <img src="docs/anleitung/05-fokus-einstellungen.png" width="200" alt="Elternbereich">
  <img src="docs/anleitung/07-tageslimit-sanduhr.png" width="200" alt="Tageslimit">
</p>

**→ [Anleitung mit Screenshots](#anleitung)** · [Wie funktioniert die Bildschirmsperre?](#wie-funktioniert-die-bildschirmsperre)

## Schnellstart

Wer nicht selbst bauen will:

1. [Voraussetzungen](#voraussetzungen) prüfen.
2. [Spotify-App im Developer Dashboard anlegen](#1-spotify-developer-dashboard) – mit dem
   SHA1-Fingerprint des Release-APKs (siehe unten).
3. [Handy vorbereiten](#2-gerät-vorbereiten) (Factory Reset, ohne Google-Konto, Spotify installieren).
4. Install-Skript ausführen – lädt das neueste APK von den
   [GitHub-Releases](https://github.com/jhofer/kids-android-kiosk/releases/latest):

   ```bash
   ./scripts/install-kiosk.sh                                   # macOS / Linux / Git Bash
   ```
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\install-kiosk.ps1   # Windows
   ```

5. Auf dem Handy: PIN festlegen → Elternbereich → **Client-ID** eintragen → **Spotify neu
   autorisieren** → Config-URL eintragen.
6. Kiosk aktivieren: `./scripts/install-kiosk.sh --device-owner` (bzw. `-DeviceOwner`).

## Anleitung

So sieht KidsPlayer im Alltag aus. Die Screenshots stammen vom Emulator: Ohne Spotify zeigen die
Kacheln dort nur Platzhalter, auf dem Handy sind es die Album-Cover. Sanduhr und Mond sind vom
echten Gerät.

### Für die Kinder

<img src="docs/anleitung/01-uebersicht.png" width="240" align="right" alt="Übersicht mit Kacheln">

- **Kachel antippen**, dann startet das Album bzw. die Playlist von vorn, und der Player mit
  grossen Knöpfen öffnet sich: Pause/Weiter, vor, zurück, Lied wiederholen, zurück zur Übersicht.
- **Ist ein Album zu Ende**, startet automatisch die nächste Kachel. Spotify spielt keine fremden
  „ähnlichen“ Lieder.
- **Bluetooth-Knopf** oben rechts: Die Kinder wählen selbst einen gekoppelten Kopfhörer oder
  Lautsprecher, oder wieder den Handy-Lautsprecher.
- **Nach unten ziehen** lädt die Kacheln neu.
- Es gibt keinen Text, keine Suche und keine Werbung. Probleme (z. B. Spotify nicht verbunden)
  erscheinen als schlafender Mond, nie als Fehlermeldung.

Hoch- und Querformat funktionieren beide:

<img src="docs/anleitung/02-uebersicht-quer.png" width="520" alt="Übersicht im Querformat">
<br clear="right">

### Für die Eltern

<img src="docs/anleitung/03-pin.png" width="200" align="right" alt="PIN-Eingabe">

**Elternbereich öffnen:** Die **obere linke Ecke 3 Sekunden gedrückt halten**, dann die Eltern-PIN
eingeben. Die Ecke funktioniert überall auf der Kinder-Oberfläche, auch auf dem schwarzen
Bildschirm, bei Sanduhr und Mond. Kinder sehen dort nichts, was sie antippen könnten.

<br clear="right">

| Oben | Mitte | Unten |
|:---:|:---:|:---:|
| <img src="docs/anleitung/04-elternbereich.png" width="230" alt="Elternbereich oben"> | <img src="docs/anleitung/05-fokus-einstellungen.png" width="230" alt="Fokus-Modus, Schütteln, Tageslimit"> | <img src="docs/anleitung/06-nachtsperre-kiosk.png" width="230" alt="Nachtsperre, Bluetooth, Kiosk"> |
| Spotify (Client-ID, Autorisieren), Inhalte (Config-URL), max. Lautstärke | Fokus-Modus mit Zeiten, Schütteln, Tageslimit | Nachtsperre, Bluetooth koppeln, Kiosk beenden/entfernen, PIN ändern |

Was die Einstellungen bewirken:

| Einstellung | Wirkung |
|---|---|
| **Maximale Lautstärke** | Lauter geht nicht, auch nicht mit den Lautstärke-Tasten. |
| **Schlaf-Timer** | Musik stoppt X Minuten nach dem Start. |
| **Fokus-Modus** | Bildschirm geht aus, sobald ein Lied gewählt ist; Sperre bei Dauer-Zapping (siehe [unten](#wie-funktioniert-die-bildschirmsperre)). |
| **Schütteln** | Dreimal kräftig schütteln pausiert die Musik. |
| **Tageslimit** | Nach X Minuten Hörzeit pro Tag pausiert die Musik, Sanduhr bis Mitternacht. „+15 min für heute“ und „Heute zurücksetzen“ für Ausnahmen. |
| **Nachtsperre** | Im Zeitfenster (z. B. 19:30 – 06:30) pausiert die Musik, Mond und Sterne. |
| **Kiosk-Modus** | „Kiosk beenden (Wartung)“ gibt das Handy kurz frei, z. B. für Updates oder WLAN. |

**Gesperrt, und unklar warum?** Ganz oben im Elternbereich steht dann, welche Sperre gerade greift,
mit dem passenden Knopf zum Aufheben:

| Tageslimit erreicht | Nachtsperre | Hinweis im Elternbereich |
|:---:|:---:|:---:|
| <img src="docs/anleitung/07-tageslimit-sanduhr.png" width="200" alt="Sanduhr"> | <img src="docs/anleitung/08-nachtsperre-mond.png" width="360" alt="Mond"> | <img src="docs/anleitung/09-hinweis-gesperrt.png" width="200" alt="Hinweis: Tageslimit erreicht"> |

### Wie funktioniert die Bildschirmsperre?

Der **Fokus-Modus** soll verhindern, dass Kinder am Bildschirm kleben oder endlos zwischen Liedern
hin- und herspringen. Die Idee: **Wer etwas gewählt hat, hört zu; der Bildschirm wird dann nicht
mehr gebraucht.**

```mermaid
stateDiagram-v2
    direction LR
    Frei: Frei (Kind wählt)
    Gewaehlt: Lied gewählt (Bildschirm aus)
    Sperre: Zapping-Sperre (Musik aus, 5 min)
    Frei --> Gewaehlt: Lied läuft 10 s ohne Wechsel
    Gewaehlt --> Frei: Lied zu Ende, gewechselt oder pausiert
    Frei --> Sperre: 1 min lang immer wieder gewechselt
    Sperre --> Frei: nach 5 min
```

1. **Lied gewählt → Bildschirm aus.** Tippt das Kind eine Kachel an und das Lied läuft
   **10 Sekunden** ohne Wechsel, schaltet sich der Bildschirm ab (mit Device Owner sofort, sonst
   nach wenigen Sekunden Schwarz). Die Musik läuft weiter. Wacht der Bildschirm auf, z. B. per
   Einschalttaste, bleibt er schwarz, schluckt alle Taps und geht nach 5 s wieder aus.
2. **Lied zu Ende → frei.** Endet das Lied (oder wird es gewechselt, neu gestartet oder pausiert),
   ist die Oberfläche wieder bedienbar. Lieder, die danach **von selbst** weiterlaufen (der Rest
   des Albums), sperren nicht erneut, sonst bliebe ein ganzes Album lang alles schwarz. Erst eine
   neue Wahl des Kindes sperrt wieder.
3. **Zapping → Pause.** Tippt das Kind **1 Minute lang** immer wieder etwas anderes an, ohne bei
   einem Lied zu bleiben, stoppt die Musik und alles ist **5 Minuten** gesperrt. Eine
   Zapping-Phase endet, wenn 30 s lang nichts angetippt wird.

**Balken am Bildschirmrand** zeigen, was gleich passiert, damit die Sperre nicht überraschend kommt:

| Balken | Bedeutung |
|---|---|
| 🟦 links (blau) | füllt sich, solange das gewählte Lied läuft; voll = Bildschirm geht aus |
| 🟧 rechts (orange) | füllt sich beim Zappen; voll = 5-Minuten-Sperre |
| 🟪 unten (lila) | verbrauchte Hörzeit vom Tageslimit |

Die 10 s und die 1 min lassen sich im Elternbereich ändern (5 s bis 1 min bzw. 30 s bis 5 min), der
Fokus-Modus lässt sich ganz abschalten, und „Sperre jetzt aufheben“ beendet eine laufende Sperre.
Den Elternbereich erreicht man auch auf dem schwarzen Bildschirm über die Ecke oben links.

## Voraussetzungen

**Handy (das Kindergerät)**

- Android **8.0 (API 26)** oder neuer. Getestet: Huawei P30 Pro (Android 10). Ein altes Handy reicht.
- Darf **zurückgesetzt** werden: Device Owner lässt sich nur auf einem Gerät **ohne Konten**
  (Google, Samsung, Huawei …) setzen – praktisch heisst das Factory Reset.
- **Spotify-App** installiert, angemeldet mit einem **Spotify-Premium**-Konto (z. B. Kinderkonto
  im Family-Abo). Ohne Premium kann App Remote keine Alben gezielt starten.
- WLAN für die Einrichtung; danach laufen heruntergeladene Alben auch offline.

**Computer (nur für die Einrichtung)**

- **adb** (Android Platform-Tools): <https://developer.android.com/tools/releases/platform-tools>,
  im `PATH`. Unter Windows ggf. den USB-Treiber des Herstellers.
- USB-Kabel (Daten, nicht nur Laden).
- Zum Selbstbauen zusätzlich: JDK 17+, Android SDK (siehe [Bauen](#bauen)).

**Spotify Developer-Konto** (kostenlos, mit beliebigem Spotify-Login): Die App braucht eine eigene
**Client-ID** aus dem [Developer Dashboard](https://developer.spotify.com/dashboard). Im
*Development Mode* dürfen nur dort freigeschaltete Konten (max. 25) die App nutzen – das Kinderkonto
muss also eingetragen werden.

**Inhalte:** eine öffentlich lesbare JSON-Datei mit den Kacheln (z. B. GitHub Gist), siehe
[Inhalte konfigurieren](#inhalte-konfigurieren).

### Release-APK

Die APKs unter [Releases](https://github.com/jhofer/kids-android-kiosk/releases) enthalten **keine**
Client-ID – sie wird im Elternbereich eingetragen. Im Spotify-Dashboard für das Release-APK eintragen:

| | |
|---|---|
| Package name | `ch.kidsplayer` |
| SHA1-Fingerprint | `92:A4:DE:2A:52:F7:B9:DB:FE:A8:03:BB:F7:54:28:5C:AC:38:37:94` |
| Redirect URI | `kidsplayer://callback` |

TODO(ungeprüft): dass Spotify dasselbe Package + SHA1 in mehreren Dashboard-Apps verschiedener
Entwickler zulässt.

Wer selbst baut, signiert mit dem eigenen Schlüssel und trägt dessen Fingerprint ein (siehe unten).
Ein selbst gebautes APK lässt sich **nicht** über ein Release-APK installieren (und umgekehrt) –
Android verlangt für Updates denselben Signaturschlüssel.

## Projektstruktur

```
├── app/src/main/java/ch/kidsplayer/
│   ├── KidsPlayerApp.kt        Application + AppContainer (manuelle DI)
│   ├── MainActivity.kt         einzige Activity, HOME-Launcher, Kiosk-Einstieg, Spotify-Auth
│   ├── config/                 ContentConfig (JSON-Schema), ConfigParser, ConfigRepository
│   ├── data/                   SettingsStore (DataStore), CoverCache, PinHasher
│   ├── player/                 SpotifyConnector, SpotifyAuth, VolumeEnforcer, SleepTimer, ParentalControls
│   ├── kiosk/                  AdminReceiver, KioskManager, NightWindow (Nachtsperre)
│   └── ui/                     MainViewModel, home/, player/, parents/, night/, common/, theme/
├── app/src/main/assets/default-config.json   mitgelieferte Fallback-Config
├── app/src/test/…              Unit-Tests
├── libs/spotify-app-remote/    App-Remote-AAR (von app/ direkt eingebunden) + Stub-Modul, falls es fehlt
└── docs/config.example.json    Beispiel-Config
```

## Bauen

1. Android SDK installieren (Android Studio oder `cmdline-tools`), JDK 17+.
2. **Spotify App Remote SDK** liegt bereits in `libs/spotify-app-remote/` (siehe unten).
3. `local.properties` im Projektwurzelverzeichnis anlegen (wird **nicht** eingecheckt):

   ```properties
   sdk.dir=/pfad/zum/android-sdk
   SPOTIFY_CLIENT_ID=deine_client_id_aus_dem_dashboard
   SPOTIFY_REDIRECT_URI=kidsplayer://callback
   # optional: Config-URL, die beim ersten Start vorbelegt ist
   KIDSPLAYER_CONFIG_URL=https://example.blob.core.windows.net/kidsplayer/config.json
   # optional: eigener Release-Schlüssel (sonst wird mit dem Debug-Keystore signiert)
   RELEASE_STORE_FILE=/pfad/zu/kidsplayer.jks
   RELEASE_STORE_PASSWORD=…
   RELEASE_KEY_ALIAS=kidsplayer
   RELEASE_KEY_PASSWORD=…
   ```

   Die Werte landen über `BuildConfig` in der App – Client-ID und Redirect-URI stehen nirgends im Code.
   Alternativ können sie als Umgebungsvariablen oder Gradle-Properties (`-PKEY=…`) gesetzt werden.
   Die Client-ID ist nur ein Vorgabewert: Im Elternbereich lässt sie sich jederzeit ändern.

4. Bauen und testen:

   ```bash
   ./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/app-debug.apk
   ./gradlew testDebugUnitTest      # Unit-Tests
   ./gradlew assembleRelease        # APK: app/build/outputs/apk/release/app-release.apk (R8-minifiziert)
   ```

### Release veröffentlichen

```bash
./gradlew assembleRelease -PSPOTIFY_CLIENT_ID=        # ohne eingebaute Client-ID
cp app/build/outputs/apk/release/app-release.apk KidsPlayer.apk
gh release create v1.x.y KidsPlayer.apk --title "KidsPlayer 1.x.y" --notes "…"
```

Der Dateiname `KidsPlayer.apk` ist wichtig: Die Install-Skripte laden
`releases/latest/download/KidsPlayer.apk`. Vorher `versionCode`/`versionName` in
`app/build.gradle.kts` erhöhen.

### Spotify SDK (App Remote)

Das App Remote SDK ist **nicht** auf Maven Central. Es liegt deshalb direkt im Repo:
`libs/spotify-app-remote/spotify-app-remote-release-0.8.0.aar` (aus den GitHub-Releases von
<https://github.com/spotify/android-sdk/releases>, Apache-2.0). Für ein Update die neue
`spotify-app-remote-release-<version>.aar` in denselben Ordner legen (die alte entfernen). Das Modul
erkennt sie automatisch und fügt auch die nötige Gson-Abhängigkeit hinzu.

> Liegt **kein** AAR im Ordner, baut das Projekt trotzdem – gegen kleine API-Stubs in
> `libs/spotify-app-remote/src/stub`. Die App zeigt dann dauerhaft das „Musik schläft"-Symbol und der
> Elternbereich nennt den Grund. Für echte Wiedergabe ist das AAR Pflicht. Gradle gibt beim Build
> eine Warnung aus.

Die **Spotify Auth Library** (`com.spotify.android:auth`) kommt normal über Maven Central.

---

## Einrichtung Schritt für Schritt

### 1. Spotify Developer Dashboard

1. Auf <https://developer.spotify.com/dashboard> mit einem Spotify-Konto (z. B. dem der Eltern) einloggen
   und **„Create app"** wählen.
2. Name/Beschreibung frei wählen. Bei **„Which API/SDKs are you planning to use?"** **Android** auswählen.
3. **Redirect URI** eintragen – exakt derselbe Wert wie `SPOTIFY_REDIRECT_URI` in `local.properties`,
   z. B. `kidsplayer://callback`.
4. Unter **Android packages** eintragen:
   - **Package name:** `ch.kidsplayer`
   - **SHA1-Fingerprint** des Signaturschlüssels, mit dem du die App baust:
     ```bash
     # Debug-Build (Standard-Debug-Keystore):
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey \
             -storepass android -keypass android | grep SHA1
     # Release-Build: entsprechend mit deinem eigenen Keystore/Alias
     ```
     Für Debug und Release unterschiedliche Fingerprints → beide eintragen.
   Für das fertige Release-APK: den Fingerprint aus [Release-APK](#release-apk).
5. Die **Client ID** notieren: Sie kommt später im Elternbereich in das Feld „Client-ID“
   (wer selbst baut, kann sie auch in `local.properties` als `SPOTIFY_CLIENT_ID` vorgeben).
6. Solange die App im **Development Mode** ist, dürfen nur freigeschaltete Nutzer sie verwenden:
   unter **Settings → User Management** den **Spotify-Account des Kindes** (Name + E-Mail) hinzufügen.
7. Wichtig: Der Account auf dem Handy braucht **Spotify Premium** (z. B. Teil eines Family-Abos) –
   App Remote kann ohne Premium nicht gezielt Alben/Playlists starten.

### 2. Gerät vorbereiten

1. **Factory Reset** des alten Handys (Einstellungen → System → Zurücksetzen).
2. Bei der Ersteinrichtung **kein Google-Konto** hinzufügen (sonst lässt sich die App später nicht
   als Device Owner setzen). WLAN verbinden reicht. Keine Displaysperre (PIN/Muster) einrichten –
   sonst kann der Keyguard im Kiosk nicht deaktiviert werden.
3. **Spotify installieren** – ohne Google-Konto z. B. per APK von einer vertrauenswürdigen Quelle
   oder per `adb install` (Play Store braucht ein Konto; alternativ kurz ein Konto hinzufügen,
   Spotify installieren, Konto wieder **vollständig entfernen**, bevor Schritt 4 kommt).
4. In Spotify mit dem **Kinder-Account** einloggen.
5. Die gewünschten Alben/Playlists in Spotify **herunterladen** („Download"-Schalter), damit sie
   auch ohne WLAN laufen.
6. Optional: In Spotify unter Einstellungen „Explizite Inhalte" deaktivieren, Autoplay ausschalten.
7. **Entwickleroptionen** aktivieren (7× auf Build-Nummer tippen) und **USB-Debugging** einschalten.

### 3. App installieren und Spotify autorisieren

1. Handy per USB verbinden, auf dem Handy „USB-Debugging zulassen“ bestätigen, dann:
   - fertiges Release: `./scripts/install-kiosk.sh` bzw.
     `powershell -ExecutionPolicy Bypass -File scripts\install-kiosk.ps1`
   - eigener Build: `./scripts/install-kiosk.sh app/build/outputs/apk/release/app-release.apk`
     (oder `./gradlew installDebug`)

   Das Skript prüft Android-Version, Spotify und vorhandene Konten, installiert und startet die App.
2. KidsPlayer öffnen. Beim **ersten Start** wird die **Eltern-PIN** festgelegt (4–8 Ziffern,
   zweimal eingeben). Die PIN wird nur als PBKDF2-Hash mit Salt in DataStore gespeichert.
3. Danach öffnet sich der **Elternbereich**:
   - Unter **Spotify** die **Client-ID** eintragen und **„Client-ID speichern“** (entfällt, wenn
     sie beim Bauen vorgegeben wurde).
   - **„Spotify neu autorisieren"** tippen → Spotify fragt einmalig nach der Berechtigung
     (Scope `app-remote-control`) → bestätigen. Der Status springt auf „Verbunden".
   - **Config-URL** eintragen und **„URL speichern"** (siehe [Inhalte](#inhalte-konfigurieren)).
   - Maximale Lautstärke, Schlaf-Timer und Nachtsperre nach Wunsch einstellen.
4. Am besten jetzt einmal jede Kachel antippen und prüfen, dass die Musik läuft.

Diese Autorisierung **vor** dem Aktivieren des Kiosks machen: Falls Spotify für den Login einen
Browser öffnen muss, ist der im Kiosk-Modus gesperrt.

### 4. Device Owner setzen (Kiosk aktivieren)

Handy per USB verbinden, dann:

```bash
./scripts/install-kiosk.sh --device-owner      # fragt nach, bevor es den Device Owner setzt
# oder direkt:
adb shell dpm set-device-owner ch.kidsplayer/.kiosk.AdminReceiver
```

Erwartete Ausgabe: `Success: Device owner set to package ch.kidsplayer`.
Fehlermeldungen wie *„Not allowed to set the device owner because there are already some accounts
on the device"* bedeuten: Es ist noch ein Konto eingerichtet (Google, Samsung, …) → entfernen oder
Factory Reset.

Danach KidsPlayer einmal öffnen (oder Home drücken). Die App:

- setzt `setLockTaskPackages(ch.kidsplayer, com.spotify.music)`,
- schaltet per `setLockTaskFeatures(NONE)` Benachrichtigungen, Home- und Übersicht-Taste ab,
- deaktiviert Statusleiste (`setStatusBarDisabled`) und Sperrbildschirm (`setKeyguardDisabled`),
- verbietet den abgesicherten Modus und setzt sich fest als **Startbildschirm (HOME)**,
- startet `startLockTask()`.

Im Elternbereich steht unter „Kiosk-Modus" dann „Aktiv". Ohne Device Owner läuft die App ganz
normal und zeigt dort einen Hinweis.

Bildschirm-Timeout bleibt aktiv (Akku!). Nach dem Einschalten zeigt die App immer die Übersicht.

**Updates per USB:** USB-Debugging bleibt im Kiosk erlaubt. Ein neues APK lässt sich jederzeit mit
`./scripts/install-kiosk.sh` (neuestes Release) oder `adb install -r <apk>` einspielen – **solange es mit demselben
Schlüssel signiert ist** (Debug-Builds: `%USERPROFILE%\.android\debug.keystore`, unbedingt sichern!).
Ein anders signiertes APK lehnt Android ab; dann hilft nur Device Owner entfernen + neu einrichten.
Auch der SHA-1 im Spotify-Dashboard hängt an diesem Schlüssel.

### 5. Notausgang: Kiosk verlassen / Device Owner entfernen

**Elternbereich öffnen:** oben links in die Ecke tippen und **3 Sekunden gedrückt halten** →
PIN eingeben. (Funktioniert auch auf dem Nacht-Bildschirm.)

- **„Kiosk beenden (Wartung)"** – beendet den Lock-Task und blendet die Statusleiste wieder ein,
  z. B. um WLAN zu wechseln oder Spotify zu aktualisieren. KidsPlayer bleibt Startbildschirm.
  Mit **„Kiosk wieder starten"** oder nach einem Neustart ist der Kiosk wieder aktiv.
- **„Device Owner entfernen …"** – nimmt alle Richtlinien zurück und gibt die Device-Owner-Rechte ab
  (`clearDeviceOwnerApp`). Danach ist KidsPlayer eine normale App, kann deinstalliert werden und der
  Standard-Launcher lässt sich wieder auswählen (Einstellungen → Apps → Standard-Apps → Startbildschirm).

**PIN vergessen?**

- Per adb geht es nur, wenn die App als `testOnly` installiert wurde
  (`adb shell dpm remove-active-admin ch.kidsplayer/.kiosk.AdminReceiver`) – für normale Builds
  verweigert Android das bei Device Ownern.
- Bleibt der **Factory Reset** über das Recovery-Menü (Gerät aus, dann je nach Hersteller z. B.
  Power + Lautstärke hoch). Das löscht alles inkl. Device Owner.

---

## Inhalte konfigurieren

Die Eltern pflegen eine JSON-Datei und legen sie irgendwo öffentlich lesbar ab, z. B. als
**Azure Blob** (Container mit anonymem Lesezugriff) oder **GitHub Gist** (Link auf „Raw").
Beispiel: [`docs/config.example.json`](docs/config.example.json)

```json
{
  "version": 1,
  "items": [
    {
      "id": "lieblingslieder",
      "title": "Lieblingslieder",
      "spotifyUri": "spotify:playlist:…",
      "coverUrl": "https://…/lieblingslieder.jpg",
      "color": "#FFC86B"
    }
  ]
}
```

| Feld | Pflicht | Bedeutung |
|---|---|---|
| `version` | nein (Standard 1) | Schema-Version; höhere Versionen werden abgelehnt |
| `id` | ja | eindeutige Kennung, z. B. `drache-1` |
| `title` | nein | wird nicht angezeigt, nur für Screenreader / Elternbereich |
| `spotifyUri` | ja | `spotify:album:…`, `spotify:playlist:…` oder `spotify:track:…` (in Spotify: Teilen → *Spotify-URI kopieren*, oder die ID aus dem Link `open.spotify.com/album/<ID>`) |
| `coverUrl` | nein | Bild (quadratisch, ~600×600) – wird lokal gespeichert |
| `color` | nein | Kachelfarbe `#RRGGBB` (Platzhalter, solange kein Cover da ist) |

Ungültige Einträge (z. B. falsche URI) werden übersprungen; der Elternbereich meldet, wie viele.

### Alben aus einer Playlist (`playlistAlbums`)

Statt jedes Album einzeln einzutragen, kann man Playlists angeben. Die App zeigt dann **jedes Album,
aus dem mindestens ein Lied in der Playlist ist**, als eigene Kachel (Cover und Titel von Spotify,
Reihenfolge wie in der Playlist, ohne Doppelte). Feste `items` stehen vorne, die Playlist-Alben dahinter.

```json
{
  "version": 1,
  "items": [],
  "playlistAlbums": [
    "https://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t?si=…"
  ]
}
```

- Erlaubt sind geteilte Links (*Teilen → Link kopieren*, Parameter wie `?si=` stören nicht) oder
  `spotify:playlist:<ID>`.
- Gelesen wird über die **Spotify Web API** mit dem Login aus dem Elternbereich
  („Spotify neu autorisieren“ – nach dem Update einmal nötig, wegen der zusätzlichen
  Playlist-Rechte). Seit 2026 erlaubt Spotify Apps im *Development Mode* nur Playlists, die dem
  angemeldeten Konto **gehören** oder bei denen es **Mitbearbeiter** ist. Für fremde Playlists:
  in Spotify in eine eigene Playlist kopieren und deren Link eintragen.
- Die Alben werden beim Start und bei „Inhalte neu laden“ aktualisiert und in
  `filesDir/playlist-albums-cache.json` zwischengespeichert – offline bleiben die zuletzt
  bekannten Alben sichtbar. Fehler (fremde Playlist, fehlende Autorisierung) zeigt der Elternbereich.

**Lade-Reihenfolge:** Remote-URL → lokaler Cache der letzten erfolgreichen Version →
`assets/default-config.json`. Cover werden in `filesDir/covers` gespeichert, damit die Übersicht
auch offline vollständig ist. „Inhalte neu laden" im Elternbereich holt die Datei sofort neu.

**Gist-Tipp:** Die „Raw"-URL eines Gists enthält eine Commit-ID. Für immer die neueste Version
die URL ohne Commit-ID verwenden: `https://gist.githubusercontent.com/<user>/<gist-id>/raw/config.json`.

## Funktionen im Überblick

**Kinder:**
- Übersicht mit grossen, runden Cover-Kacheln (2 Spalten hochkant, 3–4 quer), kein Text.
- Tippen startet die Wiedergabe und öffnet den Player: grosses Cover, Play/Pause, Vor, Zurück,
  Dauerschleife (aktuelles Lied wiederholen, leuchtet gelb wenn an), Zur-Übersicht – alle Knöpfe ≥ 96 dp.
  Eine neue Auswahl in der Übersicht schaltet die Dauerschleife wieder aus.
- Schutz gegen wildes Tippen (Throttle), Zurück-Taste führt nie aus der App.
- Probleme (Spotify nicht verbunden o. Ä.) zeigen nur einen grossen, schlafenden Mond.
- **Titelnummer** im Player (z. B. „3/22"), wenn die Kachel ein Album ist. Die Titelliste kommt aus
  der Web API (einmal pro Album und App-Lauf); ohne Autorisierung oder Netz bleibt sie einfach weg.
- **Neu laden:** Übersicht **lange nach unten ziehen** (deutlich weiter als üblich) → Config und
  Playlist-Alben werden neu eingelesen. Sonst passiert das beim App-Start, mit „Inhalte neu laden"
  im Elternbereich und nach „Spotify neu autorisieren".
- **Bluetooth-Knopf** oben rechts in der Übersicht (ohne PIN): zeigt „Handy" und alle *gekoppelten*
  Kopfhörer/Lautsprecher als grosse Knöpfe; Antippen verbindet (schaltet Bluetooth bei Bedarf ein),
  „Handy" trennt wieder. Blau = verbunden. Neue Geräte koppeln die Eltern (Elternbereich →
  „Bluetooth-Einstellungen öffnen" – pausiert den Kiosk kurz, mit Zurück ist er wieder aktiv).

**Eltern (versteckt, PIN-geschützt):**
- Config-URL setzen, Inhalte neu laden, Lade-Status/Fehler sehen
- Maximale Lautstärke in % (wird per `AudioManager` laufend durchgesetzt, auch bei Hardware-Tasten)
- Schlaf-Timer (Wiedergabe stoppt X Minuten nach dem Start; erneutes Tippen verlängert nicht)
- **Album zu Ende → nächste Kachel**: Statt Spotify-Autoplay (fremde, ähnliche Lieder) startet nach
  dem letzten Lied das Album der nächsten Kachel bei Lied 1 – auch bei „Weiter“ auf dem letzten Lied
  (z. B. Single); nach der letzten Kachel wieder die erste. Erkennung: Album des Lieds bzw. bei
  Playlists Kontext-Typ `music_autoplay`. Auf dem P30 Pro geprüft (Single: Weiter und Ende von
  selbst). TODO(Gerät): Playlist-Kachel.
- **Fokus-Modus** (gegen Zapping, Standard an): Läuft ein vom Kind angetipptes Lied 10 s, schaltet
  KidsPlayer den Bildschirm aus. Wird er wieder eingeschaltet, ist er schwarz (kleiner roter Punkt
  oben links), reagiert nicht und geht nach wenigen Sekunden wieder aus – bis das Lied zu Ende ist.
  Danach spielt das Album normal weiter, ohne erneut zu sperren; erst eine neue Wahl sperrt wieder. Wird 60 s lang gezappt, ohne dass
  ein Lied gewählt wird: Musik aus, Bildschirm aus, 5 min gesperrt. Die Eltern-Ecke funktioniert
  auch auf dem schwarzen Bildschirm; im Elternbereich „Sperre jetzt aufheben" oder ganz ausschalten.
  Beide Zeiten (Standard 10 s und 60 s) sind im Elternbereich einstellbar.
  Schmale Balken am Bildschirmrand zeigen, wann die automatische Sperre kommt: **links (blau)**
  bis der Bildschirm beim gewählten Lied ausgeht, **rechts (orange)** bis die Zapping-Sperre greift,
  **unten (lila)** wie viel vom Tageslimit verbraucht ist. Wegen der gebogenen Ränder des P30 Pro
  12 dp vom Rand entfernt (dort geprüft).
- **Schütteln stoppt die Musik** (Standard an, im Elternbereich abschaltbar): drei kräftige Stösse
  (≥ 2,5 g) innerhalb von 1,5 s pausieren die Wiedergabe. Der Sensor läuft nur, während Musik spielt.
  TODO(Gerät): Android 9+ liefert Hintergrund-Apps keine Sensordaten – prüfen, ob es bei
  ausgeschaltetem Bildschirm (Fokus-Modus) funktioniert.
- **Tageslimit** (Standard 90 min, wählbar Aus/30/60/90/120/180): gezählt wird nur echte Wiedergabe;
  ist das Limit erreicht, pausiert die Musik und eine Sanduhr am Sternenhimmel erscheint bis
  Mitternacht (Nachtsperre: Mond). Der Elternbereich zeigt oben, welche Sperre gerade greift.
  „+15 min für heute" und „Heute zurücksetzen" für Ausnahmen. Übersteht Neustarts.
- **Anderes Gerät mit demselben Spotify-Konto:** War die Kinder-Musik ≥ 30 s pausiert und läuft
  danach etwas, das KidsPlayer nicht gestartet hat (z. B. Spotify auf dem Eltern-Handy), greift
  KidsPlayer nicht ein: kein Zurückholen, keine Hörzeit, kein Pausieren. Eine neue Kachel oder
  Play übernimmt wieder. Gleichzeitig hören geht mit einem Konto trotzdem nicht (Spotify-Regel).
  TODO(Gerät): Übernahme ohne vorherige Pause prüfen.
- Nachtsperre: Zeitfenster (auch über Mitternacht), in dem ein dunkler Sternenhimmel erscheint und
  die Musik pausiert
- Spotify neu autorisieren / neu verbinden, PIN ändern
- Kiosk beenden/starten, Device Owner entfernen
- Nach 5 falschen PIN-Versuchen wachsende Wartezeit (30 s, 60 s, … max. 15 min)

## Tests

```bash
./gradlew testDebugUnitTest
```

- `ConfigParserTest` – Schema, Validierung, Fehlertoleranz, mitgelieferte Configs
- `PinHasherTest` – Hashing/Salt/Verifikation, Formatfehler, Fehlversuch-Sperre
- `VolumeLimitTest` – Prozent → Lautstärkestufe, Begrenzung
- `NightWindowTest` – Zeitfenster inkl. über Mitternacht, Grenzen, Parsing
- `SleepTimerTest`, `ReconnectBackoffTest`, `ClickThrottleTest`

## Bekannte offene Punkte / TODO

- **App Remote SDK 0.8.0** ist eingebunden. Die im `SpotifyConnector` genutzte API wurde per `javap`
  gegen das echte AAR abgeglichen; die Wiedergabe auf einem echten Gerät ist noch ungeprüft.
- **Spotify Auth 5.0.0** ist eingebunden (aktuell auf Maven Central). Der Redirect-Intent-Filter
  wird im App-Manifest ergänzt, da die Lib keine Manifest-Platzhalter mehr nutzt.
- **Spotify-Oberfläche im Kiosk:** Spotify ist Lock-Task-Paket. Falls Spotify beim Verbinden seine
  Oberfläche zeigt, holt sich KidsPlayer nach 1,5 s den Vordergrund zurück – auf echtem Gerät testen.
- **Bluetooth verbinden** nutzt die versteckte Methode `BluetoothA2dp.connect()` per Reflection
  (Android bietet dafür keine öffentliche API). Auf Android 10 erlaubt; ob es auf Android 11+ noch
  geht, ist ungeprüft. Das Verbinden selbst wurde auf dem P30 Pro noch nicht getestet (TODO).
- **Fokus-Modus / Bildschirm aus**: `lockNow` braucht die Policy `force-lock`, die erst nach dem Setzen
  des Device Owners ergänzt wurde – auf dem P30 Pro deshalb „No active admin … policy #3“. Ausweg
  (auf dem P30 Pro geprüft): während der Sperre Bildschirm-Timeout 5 s und „Beim Laden aktiv lassen“
  aus (beides per Device Owner), danach wieder die alten Werte. Wer den Device Owner neu setzt,
  bekommt `lockNow` (sofort aus statt nach ~8 s).
- **Release-APK (R8-minifiziert)**: auf dem Emulator gestartet (Kacheln, Elternbereich, Client-ID
  speichern). TODO(Gerät): Wiedergabe mit Spotify auf einem echten Gerät – App Remote nutzt Gson und
  Reflection, die Keep-Regeln stehen in `app/proguard-rules.pro`.
- Auf dem Gerät nicht getestet (kein Emulator in der Build-Umgebung): Kiosk-Richtlinien,
  Lautstärkebegrenzung bei verschiedenen Herstellern, Spotify-Verbindung.

## Lizenz

[MIT](LICENSE). Das mitgelieferte Spotify App Remote SDK (`libs/spotify-app-remote/*.aar`) steht unter
der Apache-2.0-Lizenz von Spotify. „Spotify“ ist eine Marke von Spotify AB.
