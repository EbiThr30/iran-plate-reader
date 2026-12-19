[CmdletBinding()]
param([string]$AdbPath = 'adb.exe')

. (Join-Path $PSScriptRoot 'lock.ps1')

function Invoke-AdbCommand {
    param([string[]]$Arguments)
    $ErrorActionPreference = 'Continue'
    $lines = @(& $AdbPath -H 127.0.0.1 -P 5037 @Arguments 2>&1 | ForEach-Object { "$_" })
    return @{ ExitCode = $LASTEXITCODE; Lines = $lines }
}

function Invoke-EmulatorHealthCheck {
    [CmdletBinding()]
    param(
        [string]$LockPath = $script:EmulatorSharedLockPath,
        [scriptblock]$Adb = ${function:Invoke-AdbCommand}
    )
    Invoke-WithEmulatorLock -LockPath $LockPath -Body {
        try {
            $devices = & $Adb @('devices')
            if ($devices.ExitCode -ne 0) {
                throw "devices failed ($($devices.ExitCode)): $($devices.Lines -join ' ')"
            }
            $lines = @($devices.Lines)
            $header = [Array]::IndexOf($lines, 'List of devices attached')
            if ($header -lt 0) { throw 'unrecognized devices output' }
            $entries = @()
            for ($i = $header + 1; $i -lt $lines.Count; $i++) {
                $line = [string]$lines[$i]
                if ([string]::IsNullOrWhiteSpace($line)) { continue }
                if ($line -notmatch '^(\S+)\s+(.+?)\s*$') { throw "unrecognized device line: $line" }
                $entries += [pscustomobject]@{ Serial = $Matches[1]; State = $Matches[2] }
            }
            if ($entries.Count -eq 0) {
                return [pscustomobject]@{ Status = 'no-device'; Serial = $null; AdbState = $null; BootCompleted = $null }
            }
            if ($entries.Count -gt 1) {
                return [pscustomobject]@{ Status = 'multiple-devices'; Serial = $null; AdbState = $null; BootCompleted = $null }
            }
            $device = $entries[0]
            if ($device.Serial -cnotmatch '^emulator-[0-9]+$') {
                return [pscustomobject]@{ Status = 'non-emulator'; Serial = $device.Serial; AdbState = $device.State; BootCompleted = $null }
            }
            if ($device.State -ne 'device') {
                return [pscustomobject]@{ Status = 'device-unavailable'; Serial = $device.Serial; AdbState = $device.State; BootCompleted = $null }
            }
            $boot = & $Adb @('-s', $device.Serial, 'shell', 'getprop', 'sys.boot_completed')
            if ($boot.ExitCode -ne 0) {
                throw "boot property query failed ($($boot.ExitCode)): $($boot.Lines -join ' ')"
            }
            $value = ($boot.Lines -join "`n").Trim()
            $status = if ($value -eq '1') { 'ready' } else { 'not-ready' }
            return [pscustomobject]@{ Status = $status; Serial = $device.Serial; AdbState = $device.State; BootCompleted = $value }
        } catch {
            throw "ADB health check failed: $($_.Exception.Message)"
        }
    }
}

if ($MyInvocation.InvocationName -ne '.') {
    try {
        $result = Invoke-EmulatorHealthCheck
        $result | Format-List | Out-String | Write-Output
        if ($result.Status -eq 'ready') { exit 0 }
        exit 1
    } catch {
        [Console]::Error.WriteLine($_.Exception.Message)
        exit 2
    }
}
