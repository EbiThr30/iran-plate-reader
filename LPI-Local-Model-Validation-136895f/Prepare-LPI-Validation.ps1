# Read before running. Preparation only: no internet, no build, no changes to source.
param([Parameter(Mandatory=$true)][string]$Repository)
$ErrorActionPreference = 'Stop'
$base = '949f538300708e4b47dc39a8001e38a57db39b78'
$tip = '136895fe5f13e5de69fa54353a77043d0c7b8185'
$sha256 = '4a710084e20b77dc6d0be5bdf5c314812e772e00e6c62107f0425368d1e73bc8'
function G {
    & git @args
    if ($LASTEXITCODE -ne 0) { throw "Git command failed, exit $LASTEXITCODE" }
}
if ($env:GIT_DIR -or $env:GIT_WORK_TREE -or $env:GIT_INDEX_FILE -or $env:GIT_COMMON_DIR -or $env:GIT_OBJECT_DIRECTORY) { throw 'Use a clean shell without Git overrides' }
$src = (Resolve-Path -LiteralPath $Repository).Path
$bundle = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'codex-candidate\lpi.bundle')).Path
if ((Get-FileHash -LiteralPath $bundle -Algorithm SHA256).Hash -ne $sha256) { throw 'Wrong bundle hash' }
if (Test-Path -LiteralPath (Join-Path $src 'STOP')) { throw 'STOP exists in source' }
G -C $src rev-parse --show-toplevel
G -C $src cat-file -e "$base^{commit}"
$dst = Join-Path ([IO.Path]::GetTempPath()) ('lpi-qa-' + [guid]::NewGuid().ToString('N'))
if (Test-Path -LiteralPath $dst) { throw 'Destination unexpectedly exists' }
G clone --no-checkout --no-local -- $src $dst
G -C $dst bundle verify $bundle
G -C $dst fetch --no-tags $bundle refs/heads/codex/lpi-critical-fixes
$actual = (G -C $dst rev-parse FETCH_HEAD).Trim()
if ($actual -ne $tip) { throw "Unexpected candidate HEAD: $actual" }
G -C $dst merge-base --is-ancestor $base $tip
$branch = 'validation/lpi-critical-fixes-' + [guid]::NewGuid().ToString('N').Substring(0,8)
G -C $dst switch -c $branch $tip
if ((G -C $dst rev-parse HEAD).Trim() -ne $tip) { throw 'HEAD mismatch' }
if (G -C $dst status --porcelain) { throw 'Unexpected changes in validation clone' }
Write-Host "Candidate HEAD: $tip"
Write-Host "Branch: $branch"
Write-Host "Independent validation clone: $dst"
Write-Host 'No Gradle tasks have been run. Read 02-WINDOWS-VALIDATION.md.'
