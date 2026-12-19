param(
    [ValidateSet("record", "verify", "compare")]
    [string]$Mode = "verify"
)

$ErrorActionPreference = "Stop"
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

$env:JAVA_HOME = "C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:ANDROID_HOME = "C:\Users\EbiThr\tools\android-sdk"

switch ($Mode) {
    "record" { & .\gradlew.bat recordRoborazziDebug --no-daemon --offline }
    "verify" { & .\gradlew.bat verifyRoborazziDebug --no-daemon --offline }
    "compare" { & .\gradlew.bat compareRoborazziDebug --no-daemon --offline }
}
if ($LASTEXITCODE -ne 0) { throw "Roborazzi $Mode failed with exit code $LASTEXITCODE" }

$current = Join-Path $repo "screenshots\current"
$baselines = Join-Path $repo "screenshots\baselines"
$diff = Join-Path $repo "screenshots\diff"
New-Item -ItemType Directory -Force -Path $current,$baselines,$diff | Out-Null

$reportSource = Join-Path $repo "app\build\reports\roborazzi\debug\index.html"
$reportTarget = Join-Path $repo "screenshots\report.html"
if (Test-Path $reportSource) {
    Copy-Item $reportSource $reportTarget -Force
}

$adb = "C:\Users\EbiThr\tools\android-sdk\platform-tools\adb.exe"
if (Test-Path $adb) {
    $devices = & $adb devices 2>$null
    $emulatorReady = $devices | Select-String "emulator-\d+\s+device"
    if ($emulatorReady) {
        & $adb shell screencap -p /sdcard/pelak_screenshot.png
        & $adb pull /sdcard/pelak_screenshot.png (Join-Path $current "emulator_latest.png")
    }
}

Write-Output "Mode=$Mode"
Write-Output "Report=$reportTarget"
