#!/usr/bin/env bash
# Install KidsPlayer via USB and (optionally) set it up as a kiosk.
#
#   ./scripts/install-kiosk.sh                 download and install the latest GitHub release
#   ./scripts/install-kiosk.sh path/to.apk     install a specific APK (e.g. your own build)
#   ./scripts/install-kiosk.sh --device-owner  additionally set the device owner (enable kiosk)
#
# Requirements: adb on the PATH, phone connected via USB, USB debugging allowed.
# Details: README.md, section "Setup step by step".
set -euo pipefail

REPO="jhofer/kids-android-kiosk"
PKG="ch.kidsplayer"
ADMIN="$PKG/.kiosk.AdminReceiver"
APK=""
OWNER=0

for arg in "$@"; do
  case "$arg" in
    --device-owner) OWNER=1 ;;
    -h|--help) sed -n '2,9p' "$0"; exit 0 ;;
    *) APK="$arg" ;;
  esac
done

say()  { printf '\n\033[1m%s\033[0m\n' "$*"; }
warn() { printf '\033[33mWARNING:\033[0m %s\n' "$*"; }
die()  { printf '\033[31mERROR:\033[0m %s\n' "$*" >&2; exit 1; }

command -v adb >/dev/null || die "adb not found. Install the Android platform tools: https://developer.android.com/tools/releases/platform-tools"

say "1/5 Looking for the device"
devices=$(adb devices | awk 'NR>1 && $2=="device" {print $1}')
count=$(printf '%s' "$devices" | grep -c . || true)
[ "$count" -eq 1 ] || die "Exactly one device must be connected (found: $count). USB debugging on? Tapped 'Allow' on the phone?"
export ANDROID_SERIAL="$devices"
sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "Device: $(adb shell getprop ro.product.model | tr -d '\r') (API $sdk)"
[ "$sdk" -ge 26 ] || die "Android 8.0 (API 26) or newer required."

say "2/5 Checking requirements"
if adb shell pm list packages com.spotify.music | grep -q spotify; then
  echo "Spotify is installed."
else
  warn "Spotify is not installed. KidsPlayer needs the Spotify app (Premium account)."
fi
accounts=$(adb shell dumpsys account 2>/dev/null | tr -d '\r' | sed -n 's/^ *Accounts: *\([0-9]*\).*/\1/p' | head -1)
if [ "${accounts:-0}" -gt 0 ]; then
  warn "The device has $accounts account(s) set up (Google or similar). The device owner can only be set once all of them are removed."
fi

if [ -z "$APK" ]; then
  say "3/5 Downloading the latest release"
  APK="$(mktemp -d)/KidsPlayer.apk"
  curl -fL --progress-bar -o "$APK" "https://github.com/$REPO/releases/latest/download/KidsPlayer.apk" \
    || die "Download failed."
else
  say "3/5 APK: $APK"
  [ -f "$APK" ] || die "File not found: $APK"
fi

say "4/5 Installing"
adb install -r "$APK" || die "Installation failed. INSTALL_FAILED_UPDATE_INCOMPATIBLE means a version signed with a different key is installed (see README, 'Updates via USB')."
adb shell am start -n "$PKG/.MainActivity" >/dev/null

if adb shell dumpsys device_policy 2>/dev/null | grep -A3 "Device Owner" | grep -q "$PKG"; then
  say "5/5 KidsPlayer is already device owner – update done."
  exit 0
fi

say "5/5 Kiosk (device owner)"
if [ "$OWNER" -eq 0 ]; then
  cat <<EOF
KidsPlayer is installed and running. Now on the phone:
  1. Set the parent PIN.
  2. Parent area → Spotify: enter the client ID, tap "Spotify neu autorisieren" (re-authorize).
  3. Enter the config URL, briefly test every tile.
Then enable the kiosk:
  $0 --device-owner        (or: adb shell dpm set-device-owner $ADMIN)
EOF
  exit 0
fi

read -r -p "Set the device owner now? This can only be undone in the parent area or with a factory reset. [y/N] " ok
[[ "$ok" =~ ^[jJyY]$ ]] || { echo "Cancelled."; exit 0; }
adb shell dpm set-device-owner "$ADMIN" || die "Could not set the device owner (usually: an account is still on the device → remove it or factory reset)."
adb shell am start -n "$PKG/.MainActivity" >/dev/null
echo "Done – the kiosk is active. Parent area: press and hold the top-left corner for 3 s."
