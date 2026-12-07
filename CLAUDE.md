# KidsPlayer – notes for Claude

Android kiosk app (Kotlin, Jetpack Compose, Material 3) for kids: Spotify albums as tiles.
Architecture, setup and configuration: `README.md`.

## Language

- **Chat replies to the user: German.**
- **Everything in the repo is English:** code comments, identifiers, log messages, commit
  messages, documentation, `NOTICE`, `docs/`, install scripts (comments and output), GitHub
  release notes.
- **Exception: the app's user interface stays German** (all texts users can see, including the
  parent area and error/status messages shown there). Tests that compare against those texts keep
  them German too.
- Documentation lives in `README.md` only (no extra doc files, no German copy). Quote German UI
  labels and translate them, e.g. „Spotify neu autorisieren“ (re-authorize Spotify). Screenshots
  are in `docs/screenshots/`.

## Workflow

- Commit and push directly on **`main`**, no feature branches.
- Build and test after every change:
  `./gradlew assembleDebug testDebugUnitTest lintDebug`
- Mark anything that can't be verified (e.g. only on a real device) as `TODO`.

## User interface

- **Always support portrait and landscape.** Check every new or changed screen in both
  orientations; height is tight in landscape (no tall headers, prefer buttons on the side).
- Kids' UI without text, big buttons (≥ 96 dp), protection against multi-tapping (`ClickThrottle`).
- After UI changes send **emulator screenshots** (portrait and landscape) to the user.
  Emulator: AVD `kidsplayer34` (API 34); newer system images crash on this machine.
  Rotate: `adb shell settings put system user_rotation 1` (0 = portrait).

## Device

- Test device: Huawei P30 Pro (Android 10), device owner / kiosk active.
- Updates via `adb install -r` – only with the same debug keystore
  (`%USERPROFILE%\.android\debug.keystore`), otherwise Android rejects the update.
- adb from Git Bash: `export MSYS_NO_PATHCONV=1` for device paths.
