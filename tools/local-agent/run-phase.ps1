param(
    [Parameter(Mandatory = $true)]
    [ValidateSet(
        "P1","P2","P3","P4","P5","P6","P7",
        "P8","P9","P10","P11","P12"
    )]
    [string]$Phase,

    [string]$Model = "qwen3-coder-instruct:30b"
)

$ErrorActionPreference = "Stop"
$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$promptDir = $PSScriptRoot

$phasePrompt = Join-Path $promptDir "phases\$Phase.md"
$requiredFiles = @(
    "docs\SPEC_v1.1.md",
    "PROJECT_STATUS.md",
    "TASKS.md",
    "ROADMAP.md",
    "docs\DEVELOPMENT_GUIDE.md",
    "docs\ARCHITECTURE.md",
    "TEST_REPORT.md",
    "phasePrompt"
)

foreach ($relativePath in $requiredFiles) {
    if ($relativePath -eq "phasePrompt") {
        if (-not (Test-Path $phasePrompt)) {
            throw "Missing prompt: $phasePrompt"
        }
        continue
    }
    $path = Join-Path $repoRoot $relativePath
    if (-not (Test-Path $path)) {
        throw "Missing required file: $path"
    }
}

$systemPrompt = Get-Content (Join-Path $promptDir "SYSTEM.md") -Raw
$phaseText = Get-Content $phasePrompt -Raw
$parts = [System.Collections.Generic.List[string]]::new()
$parts.Add($systemPrompt)

foreach ($relativePath in ($requiredFiles | Where-Object { $_ -ne "phasePrompt" })) {
    $path = Join-Path $repoRoot $relativePath
    $parts.Add("`n===== $relativePath =====`n")
    $parts.Add((Get-Content $path -Raw))
}

$parts.Add("`n===== PHASE TASK: $Phase =====`n")
$parts.Add($phaseText)
$parts.Add("`nExecute only $Phase. Inspect the actual git status and relevant files before editing.")

$prompt = [string]::Join("", $parts)
Write-Host "Running $Phase with $Model"
Write-Host "Prompt length: $($prompt.Length) characters"

& ollama run $Model $prompt
if ($LASTEXITCODE -ne 0) {
    throw "Ollama returned exit code $LASTEXITCODE"
}
