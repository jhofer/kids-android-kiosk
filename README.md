# KidsPlayer

Turn an old Android phone into a kid-friendly music player: big cover tiles, huge buttons, no ads,
no search. The music comes from the **Spotify app**, which KidsPlayer remote-controls through the
**Spotify App Remote SDK**. In **kiosk mode** (device owner + lock task) nothing but KidsPlayer
runs (plus Spotify in the background).

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Build | Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`) |
| SDK | minSdk 26, targetSdk 37, compileSdk 37.2 |
| Architecture | MVVM, single app module, manual DI (`AppContainer` in `KidsPlayerApp.kt`) |
| Libraries | Coil 3, kotlinx.serialization, DataStore, Spotify Auth (Maven), Spotify App Remote (local AAR) |
| License | [MIT](LICENSE) – open source, contributions welcome |

> KidsPlayer is a private hobby project and is not affiliated with Spotify.
> The app's user interface is in **German**; this guide quotes the German labels with a translation.

<p align="center">
  <img src="docs/screenshots/01-home.png" width="200" alt="Home screen">
  <img src="docs/screenshots/05-focus-settings.png" width="200" alt="Parent area">
  <img src="docs/screenshots/07-daily-limit-hourglass.png" width="200" alt="Daily limit reached">
</p>

**→ [User guide with screenshots](#user-guide)** · [How does the screen lock work?](#how-does-the-screen-lock-work)

## Quick start

If you don't want to build it yourself:

1. Check the [requirements](#requirements).
2. [Create a Spotify app in the developer dashboard](#1-spotify-developer-dashboard) using the
   SHA1 fingerprint of the release APK (see below).
3. [Prepare the phone](#2-prepare-the-phone) (factory reset, no Google account, install Spotify).
4. Run the install script – it downloads the latest APK from the
   [GitHub releases](https://github.com/jhofer/kids-android-kiosk/releases/latest):

   ```bash
   ./scripts/install-kiosk.sh                                   # macOS / Linux / Git Bash
   ```
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\install-kiosk.ps1   # Windows
   ```

5. On the phone: set a PIN → parent area → enter the **Client ID** → **„Spotify neu autorisieren“**
   (re-authorize Spotify) → enter the config URL.
6. Enable the kiosk: `./scripts/install-kiosk.sh --device-owner` (or `-DeviceOwner`).

## User guide

This is what KidsPlayer looks like in everyday use. The screenshots come from the emulator: without
Spotify the tiles only show placeholders; on the phone they show the album covers. The hourglass and
the moon are from a real device.

### For the kids

<img src="docs/screenshots/01-home.png" width="240" align="right" alt="Home screen with tiles">

- **Tap a tile** – the album or playlist starts from the beginning and the player opens with big
  buttons: pause/play, next, previous, repeat song, back to the overview.
- **When an album ends**, the next tile starts automatically. Spotify does not play unrelated
  "similar" songs.
- **Bluetooth button** (top right): kids pick a paired headphone or speaker themselves, or switch
  back to the phone speaker.
- **Pull down** to reload the tiles.
- No text, no search, no ads. Problems (e.g. Spotify not connected) show up as a sleeping moon,
  never as an error message.

Portrait and landscape both work:

<img src="docs/screenshots/02-home-landscape.png" width="520" alt="Home screen in landscape">
<br clear="right">

### For parents

<img src="docs/screenshots/03-pin.png" width="200" align="right" alt="PIN entry">

**Open the parent area:** **press and hold the top-left corner for 3 seconds**, then enter the
parent PIN. The corner works everywhere on the kids' screens, including the black screen, the
hourglass and the moon. Kids see nothing there they could tap.

<br clear="right">

| Top | Middle | Bottom |
|:---:|:---:|:---:|
| <img src="docs/screenshots/04-parents.png" width="230" alt="Parent area, top"> | <img src="docs/screenshots/05-focus-settings.png" width="230" alt="Focus mode, shake, daily limit"> | <img src="docs/screenshots/06-night-kiosk.png" width="230" alt="Night lock, Bluetooth, kiosk"> |
| Spotify (client ID, authorization), content (config URL), max. volume | Focus mode with timings, shake, daily limit | Night lock, pair Bluetooth, stop/remove kiosk, change PIN |

