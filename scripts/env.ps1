param(
    [string]$JavaHome = (Join-Path $env:USERPROFILE "tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"),
    [string]$AndroidHome = (Join-Path $env:USERPROFILE "tools\android-sdk")
)

$java = Join-Path $JavaHome "bin\java.exe"
$adb = Join-Path $AndroidHome "platform-tools\adb.exe"
if (-not (Test-Path -LiteralPath $java -PathType Leaf)) {
    throw "JDK executable not found: $java"
}
if (-not (Test-Path -LiteralPath $adb -PathType Leaf)) {
    throw "Android SDK adb executable not found: $adb"
}

$env:JAVA_HOME = $JavaHome
$env:ANDROID_HOME = $AndroidHome
