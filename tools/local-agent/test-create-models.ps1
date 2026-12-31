$ErrorActionPreference = "Stop"
$capture = @{ Contents = @(); Paths = @(); Fail = $false }

function ollama {
    param([string]$Command, [string]$Name, [Alias("f")][string]$File)
    if ($Command -ne "create" -or -not $File) { throw "Unexpected Ollama command" }
    $capture.Contents += [System.IO.File]::ReadAllText($File, [System.Text.Encoding]::UTF8)
    $capture.Paths += $File
    $global:LASTEXITCODE = if ($capture.Fail) { 1 } else { 0 }
}

& (Join-Path $PSScriptRoot "create-models.ps1")
if ($capture.Contents.Count -ne 4) { throw "Expected four model definitions" }
foreach ($content in $capture.Contents) {
    if (-not $content.Contains('SYSTEM """') -or -not $content.Contains("`n`"`"`"")) {
        throw "System prompt must use a multiline Modelfile string"
    }
}
$capture.Contents = @()
& (Join-Path $PSScriptRoot "create-models.ps1") -CreateEmbeddingModels
if ($capture.Contents.Count -ne 6) { throw "Expected six model definitions with embeddings" }
foreach ($content in $capture.Contents[4..5]) {
    if ($content.Contains('SYSTEM """')) { throw "Embedding definitions must not contain a system prompt" }
}
$capture.Fail = $true
try {
    & (Join-Path $PSScriptRoot "create-models.ps1")
    throw "Model-creation failure was not reported"
} catch {
    if ($_.Exception.Message -notlike "Failed to create *") { throw }
}
$global:LASTEXITCODE = 0
foreach ($path in $capture.Paths) {
    if (Test-Path -LiteralPath $path) { throw "Temporary model definition was not removed" }
}
Write-Host "Local-agent model-definition test passed."