What the settings do:

| Setting (German label) | Effect |
|---|---|
| **Max. volume** („Maximale Lautstärke“) | Can't go louder, not even with the volume keys. |
| **Sleep timer** („Schlaf-Timer“) | Music stops X minutes after it started. |
| **Focus mode** („Fokus-Modus“) | Screen turns off once a song is chosen; lock after endless zapping (see [below](#how-does-the-screen-lock-work)). |
| **Shake** („Schütteln“) | Shaking the phone hard three times pauses the music. |
| **Daily limit** („Tageslimit“) | After X minutes of listening per day the music pauses and an hourglass shows until midnight. „+15 min für heute“ (+15 min today) and „Heute zurücksetzen“ (reset today) for exceptions. |
| **Night lock** („Nachtsperre“) | During a time window (e.g. 19:30 – 06:30) the music pauses; moon and stars. |
| **Kiosk mode** („Kiosk-Modus“) | „Kiosk beenden (Wartung)“ (stop kiosk, maintenance) unlocks the phone briefly, e.g. for updates or Wi-Fi. |

**Locked and not sure why?** The top of the parent area then says which lock is active, with the
matching button to lift it:

| Daily limit reached | Night lock | Notice in the parent area |
|:---:|:---:|:---:|
| <img src="docs/screenshots/07-daily-limit-hourglass.png" width="200" alt="Hourglass"> | <img src="docs/screenshots/08-night-moon.png" width="360" alt="Moon"> | <img src="docs/screenshots/09-lock-notice.png" width="200" alt="Notice: daily limit reached"> |

### How does the screen lock work?

**Focus mode** keeps kids from staring at the screen or endlessly jumping between songs. The idea:
**once something is chosen, kids listen – the screen isn't needed any more.**

```mermaid
stateDiagram-v2
    direction LR
    Free: Free (kid chooses)
    Chosen: Song chosen (screen off)
    Penalty: Zapping lock (music off, 5 min)
    Free --> Chosen: song plays 10 s without a change
    Chosen --> Free: song ends, is changed or paused
    Free --> Penalty: kept switching for 1 min
    Penalty --> Free: after 5 min
```

1. **Song chosen → screen off.** When the kid taps a tile and the song plays for **10 seconds**
   without a change, the screen turns off (immediately as device owner, otherwise black and off
   after a few seconds). The music keeps playing. If the screen is woken up, e.g. with the power
   button, it stays black, swallows all taps and turns off again after 5 s.
2. **Song ends → free.** When the song ends (or is changed, restarted or paused), the screen can be
   used again. Songs that follow **on their own** (the rest of the album) don't lock again –
   otherwise the screen would stay black for a whole album. Only a new choice by the kid locks again.
3. **Zapping → break.** If the kid keeps tapping something else for **1 minute** without staying
   with a song, the music stops and everything is locked for **5 minutes**. A zapping phase ends
   after 30 s without a tap.

**Bars at the screen edge** show what is about to happen, so the lock never comes as a surprise:

| Bar | Meaning |
|---|---|
| 🟦 left (blue) | fills while the chosen song plays; full = screen turns off |
| 🟧 right (orange) | fills while zapping; full = 5-minute lock |
| 🟪 bottom (purple) | listening time used of the daily limit |

The 10 s and 1 min can be changed in the parent area (5 s to 1 min and 30 s to 5 min), focus mode
can be switched off entirely, and „Sperre jetzt aufheben“ (lift lock now) ends a running lock. The
parent area is reachable from the black screen too, via the top-left corner.

## Requirements

**Phone (the kids' device)**

- Android **8.0 (API 26)** or newer. Tested: Huawei P30 Pro (Android 10). An old phone is fine.
- Can be **reset**: device owner can only be set on a device **without accounts** (Google,
  Samsung, Huawei …) – in practice that means a factory reset.
- **Spotify app** installed and signed in with a **Spotify Premium** account (e.g. a kid's account
  in a Family plan). Without Premium, App Remote can't start specific albums.
- Wi-Fi for the setup; afterwards downloaded albums also play offline.

**Computer (setup only)**

- **adb** (Android platform tools): <https://developer.android.com/tools/releases/platform-tools>,
  on the `PATH`. On Windows you may need the manufacturer's USB driver.
- USB cable (data, not charge-only).
- To build it yourself: JDK 17+, Android SDK (see [Building](#building)).

**Spotify developer account** (free, any Spotify login): the app needs its own **client ID** from
the [developer dashboard](https://developer.spotify.com/dashboard). In *development mode* only
accounts allow-listed there (max. 25) may use the app – so the kid's account must be added.

**Content:** a publicly readable JSON file with the tiles (e.g. a GitHub Gist), see
[Configuring content](#configuring-content).

### Release APK

The APKs under [Releases](https://github.com/jhofer/kids-android-kiosk/releases) contain **no**
client ID – it is entered in the parent area. Enter this in the Spotify dashboard for the release APK:

| | |
|---|---|
| Package name | `ch.kidsplayer` |
| SHA1 fingerprint | `92:A4:DE:2A:52:F7:B9:DB:FE:A8:03:BB:F7:54:28:5C:AC:38:37:94` |
| Redirect URI | `kidsplayer://callback` |

TODO (unverified): that Spotify accepts the same package + SHA1 in dashboard apps of different
developers.

If you build it yourself, sign with your own key and register its fingerprint (see below). A
self-built APK can **not** be installed over a release APK (or vice versa) – Android requires the
same signing key for updates.

## Project structure

```
├── app/src/main/java/ch/kidsplayer/
│   ├── KidsPlayerApp.kt        Application + AppContainer (manual DI)
│   ├── MainActivity.kt         single activity, HOME launcher, kiosk entry, Spotify auth
│   ├── config/                 ContentConfig (JSON schema), ConfigParser, ConfigRepository
│   ├── data/                   SettingsStore (DataStore), CoverCache, PinHasher
│   ├── player/                 SpotifyConnector, SpotifyAuth, VolumeEnforcer, SleepTimer, ParentalControls
│   ├── kiosk/                  AdminReceiver, KioskManager, NightWindow (night lock)
│   └── ui/                     MainViewModel, home/, player/, parents/, night/, common/, theme/
├── app/src/main/assets/default-config.json   bundled fallback config
├── app/src/test/…              unit tests
├── libs/spotify-app-remote/    App Remote AAR (used directly by app/) + stub module if it is missing
├── docs/config.example.json    example config
└── docs/screenshots/           screenshots for this guide
```

## Building

1. Install the Android SDK (Android Studio or `cmdline-tools`) and JDK 17+.
2. The **Spotify App Remote SDK** is already in `libs/spotify-app-remote/` (see below).
3. Create `local.properties` in the project root (it is **not** committed):

   ```properties
   sdk.dir=/path/to/android-sdk
   SPOTIFY_CLIENT_ID=your_client_id_from_the_dashboard
   SPOTIFY_REDIRECT_URI=kidsplayer://callback
   # optional: config URL prefilled on first start
   KIDSPLAYER_CONFIG_URL=https://example.blob.core.windows.net/kidsplayer/config.json
   # optional: your own release key (otherwise the debug keystore signs the release)
   RELEASE_STORE_FILE=/path/to/kidsplayer.jks
   RELEASE_STORE_PASSWORD=…
   RELEASE_KEY_ALIAS=kidsplayer
   RELEASE_KEY_PASSWORD=…
   ```

   The values reach the app via `BuildConfig` – client ID and redirect URI never appear in the code.
   They can also be set as environment variables or Gradle properties (`-PKEY=…`).
   The client ID is only a default: it can be changed in the parent area at any time.

4. Build and test:

   ```bash
   ./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/app-debug.apk
   ./gradlew testDebugUnitTest      # unit tests
   ./gradlew assembleRelease        # APK: app/build/outputs/apk/release/app-release.apk (R8-minified)
   ```

### Publishing a release

```bash
./gradlew assembleRelease -PSPOTIFY_CLIENT_ID=        # without a built-in client ID
cp app/build/outputs/apk/release/app-release.apk KidsPlayer.apk
gh release create v1.x.y KidsPlayer.apk --title "KidsPlayer 1.x.y" --notes "…"
```

The file name `KidsPlayer.apk` matters: the install scripts download
`releases/latest/download/KidsPlayer.apk`. Bump `versionCode`/`versionName` in
`app/build.gradle.kts` first.

### Spotify SDK (App Remote)

The App Remote SDK is **not** on Maven Central, so it lives in the repo:
`libs/spotify-app-remote/spotify-app-remote-release-0.8.0.aar` (from the GitHub releases of
<https://github.com/spotify/android-sdk/releases>, Apache-2.0). To update, put the new
`spotify-app-remote-release-<version>.aar` into the same folder (remove the old one). The module
picks it up automatically and also adds the required Gson dependency.

> If **no** AAR is in the folder, the project still builds – against small API stubs in
> `libs/spotify-app-remote/src/stub`. The app then permanently shows the "music sleeping" symbol and
> the parent area names the reason. Real playback requires the AAR. Gradle prints a warning.

The **Spotify Auth library** (`com.spotify.android:auth`) comes from Maven Central as usual.

---

## Setup step by step

### 1. Spotify developer dashboard

1. Log in at <https://developer.spotify.com/dashboard> with a Spotify account (e.g. a parent's) and
   choose **"Create app"**.
2. Pick any name/description. Under **"Which API/SDKs are you planning to use?"** select **Android**.
3. Enter the **redirect URI** – exactly the same value as `SPOTIFY_REDIRECT_URI` in
   `local.properties`, e.g. `kidsplayer://callback`.
4. Under **Android packages** enter:
   - **Package name:** `ch.kidsplayer`
   - **SHA1 fingerprint** of the key you sign the app with:
     ```bash
     # Debug build (default debug keystore):
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey \
             -storepass android -keypass android | grep SHA1
     # Release build: same with your own keystore/alias
     ```
     Different fingerprints for debug and release → register both.
   For the ready-made release APK: use the fingerprint from [Release APK](#release-apk).
5. Note the **client ID**: it goes into the „Client-ID“ field in the parent area later (if you
   build yourself, you can also preset it as `SPOTIFY_CLIENT_ID` in `local.properties`).
6. While the app is in **development mode**, only allow-listed users may use it: under
   **Settings → User Management** add the **kid's Spotify account** (name + e-mail).
7. Important: the account on the phone needs **Spotify Premium** (e.g. part of a Family plan) –
   without Premium App Remote can't start specific albums/playlists.

### 2. Prepare the phone

1. **Factory reset** the old phone (Settings → System → Reset).
2. During the initial setup add **no Google account** (otherwise the app can't become device owner
   later). Connecting to Wi-Fi is enough. Don't set up a screen lock (PIN/pattern) – otherwise the
   keyguard can't be disabled in kiosk mode.
3. **Install Spotify** – without a Google account e.g. from a trustworthy APK source or via
   `adb install` (the Play Store needs an account; alternatively add an account briefly, install
   Spotify and **remove the account completely** before step 4).
4. Sign in to Spotify with the **kid's account**.
5. **Download** the albums/playlists you want in Spotify (download toggle) so they also play
   without Wi-Fi.
6. Optional: in Spotify's settings disable explicit content and turn off autoplay.
7. Enable **developer options** (tap the build number 7×) and turn on **USB debugging**.

### 3. Install the app and authorize Spotify

1. Connect the phone via USB, confirm "Allow USB debugging" on the phone, then:
   - release build: `./scripts/install-kiosk.sh` or
     `powershell -ExecutionPolicy Bypass -File scripts\install-kiosk.ps1`
   - your own build: `./scripts/install-kiosk.sh app/build/outputs/apk/release/app-release.apk`
     (or `./gradlew installDebug`)

   The script checks the Android version, Spotify and existing accounts, then installs and starts
   the app.
2. Open KidsPlayer. On **first start** you set the **parent PIN** (4–8 digits, entered twice). The
   PIN is only stored as a salted PBKDF2 hash in DataStore.
3. The **parent area** opens next:
   - Under **Spotify** enter the **client ID** and tap „Client-ID speichern“ (save client ID) – not
     needed if it was preset at build time.
   - Tap „Spotify neu autorisieren“ (re-authorize Spotify) → Spotify asks once for permission
     (scope `app-remote-control`) → confirm. The status switches to „Verbunden“ (connected).
   - Enter the **config URL** and tap „URL speichern“ (save URL) (see [content](#configuring-content)).
   - Adjust max. volume, sleep timer and night lock as you like.
4. Ideally tap every tile once now and check that the music plays.

Do this authorization **before** enabling the kiosk: if Spotify needs to open a browser for the
login, the browser is blocked in kiosk mode.

### 4. Set the device owner (enable the kiosk)

Connect the phone via USB, then:

```bash
./scripts/install-kiosk.sh --device-owner      # asks before setting the device owner
# or directly:
adb shell dpm set-device-owner ch.kidsplayer/.kiosk.AdminReceiver
```

Expected output: `Success: Device owner set to package ch.kidsplayer`.
Errors like *"Not allowed to set the device owner because there are already some accounts on the
device"* mean an account is still set up (Google, Samsung, …) → remove it or factory reset.

Then open KidsPlayer once (or press Home). The app:

- sets `setLockTaskPackages(ch.kidsplayer, com.spotify.music)`,
- disables notifications, home and overview buttons via `setLockTaskFeatures(NONE)`,
- disables the status bar (`setStatusBarDisabled`) and the lock screen (`setKeyguardDisabled`),
- forbids safe mode and makes itself the permanent **home screen (HOME)**,
- calls `startLockTask()`.

The parent area then shows „Aktiv“ (active) under „Kiosk-Modus“. Without device owner the app runs
normally and shows a notice there.

The screen timeout stays active (battery!). After switching on, the app always shows the overview.

**Updates via USB:** USB debugging stays allowed in the kiosk. A new APK can be installed at any
time with `./scripts/install-kiosk.sh` (latest release) or `adb install -r <apk>` – **as long as it
is signed with the same key** (debug builds: `%USERPROFILE%\.android\debug.keystore`, back it up!).
Android rejects an APK signed differently; then the only way is to remove the device owner and set
everything up again. The SHA-1 in the Spotify dashboard also depends on this key.

### 5. Emergency exit: leave the kiosk / remove the device owner

**Open the parent area:** press and **hold the top-left corner for 3 seconds** → enter the PIN.
(Also works on the night screen.)

- „Kiosk beenden (Wartung)“ (stop kiosk, maintenance) – ends the lock task and shows the status bar
  again, e.g. to change Wi-Fi or update Spotify. KidsPlayer stays the home screen. With
  „Kiosk wieder starten“ (restart kiosk) or after a reboot the kiosk is active again.
- „Device Owner entfernen …“ (remove device owner) – reverts all policies and gives up the device
  owner rights (`clearDeviceOwnerApp`). KidsPlayer is then a normal app, can be uninstalled, and
  the default launcher can be chosen again (Settings → Apps → Default apps → Home screen).

**Forgot the PIN?**

- Via adb this only works if the app was installed as `testOnly`
  (`adb shell dpm remove-active-admin ch.kidsplayer/.kiosk.AdminReceiver`) – for normal builds
  Android refuses this for device owners.
- What remains is a **factory reset** from the recovery menu (device off, then depending on the
  manufacturer e.g. power + volume up). This wipes everything including the device owner.

---

## Configuring content

Parents maintain a JSON file and put it somewhere publicly readable, e.g. **Azure Blob** (container
with anonymous read access) or a **GitHub Gist** (link to "Raw").
Example: [`docs/config.example.json`](docs/config.example.json)

```json
{
  "version": 1,
  "items": [
    {
      "id": "favourites",
      "title": "Favourite songs",
      "spotifyUri": "spotify:playlist:…",
      "coverUrl": "https://…/favourites.jpg",
      "color": "#FFC86B"
    }
  ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `version` | no (default 1) | schema version; higher versions are rejected |
| `id` | yes | unique identifier, e.g. `dragon-1` |
| `title` | no | not displayed, only for screen readers / parent area |
| `spotifyUri` | yes | `spotify:album:…`, `spotify:playlist:…` or `spotify:track:…` (in Spotify: Share → *Copy Spotify URI*, or the ID from the link `open.spotify.com/album/<ID>`) |
| `coverUrl` | no | image (square, ~600×600) – stored locally |
| `color` | no | tile colour `#RRGGBB` (placeholder while there is no cover) |

Invalid entries (e.g. a wrong URI) are skipped; the parent area reports how many.

### Albums from a playlist (`playlistAlbums`)

Instead of listing every album, you can name playlists. The app then shows **every album that has
at least one song in the playlist** as its own tile (cover and title from Spotify, in playlist
order, without duplicates). Fixed `items` come first, the playlist albums after them.

```json
{
  "version": 1,
  "items": [],
  "playlistAlbums": [
    "https://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t?si=…"
  ]
}
```

- Shared links (*Share → Copy link*; parameters like `?si=` don't matter) or
  `spotify:playlist:<ID>` are allowed.
- They are read via the **Spotify Web API** with the login from the parent area
  („Spotify neu autorisieren“ – needed once after updating, because of the extra playlist
  permissions). Since 2026 Spotify only lets *development mode* apps read playlists that the
  signed-in account **owns** or **collaborates** on. For other playlists: copy them into your own
  playlist in Spotify and use that link.
- The albums are refreshed on start and with „Inhalte neu laden“ (reload content) and cached in
  `filesDir/playlist-albums-cache.json` – offline, the last known albums stay visible. Errors
  (foreign playlist, missing authorization) are shown in the parent area.

**Load order:** remote URL → local cache of the last successful version →
`assets/default-config.json`. Covers are stored in `filesDir/covers` so the overview is complete
offline too. „Inhalte neu laden“ in the parent area fetches the file immediately.

**Gist tip:** the "Raw" URL of a gist contains a commit ID. To always get the newest version, use
the URL without the commit ID: `https://gist.githubusercontent.com/<user>/<gist-id>/raw/config.json`.

## Features

**Kids:**
- Overview with big, rounded cover tiles (2 columns portrait, 3–4 landscape), no text.
- Tapping starts playback and opens the player: big cover, play/pause, next, previous, repeat
  (repeat current song, glows yellow when on), back to overview – all buttons ≥ 96 dp.
  A new choice in the overview turns repeat off again.
- Protection against wild tapping (throttle); the back button never leaves the app.
- Problems (Spotify not connected etc.) only show a big, sleeping moon.
- **Track number** in the player (e.g. "3/22") when the tile is an album. The track list comes from
  the Web API (once per album and app run); without authorization or network it is simply omitted.
- **Reload:** **pull the overview down far** (much further than usual) → config and playlist albums
  are read again. Otherwise this happens on app start, with „Inhalte neu laden“ in the parent area
  and after „Spotify neu autorisieren“.
- **Bluetooth button** top right in the overview (no PIN): shows „Handy“ (phone) and all *paired*
  headphones/speakers as big buttons; tapping connects (turns Bluetooth on if needed), „Handy“
  disconnects again. Blue = connected. Parents pair new devices (parent area →
  „Bluetooth-Einstellungen öffnen“ – pauses the kiosk briefly; with Back it's active again).

**Parents (hidden, PIN-protected):**
- Set the config URL, reload content, see load status/errors
- Max. volume in % (enforced continuously via `AudioManager`, also against hardware keys)
- Sleep timer (playback stops X minutes after the start; tapping again doesn't extend it)
- **Album ends → next tile**: instead of Spotify autoplay (unrelated, similar songs), after the last
  song the album of the next tile starts at song 1 – also with "next" on the last song (e.g. a
  single); after the last tile, the first one again. Detection: the song's album, or for playlists
  the context type `music_autoplay`. Verified on the P30 Pro (single: next and natural end).
  TODO (device): playlist tile.
- **Focus mode** (against zapping, on by default): when a song the kid tapped plays for 10 s,
  KidsPlayer turns the screen off. If it is turned on again, it is black (small red dot top left),
  doesn't react and turns off again after a few seconds – until the song ends. Then the album keeps
  playing normally without locking again; only a new choice locks again. If the kid zaps for 60 s
  without choosing a song: music off, screen off, locked for 5 min. The parent corner works on the
  black screen too; in the parent area „Sperre jetzt aufheben“ (lift lock now) or switch it off.
  Both times (default 10 s and 60 s) are configurable in the parent area.
  Thin bars at the screen edge show when the automatic lock comes: **left (blue)** until the screen
  turns off for the chosen song, **right (orange)** until the zapping lock kicks in, **bottom
  (purple)** how much of the daily limit is used. 12 dp away from the edge because of the P30 Pro's
  curved display (verified there).
- **Shake stops the music** (on by default, can be switched off in the parent area): three strong
  jolts (≥ 2.5 g) within 1.5 s pause playback. The sensor only runs while music plays.
  TODO (device): Android 9+ doesn't deliver sensor data to background apps – check whether it works
  with the screen off (focus mode).
- **Daily limit** (default 90 min; choose off/30/60/90/120/180): only real playback counts; when the
  limit is reached the music pauses and an hourglass on a starry sky shows until midnight (night
  lock: moon). The top of the parent area shows which lock is active.
  „+15 min für heute“ and „Heute zurücksetzen“ for exceptions. Survives reboots.
- **Other device with the same Spotify account:** if the kids' music was paused for ≥ 30 s and then
  something plays that KidsPlayer didn't start (e.g. Spotify on a parent's phone), KidsPlayer stays
  out of it: no taking playback back, no listening time, no pausing. A new tile or play takes over
  again. Listening at the same time still isn't possible with one account (Spotify rule).
  TODO (device): check a takeover without a pause before it.
- Night lock: a time window (also across midnight) in which a dark starry sky appears and the music
  pauses
- Re-authorize / reconnect Spotify, change PIN
- Stop/start kiosk, remove device owner
- After 5 wrong PIN attempts an increasing wait time (30 s, 60 s, … max. 15 min)

## Tests

```bash
./gradlew testDebugUnitTest
```

- `ConfigParserTest` – schema, validation, fault tolerance, bundled configs
- `PinHasherTest` – hashing/salt/verification, format errors, lockout after failed attempts
- `VolumeLimitTest` – percent → volume step, limiting
- `NightWindowTest` – time windows incl. across midnight, boundaries, parsing
- `FocusGuardTest`, `ContentGuardTest`, `ShakeDetectorTest`, `DailyUsageTest`
- `SleepTimerTest`, `ReconnectBackoffTest`, `ClickThrottleTest`

## Known open issues / TODO

- **App Remote SDK 0.8.0** is included. The API used in `SpotifyConnector` was checked with `javap`
  against the real AAR.
- **Spotify Auth 5.0.0** is included (current on Maven Central). The redirect intent filter is added
  in the app manifest because the library no longer uses manifest placeholders.
- **Spotify UI in the kiosk:** Spotify is a lock-task package. If Spotify shows its UI while
  connecting, KidsPlayer takes the foreground back after 1.5 s – test on a real device.
- **Connecting Bluetooth** uses the hidden method `BluetoothA2dp.connect()` via reflection (Android
  has no public API for it). Allowed on Android 10; unverified on Android 11+. Connecting itself has
  not been tested on the P30 Pro yet (TODO).
- **Focus mode / screen off:** `lockNow` needs the `force-lock` policy, which was only added after
  the device owner had been set – hence "No active admin … policy #3" on the P30 Pro. Workaround
  (verified on the P30 Pro): during the lock, screen timeout 5 s and "stay awake while charging" off
  (both via device owner), afterwards the old values again. Setting the device owner again gives
  `lockNow` (off immediately instead of after ~8 s).
- **Release APK (R8-minified):** started on the emulator (tiles, parent area, saving the client ID).
  TODO (device): playback with Spotify on a real device – App Remote uses Gson and reflection; the
  keep rules are in `app/proguard-rules.pro`.

## License

[MIT](LICENSE). The bundled Spotify App Remote SDK (`libs/spotify-app-remote/*.aar`) is licensed by
Spotify under Apache-2.0. "Spotify" is a trademark of Spotify AB.
