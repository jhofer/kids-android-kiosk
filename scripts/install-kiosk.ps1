# KidsPlayer per USB installieren und (auf Wunsch) als Kiosk einrichten – Windows-Variante.
#
#   .\scripts\install-kiosk.ps1                      neuestes GitHub-Release laden und installieren
#   .\scripts\install-kiosk.ps1 -Apk pfad\zur.apk    bestimmtes APK installieren
#   .\scripts\install-kiosk.ps1 -DeviceOwner         zusätzlich Device Owner setzen (Kiosk aktivieren)
#
# Voraussetzungen: adb im PATH, Handy per USB verbunden, USB-Debugging erlaubt.
# Details: README.md, Abschnitt "Als Kiosk einrichten".
param([string]$Apk = "", [switch]$DeviceOwner)
$ErrorActionPreference = "Stop"

$Repo = "jhofer/kids-android-kiosk"
$Pkg = "ch.kidsplayer"
$Admin = "$Pkg/.kiosk.AdminReceiver"

function Say($t) { Write-Host "`n$t" -ForegroundColor Cyan }
function Warn($t) { Write-Host "WARNUNG: $t" -ForegroundColor Yellow }
function Die($t) { Write-Host "FEHLER: $t" -ForegroundColor Red; exit 1 }
function Invoke-AdbChecked { & adb @args; if ($LASTEXITCODE -ne 0) { throw "adb $args fehlgeschlagen" } }

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Die "adb nicht gefunden. Android Platform-Tools installieren: https://developer.android.com/tools/releases/platform-tools"
}

Say "1/5 Gerät suchen"
$devices = @(adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" } | ForEach-Object { ($_ -split "\t")[0] })
if ($devices.Count -ne 1) { Die "Genau ein Gerät muss verbunden sein (gefunden: $($devices.Count)). USB-Debugging an? Auf dem Handy 'Zulassen' getippt?" }
$env:ANDROID_SERIAL = $devices[0]
$sdk = [int]((adb shell getprop ro.build.version.sdk).Trim())
Write-Host "Gerät: $((adb shell getprop ro.product.model).Trim()) (API $sdk)"
if ($sdk -lt 26) { Die "Android 8.0 (API 26) oder neuer nötig." }

Say "2/5 Voraussetzungen prüfen"
if (adb shell pm list packages com.spotify.music | Select-String spotify) { Write-Host "Spotify ist installiert." }
else { Warn "Spotify ist nicht installiert. KidsPlayer braucht die Spotify-App (Premium-Konto)." }
$acc = adb shell dumpsys account | Select-String "^\s*Accounts:\s*(\d+)" | Select-Object -First 1
if ($acc -and [int]$acc.Matches[0].Groups[1].Value -gt 0) {
    Warn "Auf dem Gerät sind Konten eingerichtet (Google o. Ä.). Device Owner lässt sich erst setzen, wenn alle entfernt sind."
}

if (-not $Apk) {
    Say "3/5 Neuestes Release herunterladen"
    $Apk = Join-Path ([IO.Path]::GetTempPath()) "KidsPlayer.apk"
    Invoke-WebRequest "https://github.com/$Repo/releases/latest/download/KidsPlayer.apk" -OutFile $Apk
} else {
    Say "3/5 APK: $Apk"
    if (-not (Test-Path $Apk)) { Die "Datei nicht gefunden: $Apk" }
}

Say "4/5 Installieren"
& adb install -r $Apk
if ($LASTEXITCODE -ne 0) { Die "Installation fehlgeschlagen. Bei INSTALL_FAILED_UPDATE_INCOMPATIBLE ist eine anders signierte Version installiert (siehe README, 'Updates')." }
Invoke-AdbChecked shell am start -n "$Pkg/.MainActivity" | Out-Null

$policy = (adb shell dumpsys device_policy) -join "`n"
if ($policy -match "Device Owner[\s\S]{0,300}$([regex]::Escape($Pkg))") {
    Say "5/5 KidsPlayer ist bereits Device Owner – Update fertig."
    exit 0
}

Say "5/5 Kiosk (Device Owner)"
if (-not $DeviceOwner) {
    Write-Host @"
KidsPlayer ist installiert und gestartet. Jetzt auf dem Handy:
  1. Eltern-PIN festlegen.
  2. Elternbereich → Spotify: Client-ID eintragen, "Spotify neu autorisieren".
  3. Config-URL eintragen, jede Kachel kurz testen.
Danach den Kiosk aktivieren:
  .\scripts\install-kiosk.ps1 -DeviceOwner     (oder: adb shell dpm set-device-owner $Admin)
"@
    exit 0
}

$ok = Read-Host "Device Owner jetzt setzen? Das lässt sich nur im Elternbereich oder per Factory Reset rückgängig machen. [j/N]"
if ($ok -notmatch "^[jJyY]$") { Write-Host "Abgebrochen."; exit 0 }
& adb shell dpm set-device-owner $Admin
if ($LASTEXITCODE -ne 0) { Die "Device Owner konnte nicht gesetzt werden (meist: noch ein Konto auf dem Gerät → entfernen oder Factory Reset)." }
Invoke-AdbChecked shell am start -n "$Pkg/.MainActivity" | Out-Null
Write-Host "Fertig – der Kiosk ist aktiv. Elternbereich: oben links 3 s gedrückt halten."
