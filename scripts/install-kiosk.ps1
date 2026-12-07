# Install KidsPlayer via USB and (optionally) set it up as a kiosk - Windows version.
#
#   .\scripts\install-kiosk.ps1                      download and install the latest GitHub release
#   .\scripts\install-kiosk.ps1 -Apk path\to.apk     install a specific APK
#   .\scripts\install-kiosk.ps1 -DeviceOwner         additionally set the device owner (enable kiosk)
#
# Requirements: adb on the PATH, phone connected via USB, USB debugging allowed.
# Details: README.md, section "Setup step by step".
param([string]$Apk = "", [switch]$DeviceOwner)
$ErrorActionPreference = "Stop"

$Repo = "jhofer/kids-android-kiosk"
$Pkg = "ch.kidsplayer"
$Admin = "$Pkg/.kiosk.AdminReceiver"

function Say($t) { Write-Host "`n$t" -ForegroundColor Cyan }
function Warn($t) { Write-Host "WARNING: $t" -ForegroundColor Yellow }
function Die($t) { Write-Host "ERROR: $t" -ForegroundColor Red; exit 1 }
function Invoke-AdbChecked { & adb @args; if ($LASTEXITCODE -ne 0) { throw "adb $args failed" } }

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Die "adb not found. Install the Android platform tools: https://developer.android.com/tools/releases/platform-tools"
}

Say "1/5 Looking for the device"
$devices = @(adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" } | ForEach-Object { ($_ -split "\t")[0] })
if ($devices.Count -ne 1) { Die "Exactly one device must be connected (found: $($devices.Count)). USB debugging on? Tapped 'Allow' on the phone?" }
$env:ANDROID_SERIAL = $devices[0]
$sdk = [int]((adb shell getprop ro.build.version.sdk).Trim())
Write-Host "Device: $((adb shell getprop ro.product.model).Trim()) (API $sdk)"
if ($sdk -lt 26) { Die "Android 8.0 (API 26) or newer required." }

Say "2/5 Checking requirements"
if (adb shell pm list packages com.spotify.music | Select-String spotify) { Write-Host "Spotify is installed." }
else { Warn "Spotify is not installed. KidsPlayer needs the Spotify app (Premium account)." }
$acc = adb shell dumpsys account | Select-String "^\s*Accounts:\s*(\d+)" | Select-Object -First 1
if ($acc -and [int]$acc.Matches[0].Groups[1].Value -gt 0) {
    Warn "The device has accounts set up (Google or similar). The device owner can only be set once all of them are removed."
}

if (-not $Apk) {
    Say "3/5 Downloading the latest release"
    $Apk = Join-Path ([IO.Path]::GetTempPath()) "KidsPlayer.apk"
    Invoke-WebRequest "https://github.com/$Repo/releases/latest/download/KidsPlayer.apk" -OutFile $Apk
} else {
    Say "3/5 APK: $Apk"
    if (-not (Test-Path $Apk)) { Die "File not found: $Apk" }
}

Say "4/5 Installing"
& adb install -r $Apk
if ($LASTEXITCODE -ne 0) { Die "Installation failed. INSTALL_FAILED_UPDATE_INCOMPATIBLE means a version signed with a different key is installed (see README, 'Updates via USB')." }
Invoke-AdbChecked shell am start -n "$Pkg/.MainActivity" | Out-Null

$policy = (adb shell dumpsys device_policy) -join "`n"
if ($policy -match "Device Owner[\s\S]{0,300}$([regex]::Escape($Pkg))") {
    Say "5/5 KidsPlayer is already device owner - update done."
    exit 0
}

Say "5/5 Kiosk (device owner)"
if (-not $DeviceOwner) {
    Write-Host @"
KidsPlayer is installed and running. Now on the phone:
  1. Set the parent PIN.
  2. Parent area -> Spotify: enter the client ID, tap "Spotify neu autorisieren" (re-authorize).
  3. Enter the config URL, briefly test every tile.
Then enable the kiosk:
  .\scripts\install-kiosk.ps1 -DeviceOwner     (or: adb shell dpm set-device-owner $Admin)
"@
    exit 0
}

$ok = Read-Host "Set the device owner now? This can only be undone in the parent area or with a factory reset. [y/N]"
if ($ok -notmatch "^[jJyY]$") { Write-Host "Cancelled."; exit 0 }
& adb shell dpm set-device-owner $Admin
if ($LASTEXITCODE -ne 0) { Die "Could not set the device owner (usually: an account is still on the device -> remove it or factory reset)." }
Invoke-AdbChecked shell am start -n "$Pkg/.MainActivity" | Out-Null
Write-Host "Done - the kiosk is active. Parent area: press and hold the top-left corner for 3 s."
