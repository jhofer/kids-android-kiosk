#!/usr/bin/env bash
# KidsPlayer per USB installieren und (auf Wunsch) als Kiosk einrichten.
#
#   ./scripts/install-kiosk.sh                 neuestes GitHub-Release laden und installieren
#   ./scripts/install-kiosk.sh pfad/zur.apk    bestimmtes APK installieren (z. B. eigener Build)
#   ./scripts/install-kiosk.sh --device-owner  zusätzlich Device Owner setzen (Kiosk aktivieren)
#
# Voraussetzungen: adb im PATH, Handy per USB verbunden, USB-Debugging erlaubt.
# Details: README.md, Abschnitt "Als Kiosk einrichten".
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
warn() { printf '\033[33mWARNUNG:\033[0m %s\n' "$*"; }
die()  { printf '\033[31mFEHLER:\033[0m %s\n' "$*" >&2; exit 1; }

command -v adb >/dev/null || die "adb nicht gefunden. Android Platform-Tools installieren: https://developer.android.com/tools/releases/platform-tools"

say "1/5 Gerät suchen"
devices=$(adb devices | awk 'NR>1 && $2=="device" {print $1}')
count=$(printf '%s' "$devices" | grep -c . || true)
[ "$count" -eq 1 ] || die "Genau ein Gerät muss verbunden sein (gefunden: $count). USB-Debugging an? Auf dem Handy 'Zulassen' getippt?"
export ANDROID_SERIAL="$devices"
sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "Gerät: $(adb shell getprop ro.product.model | tr -d '\r') (API $sdk)"
[ "$sdk" -ge 26 ] || die "Android 8.0 (API 26) oder neuer nötig."

say "2/5 Voraussetzungen prüfen"
if adb shell pm list packages com.spotify.music | grep -q spotify; then
  echo "Spotify ist installiert."
else
  warn "Spotify ist nicht installiert. KidsPlayer braucht die Spotify-App (Premium-Konto)."
fi
accounts=$(adb shell dumpsys account 2>/dev/null | tr -d '\r' | sed -n 's/^ *Accounts: *\([0-9]*\).*/\1/p' | head -1)
if [ "${accounts:-0}" -gt 0 ]; then
  warn "Auf dem Gerät sind $accounts Konten eingerichtet (Google o. Ä.). Device Owner lässt sich erst setzen, wenn alle entfernt sind."
fi

if [ -z "$APK" ]; then
  say "3/5 Neuestes Release herunterladen"
  APK="$(mktemp -d)/KidsPlayer.apk"
  curl -fL --progress-bar -o "$APK" "https://github.com/$REPO/releases/latest/download/KidsPlayer.apk" \
    || die "Download fehlgeschlagen."
else
  say "3/5 APK: $APK"
  [ -f "$APK" ] || die "Datei nicht gefunden: $APK"
fi

say "4/5 Installieren"
adb install -r "$APK" || die "Installation fehlgeschlagen. Bei INSTALL_FAILED_UPDATE_INCOMPATIBLE ist eine anders signierte Version installiert (siehe README, 'Updates')."
adb shell am start -n "$PKG/.MainActivity" >/dev/null

if adb shell dumpsys device_policy 2>/dev/null | grep -A3 "Device Owner" | grep -q "$PKG"; then
  say "5/5 KidsPlayer ist bereits Device Owner – Update fertig."
  exit 0
fi

say "5/5 Kiosk (Device Owner)"
if [ "$OWNER" -eq 0 ]; then
  cat <<EOF
KidsPlayer ist installiert und gestartet. Jetzt auf dem Handy:
  1. Eltern-PIN festlegen.
  2. Elternbereich → Spotify: Client-ID eintragen, "Spotify neu autorisieren".
  3. Config-URL eintragen, jede Kachel kurz testen.
Danach den Kiosk aktivieren:
  $0 --device-owner        (oder: adb shell dpm set-device-owner $ADMIN)
EOF
  exit 0
fi

read -r -p "Device Owner jetzt setzen? Das lässt sich nur im Elternbereich oder per Factory Reset rückgängig machen. [j/N] " ok
[[ "$ok" =~ ^[jJyY]$ ]] || { echo "Abgebrochen."; exit 0; }
adb shell dpm set-device-owner "$ADMIN" || die "Device Owner konnte nicht gesetzt werden (meist: noch ein Konto auf dem Gerät → entfernen oder Factory Reset)."
adb shell am start -n "$PKG/.MainActivity" >/dev/null
echo "Fertig – der Kiosk ist aktiv. Elternbereich: oben links 3 s gedrückt halten."
