$ErrorActionPreference = "Stop"
$capture = @{ Prompt = $null }

function ollama {
    param(
        [Parameter(Position = 0)][string]$Command,
        [Parameter(Position = 1)][string]$Model,
        [Parameter(ValueFromPipeline = $true)][string]$Prompt
    )
    if ($Command -ne "run") { throw "Unexpected Ollama command" }
    $capture.Prompt = $Prompt
    $global:LASTEXITCODE = 0
}

& (Join-Path $PSScriptRoot "run-phase.ps1") -Phase P2 -Model "test-model"

foreach ($required in @(
    "===== docs\SPEC_v1.1.md =====",
    "===== docs\SPEC_v1.2.md =====",
    "===== docs\LEGACY_REFERENCE_REVIEW.md =====",
    "===== AGENT_HANDOFF.md =====",
    "===== PHASE TASK: P2 =====",
    "Deliver Android first, offline-first"
)) {
    if (-not $capture.Prompt.Contains($required)) {
        throw "Prompt missing required content: $required"
    }
}
Write-Host "Local-agent prompt test passed."
