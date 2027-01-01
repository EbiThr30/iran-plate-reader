param([Parameter(Mandatory)][string]$Repository, [string]$Jdk, [string]$Sdk)
$ErrorActionPreference = 'Stop'
function Invoke-CheckedGit {
    & git @args
    if ($LASTEXITCODE -ne 0) { throw "STOP git $args" }
}
$base = '949f538300708e4b47dc39a8001e38a57db39b78'
$tip = '136895fe5f13e5de69fa54353a77043d0c7b8185'
$bundle = Join-Path $PSScriptRoot 'lpi.bundle'
if ((Get-FileHash -LiteralPath $bundle -Algorithm SHA256).Hash -ne '4a710084e20b77dc6d0be5bdf5c314812e772e00e6c62107f0425368d1e73bc8') { throw 'STOP bundle hash' }
if ($env:GIT_DIR -or $env:GIT_WORK_TREE -or $env:GIT_INDEX_FILE -or $env:GIT_COMMON_DIR -or $env:GIT_OBJECT_DIRECTORY) { throw 'STOP use a clean shell' }
$src = (Resolve-Path -LiteralPath $Repository).ProviderPath
if (Test-Path -LiteralPath (Join-Path $src STOP)) { throw 'STOP source paused' }
$dst = Join-Path ([IO.Path]::GetTempPath()) ("plate-ui-" + [guid]::NewGuid().ToString('N'))
if (Test-Path -LiteralPath $dst) { throw 'STOP destination exists' }
Invoke-CheckedGit clone --no-checkout --no-local -- $src $dst
Write-Host "Validation clone $dst"
Push-Location -LiteralPath $dst
try {
    Invoke-CheckedGit bundle verify $bundle
    Invoke-CheckedGit fetch --no-tags $bundle refs/heads/codex/lpi-critical-fixes
    if ((Invoke-CheckedGit rev-parse FETCH_HEAD) -ne $tip) { throw 'STOP unexpected tip' }
    Invoke-CheckedGit merge-base --is-ancestor $base $tip
    Invoke-CheckedGit switch -c validation/lpi-critical-fixes $tip
    if ((Invoke-CheckedGit branch --show-current) -ne 'validation/lpi-critical-fixes' -or
        (Invoke-CheckedGit rev-parse HEAD) -ne $tip -or (Invoke-CheckedGit status --porcelain) -or
        (Test-Path STOP)) { throw 'STOP unsuitable checkout' }
    $paths = @{}
    if ($Jdk) { $paths.JavaHome = $Jdk }
    if ($Sdk) { $paths.AndroidHome = $Sdk }
    . .\scripts\env.ps1 @paths
    if (!(Test-Path "$env:JAVA_HOME\bin\javac.exe")) { throw 'STOP missing JDK' }
    foreach ($part in 'platforms\android-37.1\android.jar','build-tools\36.0.0\aapt2.exe') {
        if (!(Test-Path (Join-Path $env:ANDROID_HOME $part))) { throw "STOP missing $part" }
    }
    & .\gradlew.bat :app:assembleDebug --stacktrace
    if ($LASTEXITCODE -ne 0 -or !(Test-Path app/build/outputs/apk/debug/app-debug.apk)) { throw 'STOP debug build' }
    Invoke-CheckedGit diff --exit-code -- core/database/schemas
    & .\gradlew.bat test :app:assembleDebugAndroidTest :core:database:assembleDebugAndroidTest :app:lintDebug --continue
    if ($LASTEXITCODE -ne 0) { throw 'STOP tests or lint' }
    foreach ($suite in 'ReviewScopeTest','VideoPositionTest','EvidenceStoreTest','PersistentEvidenceRetryTest','PlateSessionTest') {
        $report = Get-ChildItem app/build/test-results/testDebugUnitTest -Filter "TEST-*.$suite.xml" | Select-Object -First 1
        if (!$report) { throw "STOP missing $suite" }
        $xml = [xml](Get-Content -Raw -LiteralPath $report.FullName)
        if ([int]$xml.testsuite.tests -lt 1 -or [int]$xml.testsuite.skipped -gt 0) { throw "STOP incomplete $suite" }
    }
    Write-Host "PASS build, unit tests and lint. Device tests compiled only. $dst"
} catch { throw "STOP $($_.Exception.Message)" } finally { Pop-Location }
