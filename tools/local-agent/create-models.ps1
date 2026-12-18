param(
    [switch]$CreateEmbeddingModels
)

$ErrorActionPreference = "Stop"
$promptDir = $PSScriptRoot
$systemPrompt = (Get-Content (Join-Path $promptDir "SYSTEM.md") -Raw -Encoding UTF8).Trim()

$profiles = @(
    @{ Name = "pelak-primary"; From = "qwen3-coder-instruct:30b"; Temperature = "0.15" },
    @{ Name = "pelak-review"; From = "deepseek-coder-v2-lite:16b"; Temperature = "0.10" },
    @{ Name = "pelak-fast"; From = "llama3.2:3b"; Temperature = "0.20" },
    @{ Name = "pelak-mechanical"; From = "qwen2.5-coder:1.5b"; Temperature = "0.10" }
)

if ($CreateEmbeddingModels) {
    $profiles += @(
        @{ Name = "pelak-nomic-embed"; From = "nomic-embed-text"; Temperature = "0" },
        @{ Name = "pelak-qwen-embed"; From = "qwen3-embedding"; Temperature = "0" }
    )
}

foreach ($profile in $profiles) {
    $modelFile = (New-TemporaryFile).FullName
    try {
        $lines = [System.Collections.Generic.List[string]]::new()
        $lines.Add("FROM $($profile.From)")

        if ($profile.Name -notlike "*embed*") {
            $lines.Add("")
            $lines.Add('SYSTEM """' + "`n" + $systemPrompt + "`n" + '"""')
        }

        $lines.Add("")
        $lines.Add("PARAMETER temperature $($profile.Temperature)")
        $lines.Add("PARAMETER num_ctx 32768")
        [System.IO.File]::WriteAllText(
            $modelFile,
            [string]::Join([Environment]::NewLine, $lines),
            [System.Text.UTF8Encoding]::new($false)
        )

        Write-Host "Creating $($profile.Name) from $($profile.From)"
        & ollama create $profile.Name -f $modelFile
        if ($LASTEXITCODE -ne 0) {
            throw "Failed to create $($profile.Name)"
        }
    } finally {
        Remove-Item -LiteralPath $modelFile -Force
    }
}
