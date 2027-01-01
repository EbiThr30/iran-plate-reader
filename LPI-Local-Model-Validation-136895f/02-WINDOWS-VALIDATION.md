# Windows validation — run in a separate clone

## 0. Recovery (no edits to source repo)
In PowerShell, from the extracted package root:
```powershell
# Set the actual path of an existing local repository that contains 949f538.
.\Prepare-LPI-Validation.ps1 -Repository "C:\path\to\iran-plate-reader"
```
Script creates an independent clone under TEMP and prints its path. It verifies the bundle digest, prerequisite, exact tip and clean branch; it does not fetch from the internet, run Gradle or touch the source checkout. If script execution policy blocks it, use the commands below manually; do not change global execution policy.
```powershell
$src = (Resolve-Path "C:\path\to\iran-plate-reader").Path
$pkg = (Get-Location).Path
$dst = Join-Path ([IO.Path]::GetTempPath()) ("lpi-qa-" + [guid]::NewGuid().ToString("N"))
$bundle = Join-Path $pkg "codex-candidate\lpi.bundle"
git -C $src cat-file -e "949f538300708e4b47dc39a8001e38a57db39b78^{commit}"
git clone --no-checkout --no-local -- $src $dst
git -C $dst bundle verify $bundle
git -C $dst fetch --no-tags $bundle refs/heads/codex/lpi-critical-fixes
git -C $dst rev-parse FETCH_HEAD
# Only proceed if output EXACTLY 136895fe5f13e5de69fa54353a77043d0c7b8185.
git -C $dst switch -c ("validation/lpi-critical-fixes-" + [guid]::NewGuid().ToString("N").Substring(0,8)) FETCH_HEAD
git -C $dst status --short --branch
Set-Location $dst
```
Check $LASTEXITCODE after EACH command and stop on nonzero. No push or merge. This is a prerequisite bundle; it is not a full pre-base repository. The uncommitted source tree is not cloned.

## 1. Toolchain
Read scripts/env.ps1 first, then use it process-scoped if appropriate. Verify JDK 17, path of installed SDK, Gradle wrapper and required AGP 9.3.1, Android SDK 37.1 and build tools 36.0.0 against actual build files. Don't install packages or modify version catalogs as workaround. The child-provided codex-candidate/Validate-LPI.ps1 is reference only and not executed locally by Dot; it does not force offline mode, so prefer the explicit commands below.
```powershell
. .\scripts\env.ps1
java -version
javac -version
.\gradlew.bat --offline --version
.\gradlew.bat --offline :app:tasks --all
```
Use actual task names; log exact return codes. Run one task at a time. If name differs inspect tasks. Avoid all-device connected tasks when other agents use emulator/device.

## 2. Fast focused checkpoints
```powershell
.\gradlew.bat --offline :app:assembleDebug
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*PersistentEvidenceRetryTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*EvidenceStoreTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*PlateSessionTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*ReviewScopeTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*VideoPositionTest"
.\gradlew.bat --offline :core:database:tasks --all
.\gradlew.bat --offline :core:export:tasks --all
.\gradlew.bat --offline :app:lintDebug
.\gradlew.bat --offline :app:assembleDebugAndroidTest
.\gradlew.bat --offline :core:database:assembleDebugAndroidTest
```
For mapper/export tests, find suite/module in current tree then use its exact test task and --tests filters for DomainMappersTest, ExportSchemaTest, TabularExporterTest and ZipExporterTest. Run full unit test suite after focused checks. Inspect real Gradle XML per module (tests/failures/errors/skipped) and report filtered task outcomes; an XML from a different SHA is not fresh evidence. Record APK path/SHA256 if assembly succeeds, but do not package APK unless owner explicitly wants it.

## 3. Authorized emulator/device only
Use adb devices -l locally; avoid exposing serials in reports. Coordinate exclusive device lock with other agents. Use only disposable test state (never uninstall or clear personal data).
```powershell
.\gradlew.bat --offline :core:database:connectedDebugAndroidTest
.\gradlew.bat --offline :app:connectedDebugAndroidTest
```
Proposal-only v7 coverage is not production v6 acceptance. If full suite fails, record exact failure and run focused suite using supported instrumentation filter in a new run; never change test expectations to force green. Verify actual v6 upgrades/DAO tests; old proposal requires its own separate approval/generation. Repeat relevant failed tests once with controlled fixture; do not overfit environment. See prompt D04-D07 checklist.

## 4. Data protection
Use synthetic fixture IDs and images. No authorized real footage/model? record BLOCKED. No project data in LLM prompt or shared logs. Raw terminal logs can expose local usernames/URIs; sanitize before packaging, preserve command/result facts. Avoid external network, release signing and destructive operations.
