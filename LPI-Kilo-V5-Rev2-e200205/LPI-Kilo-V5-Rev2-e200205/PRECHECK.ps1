param([string]$Repo = (Get-Location).Path)
$ErrorActionPreference = 'Stop'
function Read-LpiGit {
  $out = & git --no-optional-locks -C $Repo @args 2>$null
  if ($LASTEXITCODE -ne 0) { throw 'WAIT: verify Git checkout' }
  $out
}
$urls = @(Read-LpiGit remote -v | Where-Object { $_ -match '^origin\s+' })
$allowed = @($urls | Where-Object { $_ -match '^origin\s+(https://github\.com/|git@github\.com:)EbiThr30/iran-plate-reader(\.git)?\s+\((fetch|push)\)$' })
if ($urls.Count -ne 2 -or $allowed.Count -ne 2) { throw 'WAIT: verify origin privately' }
Read-LpiGit rev-parse --show-toplevel
Read-LpiGit branch --show-current
Read-LpiGit worktree list --porcelain
$target = 'kilo/continuous-dev'
$paths = @(Read-LpiGit for-each-ref '--format=%(worktreepath)' "refs/heads/$target" | Where-Object { $_ })
if ($paths.Count -ne 1) { throw 'WAIT: no unique Kilo path. Check independent clones.' }
$Repo = $paths[0]
if ((Read-LpiGit branch --show-current) -ne $target) { throw 'WAIT: branch mismatch' }
$head = Read-LpiGit rev-parse HEAD
"Kilo path=$Repo HEAD=$head"
$dirty = @(Read-LpiGit status --porcelain=v1 --untracked-files=all)
"Pending paths=$($dirty.Count)"
Read-LpiGit log -5 '--format=%h %cI'
foreach ($ref in @('9213829','e200205','136895fe5f13e5de69fa54353a77043d0c7b8185','949f538300708e4b47dc39a8001e38a57db39b78','refs/remotes/origin/kilo/continuous-dev','refs/heads/main')) {
  $id = & git --no-optional-locks -C $Repo rev-parse --verify --quiet "${ref}^{commit}"
  if ($LASTEXITCODE -ne 0) { "$ref UNKNOWN locally"; continue }
  $base = & git --no-optional-locks -C $Repo merge-base $id $head
  if ($LASTEXITCODE -ne 0) { "$ref no confirmed base"; continue }
  $counts = Read-LpiGit rev-list --left-right --count "$id...$head"
  "$ref base=$base refOnly/headOnly=$counts"
}
if ($dirty.Count -or (Read-LpiGit rev-parse HEAD) -ne $head) { throw 'WAIT: verify pending work and HEAD' }
'Read only. Verify identity and ownership separately.'
