$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
. (Join-Path $root 'lock.ps1')
. (Join-Path $root 'health-check.ps1')

$sandbox = Join-Path $PSScriptRoot ('.test-' + [guid]::NewGuid().ToString('N'))
[void](New-Item -ItemType Directory -Path $sandbox)
$script:passed = 0

function Assert($condition, [string]$message) {
    if (-not $condition) { throw $message }
}
function Test-Case([string]$name, [scriptblock]$body) {
    & $body
    $script:passed++
    Write-Output "PASS $name"
}
function Response([int]$exitCode, [string[]]$lines) {
    return @{ ExitCode = $exitCode; Lines = $lines }
}

try {
    $lock = Join-Path $sandbox 'lock'
    Test-Case 'lock is exclusive and released' {
        Invoke-WithEmulatorLock -LockPath $lock -Body {
            Assert (Test-Path -LiteralPath $lock) 'Lock missing while held'
            try {
                Invoke-WithEmulatorLock -LockPath $lock -Body { throw 'must not run' }
                throw 'Expected contention'
            } catch {
                Assert ($_.Exception.Message -match 'already exists') "Unexpected contention error: $_"
            }
        }
        Assert (-not (Test-Path -LiteralPath $lock)) 'Lock not removed'
    }
    Test-Case 'lock excludes another PowerShell process' {
        $library = (Join-Path $root 'lock.ps1').Replace("'", "''")
        $childLock = $lock.Replace("'", "''")
        $command = "`$ProgressPreference = 'SilentlyContinue'; . '$library'; try { Invoke-WithEmulatorLock -LockPath '$childLock' -Body { exit 90 }; exit 91 } catch { if (`$_.Exception.Message -match 'already exists') { exit 23 }; exit 92 }"
        $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($command))
        Invoke-WithEmulatorLock -LockPath $lock -Body {
            & powershell.exe -NoProfile -EncodedCommand $encoded
            Assert ($LASTEXITCODE -eq 23) "Child contention returned $LASTEXITCODE"
        }
        Assert (-not (Test-Path -LiteralPath $lock)) 'Lock not removed'
    }
    Test-Case 'existing stale lock is untouched' {
        [IO.File]::WriteAllText($lock, 'foreign')
        try {
            Invoke-WithEmulatorLock -LockPath $lock -Body { throw 'must not run' }
            throw 'Expected contention'
        } catch {
            Assert ($_.Exception.Message -match 'already exists') "Unexpected error: $_"
        }
        Assert ([IO.File]::ReadAllText($lock) -eq 'foreign') 'Foreign lock changed'
        Remove-Item -LiteralPath $lock
    }
    Test-Case 'callback failure releases lock' {
        try {
            Invoke-WithEmulatorLock -LockPath $lock -Body { throw 'callback failed' }
            throw 'Expected failure'
        } catch {
            Assert ($_.Exception.Message -match 'callback failed') "Unexpected error: $_"
        }
        Assert (-not (Test-Path -LiteralPath $lock)) 'Failed callback left lock'
    }
    Test-Case 'lock creation error is explicit' {
        $missing = Join-Path (Join-Path $sandbox 'missing') 'lock'
        try {
            Invoke-WithEmulatorLock -LockPath $missing -Body { throw 'must not run' }
            throw 'Expected failure'
        } catch {
            Assert ($_.Exception.Message -match 'Cannot acquire emulator lock') "Unexpected error: $_"
        }
    }
    Test-Case 'health requires lock' {
        [IO.File]::WriteAllText($lock, 'foreign')
        try {
            Invoke-EmulatorHealthCheck -LockPath $lock -Adb { throw 'adb must not run' }
            throw 'Expected contention'
        } catch {
            Assert ($_.Exception.Message -match 'already exists') "Unexpected error: $_"
        }
        Assert ([IO.File]::ReadAllText($lock) -eq 'foreign') 'Foreign lock changed'
        Remove-Item -LiteralPath $lock
    }
    Test-Case 'no device is reported' {
        $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
            param($arguments)
            Assert (Test-Path -LiteralPath $lock) 'ADB called without lock'
            Response 0 @('List of devices attached', '')
        }
        Assert ($result.Status -eq 'no-device') "Unexpected status: $($result.Status)"
        Assert (-not (Test-Path -LiteralPath $lock)) 'Health left lock'
    }
    Test-Case 'non-emulator serials are rejected without boot query' {
        foreach ($serial in @('physical-phone', '192.168.1.2:5555', 'emulator-', 'emulator-5554extra', 'EMULATOR-5554')) {
            foreach ($state in @('device', 'offline')) {
                $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
                    param($arguments)
                    Assert ($arguments[0] -eq 'devices') "Boot query attempted for $serial"
                    Response 0 @('List of devices attached', "$serial`t$state")
                }
                Assert ($result.Status -eq 'non-emulator') "Unexpected status for ${serial}: $($result.Status)"
                Assert ($result.Serial -eq $serial -and $result.AdbState -eq $state -and $null -eq $result.BootCompleted) 'Wrong non-emulator details'
                Assert (-not (Test-Path -LiteralPath $lock)) 'Health left lock'
            }
        }
    }
    Test-Case 'ready requires successful boot property' {
        $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
            param($arguments)
            if ($arguments[0] -eq 'devices') {
                Response 0 @('List of devices attached', "emulator-5554`tdevice")
            } else {
                Assert (($arguments -join ' ') -eq '-s emulator-5554 shell getprop sys.boot_completed') 'Wrong property query'
                Response 0 @('1')
            }
        }
        Assert ($result.Status -eq 'ready' -and $result.Serial -eq 'emulator-5554') 'Expected ready'
    }
    Test-Case 'not booted and offline are not ready' {
        $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
            param($arguments)
            if ($arguments[0] -eq 'devices') { Response 0 @('List of devices attached', "emulator-5554`tdevice") }
            else { Response 0 @('0') }
        }
        Assert ($result.Status -eq 'not-ready') 'Expected not-ready'
        $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
            param($arguments)
            Assert ($arguments[0] -eq 'devices') 'Must not query offline device'
            Response 0 @('List of devices attached', "emulator-5554`toffline")
        }
        Assert ($result.Status -eq 'device-unavailable' -and $result.AdbState -eq 'offline') 'Expected offline'
    }
    Test-Case 'multiple devices are never selected' {
        $result = Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
            param($arguments)
            Assert ($arguments[0] -eq 'devices') 'Must not query ambiguous device'
            Response 0 @('List of devices attached', "x`tdevice", "y`tdevice")
        }
        Assert ($result.Status -eq 'multiple-devices') 'Expected ambiguity'
    }
    Test-Case 'adb errors and malformed output are explicit and release lock' {
        foreach ($adb in @(
            { param($arguments) Response 1 @('failed') },
            { param($arguments) Response 0 @('unexpected output') },
            { param($arguments) throw 'missing adb' }
        )) {
            try {
                Invoke-EmulatorHealthCheck -LockPath $lock -Adb $adb
                throw 'Expected adb failure'
            } catch {
                Assert ($_.Exception.Message -match 'ADB') "Unexpected error: $_"
            }
            Assert (-not (Test-Path -LiteralPath $lock)) 'ADB failure left lock'
        }
    }
    Test-Case 'boot query failure is explicit' {
        try {
            Invoke-EmulatorHealthCheck -LockPath $lock -Adb {
                param($arguments)
                if ($arguments[0] -eq 'devices') { Response 0 @('List of devices attached', "emulator-5554`tdevice") }
                else { Response 1 @('failed') }
            }
            throw 'Expected boot failure'
        } catch {
            Assert ($_.Exception.Message -match 'ADB') "Unexpected error: $_"
        }
        Assert (-not (Test-Path -LiteralPath $lock)) 'Boot failure left lock'
    }
    Test-Case 'native adb invocation uses local server and queries boot' {
        $fake = Join-Path $sandbox 'fake-adb.cmd'
        [IO.File]::WriteAllLines($fake, @(
            '@echo off',
            'if not "%1 %2 %3 %4"=="-H 127.0.0.1 -P 5037" exit /b 9',
            'if "%5"=="devices" (',
            '  echo List of devices attached',
            '  echo emulator-5554	device',
            '  exit /b 0',
            ')',
            'if not "%5 %6 %7 %8 %9"=="-s emulator-5554 shell getprop sys.boot_completed" exit /b 10',
            'echo 1'
        ), [Text.Encoding]::ASCII)
        . (Join-Path $root 'health-check.ps1') -AdbPath $fake
        $result = Invoke-EmulatorHealthCheck -LockPath $lock
        Assert ($result.Status -eq 'ready') 'Native adb wrapper failed'
        Assert (-not (Test-Path -LiteralPath $lock)) 'Native adb invocation left lock'
    }
    Test-Case 'entry point returns ready, non-ready and error exit codes' {
        $ErrorActionPreference = 'Continue'
        $entryDir = Join-Path $sandbox 'entry'
        [void](New-Item -ItemType Directory -Path $entryDir)
        $entry = Join-Path $entryDir 'health-check.ps1'
        Copy-Item -LiteralPath (Join-Path $root 'health-check.ps1') -Destination $entry
        $lockSource = [IO.File]::ReadAllText((Join-Path $root 'lock.ps1'))
        Assert ($lockSource.Contains($script:EmulatorSharedLockPath)) 'Cannot isolate entry-point lock'
        $lockSource = $lockSource.Replace($script:EmulatorSharedLockPath, $lock)
        [IO.File]::WriteAllText((Join-Path $entryDir 'lock.ps1'), $lockSource)

        $cases = @(
            @{ Name = 'ready'; Device = "emulator-5554`tdevice"; Code = 0; Status = 'ready' },
            @{ Name = 'phone'; Device = "physical-phone`tdevice"; Code = 1; Status = 'non-emulator' },
            @{ Name = 'none'; Device = ''; Code = 1; Status = 'no-device' },
            @{ Name = 'offline'; Device = "emulator-5554`toffline"; Code = 1; Status = 'device-unavailable' },
            @{ Name = 'error'; Device = ''; Code = 2; Status = 'ADB health check failed' }
        )
        foreach ($case in $cases) {
            $fake = Join-Path $entryDir ($case.Name + '.cmd')
            $lines = @('@echo off')
            if ($case.Name -eq 'error') {
                $lines += 'exit /b 9'
            } else {
                $lines += @(
                    'if not "%5"=="devices" goto boot',
                    'echo List of devices attached'
                )
                if ($case.Device) { $lines += ('echo ' + $case.Device) }
                $lines += @('exit /b 0', ':boot', 'echo 1', 'exit /b 0')
            }
            [IO.File]::WriteAllLines($fake, $lines, [Text.Encoding]::ASCII)
            $output = @(& powershell.exe -NoProfile -File $entry -AdbPath $fake 2>&1)
            $code = $LASTEXITCODE
            Assert ($code -eq $case.Code) "Unexpected $($case.Name) exit code: $code"
            Assert (($output | Out-String) -match [regex]::Escape($case.Status)) "Unexpected $($case.Name) output: $output"
            Assert (-not (Test-Path -LiteralPath $lock)) "Entry point left lock for $($case.Name)"
        }

        [IO.File]::WriteAllText($lock, 'foreign')
        $output = @(& powershell.exe -NoProfile -File $entry -AdbPath (Join-Path $entryDir 'ready.cmd') 2>&1)
        $code = $LASTEXITCODE
        Assert ($code -eq 2 -and ($output | Out-String) -match 'emulator lock') "Expected lock error exit; code=$code output=$($output | Out-String)"
        Assert ([IO.File]::ReadAllText($lock) -eq 'foreign') 'Entry point changed foreign lock'
        Remove-Item -LiteralPath $lock
    }
    Write-Output "PASS $script:passed tests"
} finally {
    Remove-Item -LiteralPath $sandbox -Recurse -Force
}
