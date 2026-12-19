# Emulator coordination

These utilities require Windows PowerShell 5.1 and coordinate only cooperating
processes on this machine. The shared lock is always
`C:\Users\EbiThr\Desktop\pelak\iran-plate-reader\tools\emulator\.emu-lock`
for the health-check command, including when run from a worktree. Its parent
directory must already exist and be writable; acquisition fails rather than
creating it. No utility here creates or removes a pre-existing lock, even a
stale one. Resolve stale locks manually only after independently establishing
that no owner is active.

`lock.ps1` provides `Invoke-WithEmulatorLock -Body { ... }`. It atomically
creates and holds the file exclusively with delete-on-close; the OS closes the
owned handle on termination. The body runs only after acquisition and the
handle is disposed in `finally`. Lock acquisition and cleanup failures are
errors. The optional `-LockPath` is intended for isolated tests; production
callers must use the shared default.

Run `powershell.exe -NoProfile -File tools\emulator\health-check.ps1` from the
repository root. The command acquires the shared lock, runs `adb devices`
against the local ADB server, and reads `sys.boot_completed` only when exactly
one device has a serial matching `emulator-` followed by ASCII digits and is
in the `device` state. A nonmatching single device is reported as
`non-emulator` and is never queried for boot readiness. It does not start an
emulator or change device settings. Exit codes: 0 = boot property is `1`;
1 = no device, multiple devices, a non-emulator, an unavailable emulator, or
a boot property other than `1`; 2 = lock or ADB error. The output includes
status, serial, ADB state, and boot property when available. The serial format
is a filter, not proof of device identity; boot completion alone does not prove
that an application or instrumentation test is ready.

ADB itself communicates with its local server over loopback and may start that
server if absent. This tool neither requires nor contacts an external network,
but does not disable ADB's own server behavior; do not run it if starting an
ADB server is unacceptable. Its read-only queries can still interact with an
already connected device. The caller must ensure that is appropriate.

Run the dependency-free isolated tests with
`powershell.exe -NoProfile -File tools\emulator\tests\run-tests.ps1`.
They use a separate test lock and a fake ADB command, not the shared lock or
an actual device.

An instrumented test runner, retries, failure classification, and emulator
lifecycle management are intentionally not implemented. No claim is made that
non-cooperating tools honor this lock.

There is no ADB timeout: a hung ADB command can hold the lock indefinitely
until its caller exits. Safe termination limited to the created child process
has not been validated, so no process-killing logic is provided.
