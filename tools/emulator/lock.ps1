$script:EmulatorSharedLockPath = 'C:\Users\EbiThr\Desktop\pelak\iran-plate-reader\tools\emulator\.emu-lock'

function Invoke-WithEmulatorLock {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)][scriptblock]$Body,
        [string]$LockPath = $script:EmulatorSharedLockPath
    )

    $stream = $null
    try {
        try {
            $stream = New-Object System.IO.FileStream(
                $LockPath,
                [System.IO.FileMode]::CreateNew,
                [System.IO.FileAccess]::Write,
                [System.IO.FileShare]::None,
                4096,
                [System.IO.FileOptions]::DeleteOnClose
            )
        } catch {
            $code = $_.Exception.HResult -band 0xffff
            if ($code -eq 80 -or $code -eq 183) {
                throw "Emulator lock already exists at '$LockPath'; it was not changed."
            }
            throw "Cannot acquire emulator lock at '$LockPath': $($_.Exception.Message)"
        }

        $metadata = [System.Text.Encoding]::UTF8.GetBytes("PID=$PID`r`nAcquiredUtc=$([DateTime]::UtcNow.ToString('o'))`r`n")
        $stream.Write($metadata, 0, $metadata.Length)
        $stream.Flush()
        & $Body
    } finally {
        if ($null -ne $stream) { $stream.Dispose() }
    }
}
