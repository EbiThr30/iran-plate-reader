# Test report

## Current work — 2026-12-20

- Python 3.13.3: `python -m unittest discover -s benchmark\tests -v`
  passed 9 tests, including external memory-report provenance and CLI output.
  The synthetic fixture remains invented data, not a model benchmark.
- `python -m unittest discover -s data-collection\tests -v` passed 19 tests;
  permission validation checks custodian assertions, not legal authorization.
- `:core:fusion:test :core:ocr:test --offline --no-daemon --console=plain`
  succeeded; the fresh fusion XML records 20 tests with no failures or skips.
  The OCR test task was up-to-date. The new vote scores are not calibrated.
- Frame-source and archive changes are under integration; their isolated
  tests alone do not prove camera-to-result or Android export behavior.
- Frame-source host tests: 5 passed; its Android video test passed on the
  isolated emulator. Export module tests: 25 passed. An independently opened
  synthetic ZIP passed CRC checks; its XLSX opened with openpyxl and contained
  four decodable JPEGs byte-matching the two records' evidence. This does not
  prove Android share/export or correctness of real image associations.
- The historical six failures and stack traces are documented below under
  “Track B0 diagnosis”: theme storage lookup, a SystemUI focus/selector
  issue, cancelled decoding cleanup, and a separate test-provider classpath
  issue. That report records fixes and a later historical 21/21 result, but
  current-revision hardware acceptance remains unproven. An earlier task-owned
  API 36.1 x86_64 emulator timed out during boot, and its clean-build attempt
  was stopped before completion. That emulator and worktree were removed.
- Current integrated verification passed with JDK 17 using
  `.\gradlew.bat --offline --max-workers=1 :core:database:testDebugUnitTest :core:database:compileDebugAndroidTestKotlin :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:assembleRelease --console=plain`.
  The final output was `BUILD SUCCESSFUL in 6m 55s` (140 tasks: 39 executed,
  101 up-to-date). App JVM: 39 passed; database JVM: 6 passed. The release
  BuildConfig has `DEMO=false`; its APK is unsigned. Earlier attempts failed on an incorrectly scoped zoom
  observer and Android-incompatible AWT imports in a test; both were fixed
  before the successful run. Full logs were retained with the session.
- A new isolated API 36.1 x86_64 emulator booted on a standard available port.
  With APKs built from the current revision, `adb -s emulator-5582 shell am
  instrument -w -r` completed the app runner with `OK (22 tests)` and the
  database runner with `OK (5 tests)`. These are emulator results, not physical
  camera or full real-recognition/export evidence.
- A separate clean worktree at commit `5287f31` ran
  `.\gradlew.bat --offline --max-workers=1 clean :app:testDebugUnitTest :core:database:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :core:database:assembleDebugAndroidTest --console=plain`:
  `BUILD SUCCESSFUL in 3m 3s`, 39 app and 6 database JVM tests passed.
  The emulator tests above were run from the main workspace build, not from
  these clean-built APKs. The task-owned emulator and worktree were removed.
- An initial combined app command failed before executing tests because
  `:app:testReleaseUnitTest` is not present; `:app:tasks --all` confirmed only
  the debug unit-test variant. A debug unit test was added to exercise the
  non-demo UI mode, with release assembly to be checked separately.
- A subsequent combined app command failed in `:app:compileDebugUnitTestKotlin`
  with unresolved `core.export` imports while concurrent Gradle builds were in
  progress. A later inspection found those classes in `core/export/build/libs/export.jar`;
  this does not establish the failure's cause. A quiescent rerun is required.
- Complete outputs are retained under the current session's `files` directory;
  no inference accuracy or current device-test success follows from these runs.

## Documentation audit — 2026-12-20

No build, tests or device commands were run for this audit. The saved local
`app/build/outputs/androidTest-results/connected/debug/TEST-Pixel_7_API_36(AVD) - 16-_app-.xml`
has a filesystem modification time of 2026-12-19 22:50:34 and reports 21 tests,
zero failures, zero errors and zero skipped. It includes navigation, decoder,
import ViewModel and metadata suites. This conflicts with the historical 15/21
result below; without reliable run/revision provenance, do not infer that either
result describes the current code or that one supersedes the other. Rerun the
current connected suite and record the revision, device, command and results.

Existing JVM XML files also report no failures, but they have different
timestamps and may represent different runs; they are not a fresh unified test
run. The saved debug APK predates the latest fusion change. Earlier documented
builds, test runs and their limitations remain below.

## Demo foundations and scope

The independently rerun domain test command, in `wt\wp-domain`, was:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :core:model:test --rerun-tasks --offline --no-daemon
```

Result: 22 tests, zero failures, errors or skips. The four UI-system component
tests also passed independently in `wt\wp-ui-system`.
After each of the domain and UI-system merges, the following command succeeded:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :app:testDebugUnitTest :core:database:testDebugUnitTest :core:model:test :core:common:test :core:media:test :core:ocr:test :core:fusion:test :core:export:test :feature:review:test lint assembleDebug --offline --no-daemon
```

The same command succeeded after the demo-scope merge (17 tasks executed,
104 up-to-date) and after the parser merge (6 executed, 118 up-to-date).
Both OCR and fusion reported `NO-SOURCE` before the parser merge; fusion still
reported `NO-SOURCE` afterward. The parser tests ran on main after the merge.
A separate independent parser run
in `wt\wp-parser` passed 15 tests, with zero failures, errors or skips:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :core:ocr:test --rerun-tasks --offline --no-daemon
```

The same full regression succeeded after the fusion merge (6 tasks executed,
121 up-to-date). An independent fusion run in `wt\wp-fusion` passed 13 tests
with zero failures, errors or skips:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :core:fusion:test --rerun-tasks --offline --no-daemon
```

In `wt\wp-demo-scope`, the following command
passed one new Robolectric test and built the instrumented test APK, without
executing instrumented tests:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :app:testDebugUnitTest --tests '*DemoScopeTest' :app:assembleDebugAndroidTest --offline --no-daemon
```

## Master-orchestrator W0 baseline — 2026-12-20

The following command was run from the repository root in PowerShell with
process-scoped `JAVA_HOME` pointing to the installed Temurin 17 and
`ANDROID_HOME` to the installed Android SDK:

```powershell
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' testDebugUnitTest lint assembleDebug --offline --no-daemon
```

Result: **BUILD SUCCESSFUL**, 107 Gradle tasks (40 executed, 67 up-to-date).
The app JVM test task was up-to-date; this command did not run the pure Kotlin
modules' `test` tasks. It is not evidence that the full JVM suite was executed.
AGP legacy DSL/Kotlin and variant API deprecation warnings remain. The current
SARIF reports contain 0 errors and 20 warnings for `app`, and 0 errors and 7
warnings for `core:database`; severities were read from each rule's default
configuration when a result did not specify its own level. The debug APK is
44,915,814 bytes; assembly was up-to-date rather than a fresh rebuild.
App warning categories: `AndroidGradlePluginVersion` 3, `DataExtractionRules`
1, `GradleDependency` 7, `MissingApplicationIcon` 1, `NewerVersionAvailable`
3, `UseKtx` 4, and `UseTomlInstead` 1. The database warnings are all
`UseTomlInstead` (7).

A fresh full configured JVM test run used:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :app:testDebugUnitTest :core:database:testDebugUnitTest :core:model:test :core:common:test :core:media:test :core:export:test :feature:review:test --rerun-tasks --offline --no-daemon
```

Result: **BUILD SUCCESSFUL**, 66 tasks executed. Fresh JUnit XML reports contain
77 tests, 0 failures, 0 errors and 0 skipped: app 28, database 5, model 15,
common 3, media 4, export 20, and review 2. Screenshot tests include the
incorrectly labelled empty-results capture described below; passing them does
not validate that screen.

After each of the four W1 audit-report merges, the integrator ran:

```powershell
. .\scripts\env.ps1
& 'C:\Users\EbiThr\tools\gradle\gradle-9.6.0\bin\gradle.bat' :app:testDebugUnitTest :core:database:testDebugUnitTest :core:model:test :core:common:test :core:media:test :core:export:test :feature:review:test lint assembleDebug --offline --no-daemon
```

All four commands returned **BUILD SUCCESSFUL**, each with 119 actionable tasks:
2 executed and 117 up-to-date. These reused the previous test results and are
not four fresh executions of the suite.

`adb devices -l` reported no connected devices. The installed AVD is
`Pixel_7_API_36`. The theme-persistence and video pause/cancel B0 regression
proofs require Android instrumentation and remain unverified in this session.
The installed tool locations and missing-path handling of `scripts/env.ps1`
were checked in separate PowerShell processes; no user or machine environment
variables were modified.

The integrator ran `powershell.exe -NoProfile -File tools\emulator\tests\run-tests.ps1`
in the isolated emulator worktree: **15 tests passed**, including exclusive
lock behavior, stale-lock preservation, physical-phone rejection and health
entry-point exit codes. After integration, the command
`powershell.exe -NoProfile -File tools\emulator\health-check.ps1 -AdbPath 'C:\Users\EbiThr\tools\android-sdk\platform-tools\adb.exe'`
returned `no-device` and exit code 1; the lock was released. ADB calls have no
timeout. No emulator stability, instrumented runner or device acceptance is
established by these checks.

The screenshot named `results_empty.png` was inspected and shows the import
screen. The emulator image named `emulator_wave0_app_dashboard.png` shows a
splash screen. Neither image establishes its stated screen.

## Wave 0 screenshot foundation — 2026-12-19

- Android SDK emulator package and API 36.1 Google APIs system image are installed.
- AVD `Pixel_7_API_36` booted successfully and `adb devices -l` reported
  `emulator-5554`, `BOOT_COMPLETED=1`.
- Roborazzi 1.82.0 and Robolectric 4.18.1 are configured for JVM Compose captures.
- Six screenshot tests passed and `verifyRoborazziDebug` passed:
  - `dashboard_dark.png`
  - `dashboard_light.png`
  - `results_with_data.png`
  - `results_empty.png`
  - `settings.png`
  - `vehicle_detail.png`
- The app was installed and launched on the emulator. `adb screencap` produced
  `screenshots/current/emulator_wave0_app_dashboard.png`.
- The connected suite ran 21 tests on the emulator: 15 passed and 6 failed.
  Failures are existing theme-persistence and synthetic video decode timeout tests;
  no screenshot-baseline failure is part of that result.
- `docs/MASTER_ROADMAP_v2.md`, `docs/EMULATOR_SETUP.md`, and
  `docs/SCREENSHOT_TESTING.md` describe the setup and acceptance commands.

## Fresh audit baseline — 2026-12-19

## Wave 1 implementation verification — 2026-12-19

- Engineering platform full suite: 95 tests passed, 1 skipped.
- Android focused modules:
  `:core:model:test :core:database:testDebugUnitTest :core:export:test :feature:review:test :app:testDebugUnitTest`
  — **BUILD SUCCESSFUL** after 55 executable Gradle actions.
- Added and executed:
  - pure domain recognition contracts and deterministic fake implementations;
  - batch selection/filter/count tests;
  - review ViewModel tests;
  - CSV/JSON/ZIP evidence export tests.
- P4 gate verdict: **not activated before owner acceptance**. The 2026-12-31 risk acceptance covers personal, non-commercial use; accuracy, latency and RAM are NOT MEASURED. The synthetic benchmark is not real Iranian-plate
  accuracy evidence. Real model/dataset/device acceptance remains unmeasured.

## Wave 2 integration verification — 2026-12-19

- Platform integration suite: 19 worker/reviewer/approval tests passed.
- Android review/export integration suite passed:
  `:app:testDebugUnitTest :core:export:test :feature:review:test --rerun-tasks --no-daemon --offline`
  — **BUILD SUCCESSFUL**.
- A persisted platform demo now verifies worker -> reviewer -> human approval.
- An Android JVM demo verifies plate/violation/address edit -> approval -> ZIP
  reports and evidence entry creation.
- `docs/DEVICE_TEST_PLAN.md` defines manual device checks; no device/execution
  claim is made.

## Fresh completion check — 2026-12-19

- Engineering platform: 96 tests passed, 1 skipped.
- Dataset tooling: 19 tests passed.
- Android: `testDebugUnitTest lint assembleDebug --rerun-tasks --no-daemon --offline`
  — **BUILD SUCCESSFUL**; 103 actionable Gradle tasks completed.
- Native-library strip warning remains an informational build warning:
  `libandroidx.graphics.path.so`, `libimage_processing_util_jni.so`,
  `libsurface_util_jni.so` were packaged as-is.
- `adb devices -l` reported no connected devices or emulator.
- Debug APK exists under `app/build/outputs/apk/debug/app-debug.apk`.

- Android build, JVM tests and lint ran with JDK 17 and the local Android SDK:
  `testDebugUnitTest lint assembleDebug --no-daemon --offline` — **passed**
  (97 Gradle actions; 10 executed, 87 up-to-date).
- Android SDK: no connected devices or emulators were detected.
- Dataset tooling: 19 Python tests passed.
- Synthetic benchmark: passed as a synthetic smoke test only; the reported metrics
  are not real model accuracy.
- Engineering platform: 77 unittest cases passed, 1 skipped; the full suite
  includes three new safe-execution tests.
- Ollama discovery found `qwen3-embedding:0.6b` and `qwen2.5-coder:1.5b`.
- Actual local inference was verified through the platform CLI with
  `qwen2.5-coder:1.5b`; it returned `LOCAL_OK`. This is generation evidence,
  not engineering-task acceptance or model quality evaluation.
- Model assets and the permissioned labeled dataset required by P4 remain absent.

## Autonomous implementation and review verification — 2026-12-19

- `.\gradlew.bat lintDebug assembleDebug testDebugUnitTest --rerun-tasks --no-daemon --offline`
  — **passed**. Debug APK and app/database lint/build tasks completed.
- `.\gradlew.bat :app:testDebugUnitTest :core:export:test --rerun-tasks --no-daemon --offline`
  — **passed** after independent-review fixes.
- `.\gradlew.bat :app:assembleDebugAndroidTest :app:testDebugUnitTest :core:export:test --no-daemon --offline`
  — **passed**; the updated app instrumentation APK compiled.
- `python -m unittest discover -s data-collection\tests -v` — **19 tests passed**.
- Engineering platform: **40 unittest cases passed**.
- `adb devices -l` — no devices. All instrumentation tests, including the new
  persistable content-URI grant lifecycle test, remain unexecuted.
- Independent review corrected decoder stall timeout, undiscoverable instrumentation
  tests, CSV formula injection, invalid XML controls, URI grant accumulation,
  leading-control-character formulas, terminal URI grant release, and test coverage
  gaps. A final grant-lifecycle test and test provider now compile.

## Foundation wave A–E verification

Commands ran from the repository root in PowerShell with process-scoped
`JAVA_HOME=C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot`
and `ANDROID_HOME=C:\Users\EbiThr\tools\android-sdk`.

- `.\gradlew.bat assembleDebug` — **passed**. Debug APK:
  `app/build/outputs/apk/debug/app-debug.apk` (44,607,150 bytes).
- `.\gradlew.bat lint` — **passed**, 0 errors; 14 app warnings and 7
  `core:database` warnings. AGP legacy API/Kotlin plugin deprecations remain.
- `.\gradlew.bat testDebugUnitTest` — **passed**.
- `.\gradlew.bat assembleDebugAndroidTest` and
  `.\gradlew.bat :core:database:assembleDebugAndroidTest` — **passed**; app UI
  and Room migration test APKs compile.
- `.\gradlew.bat :app:testDebugUnitTest :core:model:test :core:common:test :core:database:testDebugUnitTest :core:media:test :core:export:test --rerun-tasks`
  — **passed: 44 JVM tests, 0 failures** (app 14, model 7, common 3, database
  4, media 4, export 12).
- `python -m unittest discover -s benchmark\tests -v` — **passed: 8 tests**.
- `python benchmark\scripts\evaluate.py benchmark\fixtures\synthetic.json` —
  **passed as a synthetic smoke test only** (2 invented samples). The resulting
  metrics are not model accuracy or a real evaluation.
- `adb devices -l` listed no devices. `.\gradlew.bat connectedDebugAndroidTest`
  therefore **could not run** and failed with `No connected devices!`. UI
  navigation/theme-persistence tests and the Room 1→2 migration test were
  compiled but not executed.

The current wave has no model inference, real permissioned evaluation data,
export writer, or instrumented-device result. The debug APK is not a production
or acceptance build.

## Phase 1 mock UI verification — 2026-12-19

From the repository root with process-scoped
`JAVA_HOME=C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot`
and `ANDROID_HOME=C:\Users\EbiThr\tools\android-sdk`:

- `.\gradlew.bat :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest --no-daemon`
  passed: app and Android-test APKs built, 14 JVM tests passed, lint reported
  0 errors and 13 warnings. Existing AGP deprecations and native stripping
  warnings remain. An initial run failed to compile the new time-picker test
  because Espresso was missing; the free AndroidX test dependency was added.
- `.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon` failed with
  `No connected devices!`. `adb devices` listed none and the local SDK has no
  emulator executable. Navigation, scheduled time-picker interaction, actual
  preference persistence and visual RTL behavior were **not executed**.
- The local Vazirmatn fonts and OFL text/NOTICE were reused. The debug APK and
  Phase 1 demo are not production-ready; existing later-phase media work is not
  validated or accepted by these checks.

## Current phase 0 skeleton verification — 2026-12-19

The existing demo and initial media code were preserved. `:core:model` is an
empty Kotlin/JVM module consumed by `:app`; it has no source or tests yet.
Commands below ran in PowerShell from the repository root with process-scoped
`JAVA_HOME=C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot`
and `ANDROID_HOME=C:\Users\EbiThr\tools\android-sdk`.

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :core:model:test :app:assembleDebugAndroidTest :app:lintDebug --no-daemon --offline`
  failed because the newly configured Kotlin/JVM plugin marker was not cached.
- The same command without `--offline` passed. The debug and Android-test APKs
  built; all 14 app JVM tests passed; `:core:model:test` was `NO-SOURCE`. Lint
  reported 0 errors and 13 warnings. Existing AGP deprecations and native
  library stripping warnings remain.
- `.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon --offline` failed
  because an Android test-platform dependency was not cached.
- `.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon` failed with
  `No connected devices!`. No instrumented or UI tests ran; the SDK has no
  emulator executable and `adb devices` listed no devices.
- `git --no-pager diff --check` passed.

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. Device execution, visual
verification, real processing and model/license evaluation remain outstanding.
The earlier approval pause was superseded by the user's autonomous phase request.

## Project audit, file preview and camera foundation

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug --no-daemon`
  passed. Fourteen JVM tests passed, including three sampled-YUV preview tests;
  Android test code compiled but was not run. The separate rotation-metadata
  test had previously been nested inside another function and was not
  discoverable; it is now a JUnit test method, pending Android execution.
- A navigation/form-preservation test was added for switching theme and returning
  to the import screen; it also requires Android execution.
- A corrupt-file import regression test was added. The command
  `.\gradlew.bat :app:assembleDebugAndroidTest :app:lintDebug --no-daemon`
  passed after the addition. The test was compiled, not executed.
- A one-minute, 600-frame synthetic H.264 fixture and streaming PTS/frame-count
  test were added. The final instrumentation APK build compiles this test but
  does not run it. The fixture contains generated imagery only and no audio.
- Lint passed with twelve warnings: prior warnings plus three suggestions to
  upgrade the newly added CameraX 1.6.2 artifacts. AGP deprecations and native
  library stripping warnings remain. CI now compiles the test APK and includes
  dataset/local-agent test jobs, but has not run on GitHub and does not execute
  instrumentation tests. Its YAML and expected job commands were checked locally.
- The camera permission flow, preview, timestamp semantics, rotation, lifecycle,
  failure recovery and frame release, and actual video preview/decoder behavior
  remain unverified on Android. No device was connected.
- `python -m unittest discover -s .\data-collection\tests -v` passed eleven
  synthetic tests. `.\tools\local-agent\test-run-phase.ps1` and
  `.\tools\local-agent\test-create-models.ps1` passed with a fake local model
  runner; no model was invoked or created. A 52,004-character UTF-8 stdin
  round trip to a native process also passed.

## Initial P2 decoder controls

- The combined Android build, JVM-test, Android-test-APK and lint command below
  passed. The 11 JVM tests cover existing checkpoint, metadata and theme logic;
  they do not execute the new ViewModel or MediaCodec.
- Added an instrumented synthetic-video test for select, pause, resume, frame
  count and reset. The test APK compiles, but this test and the other Android
  tests have **not** run: `adb devices` reported no connected devices and the
  configured SDK has no emulator executable.
- Lint passed with nine warnings: the previous seven plus two newer-version
  suggestions for the newly explicit Lifecycle dependencies. AGP deprecations
  and the native-library stripping warning remain.
- Frame counts, cancellation, URI lifetime and configuration-change behavior
  are therefore not device-verified. The selected URI is held in memory only;
  replacement of its contents is not detected, so it must remain unchanged.

## P2/P3 foundations — 2026-12-19

- Android: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug --no-daemon` passed. Nine JVM tests ran (five theme and four metadata validation). The picker, actual `MediaExtractor` metadata read, navigation and preference persistence still require Android execution; the instrumented test APK built but tests did not run.
- A synthetic 64×48 video fixture was generated for the instrumented metadata test; no user video or personal data was used.
- Dataset tooling: `python -m unittest discover -s .\data-collection\tests -v` passed eleven synthetic tests under Python 3.13.3. Checks include recording/split consistency, checksums, path containment, permission status, duplicate images, malformed geometry, deterministic splitting and safe output creation.
- An oversized-coordinate test initially exposed a numeric overflow; validation was fixed and all tests passed on rerun.
- Pylance MCP could not initialize; available editor problem diagnostics reported no errors in the new Python files. No actual dataset, model evaluation, live camera or video-frame decoding was tested.
- A standalone streaming decoder and frame-index/PTS resume tracker were added. Two JVM resume tests passed, including repeated PTS and checkpoint mismatch/truncation. Android decoder, rotation and variable-frame-rate tests were compiled but not executed; synthetic VFR timestamps and the rotation matrix were inspected with FFmpeg.

## P1 in progress — demo UI and theme

On 2026-12-18 the following command was run from the project root using JDK 17
and the local Android SDK:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug --no-daemon
```

- Debug app build and Android-test APK build passed.
- Five JVM theme tests passed. They cover schedule boundaries, invalid equal
  schedule times, fake-storage persistence and reported storage failure. They
  do not test Android `SharedPreferences` or the UI.
- Android UI tests for navigation and preference persistence were compiled but
  **not executed**: no emulator is installed and no device was connected.
- Lint passed with seven warnings: four version suggestions, backup extraction
  rules, missing application icon and the `UseKtx` suggestion for preference
  editing. Existing AGP/Kotlin compatibility deprecations remain. The build
  also reported it could not strip `libandroidx.graphics.path.so`.
- An initial build failed due to a missing generated `R` import; this was fixed
  and the combined command subsequently passed.

P1 is not complete until device/emulator execution and remaining demo acceptance
checks are performed. No model or real processing was tested.

## P0 step 0.4 — build integration

Build commands were run with process-scoped environment values only:
`JAVA_HOME=C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot`
and `ANDROID_HOME=C:\Users\EbiThr\tools\android-sdk`. User and machine environment
variables remain unset/unchanged.

The initial API 37.0 attempts failed at `:app:checkDebugAarMetadata` because Compose
foundation, foundation-layout, animation and UI 1.13.1 each require compile API
37.1. The project was configured for API 37 minor 1 and platform
`platforms/android-37.1` was installed; the approved BOM, targetSdk and pinned tool
versions were retained.

| Date | Command | Result | Notes |
|---|---|---|---|
| 2026-12-18 | `.\gradlew.bat :app:assembleDebug` | **Passed** | After the initial API 37.0 attempt failed AAR metadata checks, configured compile SDK as API 37 minor 1 and installed `platforms/android-37.1`. APK produced at `app/build/outputs/apk/debug/app-debug.apk` (33,841,148 bytes). |
| 2026-12-18 | `.\gradlew.bat :app:testDebugUnitTest` | **Passed; NO-SOURCE** | Task executed successfully; there are no unit-test source files yet, so no tests were run. |
| 2026-12-18 | `.\gradlew.bat :app:lintDebug` | **Passed with warnings** | Six warnings: four suggest newer pinned tool versions, one recommends Android backup extraction rules, and one reports no app icon. No lint errors. |

AGP 9.3 official documentation confirms JDK 17, Gradle 9.5.0 minimum, Build Tools
36.0.0, and API level 37 support. Compose BOM 2026.12.00 resolves Compose 1.13.1,
whose AAR metadata requires `minCompileSdk=37` and `minCompileMinorSdk=1`. The
project now compiles against API 37 minor 1 via the documented AGP `minorApiLevel`
setting, while `targetSdk` remains 37 and all approved tool/dependency versions
remain unchanged. The API 37.1 platform package is 67,500,655 bytes and declares
the standard `android-sdk-license`; no preview or non-standard license was
accepted.

The installed platform archive's repository SHA-1
(`62aeba1ec09c2b1fdf888e79549daf678fa0d75f`) matched the downloaded archive; the
temporary verification copy was removed. AGP 9 deprecation warnings remain for the
temporary legacy-DSL/Kotlin compatibility properties and legacy variant APIs. The
four lint version suggestions (Gradle 9.9.4, AGP 9.5.3, Kotlin 2.5.0 and Compose
plugin 2.5.0) do not override the approved version matrix. Other lint warnings are
`DataExtractionRules` and `MissingApplicationIcon`. CI was not run because the repo
has not been pushed to GitHub. P0 build, unit-test-task and lint acceptance criteria
are met; the unit-test source set is still empty.

## Track B0 initial individual instrumentation traces — 2026-12-19

Pixel_7_API_36, API 36.1; each test invoked serially with `adb shell am instrument -w -r -e class <test> com.example.iranplatereader.test/androidx.test.runner.AndroidJUnitRunner`. Full runner output follows.

### com.example.iranplatereader.app.DemoNavigationTest#themeChoicePersistsAcrossActivityRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=themeChoicePersistsAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ تیره' (ignoreCase: false))
Semantics of the node:
Node #187 at (l=42.0, t=879.0, r=1038.0, b=984.0)px, Tag: 'theme_DARK'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[تیره]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_DARK')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.themeChoicePersistsAcrossActivityRecreation(DemoNavigationTest.kt:134)

INSTRUMENTATION_STATUS: stream=
Error in themeChoicePersistsAcrossActivityRecreation(com.example.iranplatereader.app.DemoNavigationTest):
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ تیره' (ignoreCase: false))
Semantics of the node:
Node #187 at (l=42.0, t=879.0, r=1038.0, b=984.0)px, Tag: 'theme_DARK'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[تیره]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_DARK')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.themeChoicePersistsAcrossActivityRecreation(DemoNavigationTest.kt:134)

INSTRUMENTATION_STATUS: test=themeChoicePersistsAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 21.478
There was 1 failure:
1) themeChoicePersistsAcrossActivityRecreation(com.example.iranplatereader.app.DemoNavigationTest)
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ تیره' (ignoreCase: false))
Semantics of the node:
Node #187 at (l=42.0, t=879.0, r=1038.0, b=984.0)px, Tag: 'theme_DARK'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[تیره]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_DARK')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.themeChoicePersistsAcrossActivityRecreation(DemoNavigationTest.kt:134)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

## Independent B0 acceptance verification — 2026-12-19

- Emulator: `Pixel_7_API_36(AVD) - 16`, API 36.1 Google APIs, boot completed.
- Command: `.\gradlew.bat connectedDebugAndroidTest --no-daemon`
- Result: **21/21 app instrumentation tests passed, 0 failed**.
- The separate `:core:database:connectedDebugAndroidTest` module also passed:
  2/2 tests, 0 failed.
- Unit/build/lint evidence from the completed Track B0 run remains in this report.
- Six baseline PNGs were visually inspected and accepted:
  [dashboard_dark.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/dashboard_dark.png),
  [dashboard_light.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/dashboard_light.png),
  [results_with_data.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/results_with_data.png),
  [results_empty.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/results_empty.png),
  [settings.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/settings.png),
  [vehicle_detail.png](/c:/Users/EbiThr/Desktop/pelak/iran-plate-reader/screenshots/baselines/vehicle_detail.png).
- Visual review conclusion: all six contain rendered Persian RTL UI; none is blank,
  shows an error/placeholder-only state unintentionally, or has missing glyph rendering.
- No screenshot baseline was modified or recaptured for test success.

## Track B0 diagnosis and final verification — 2026-12-19

Initial runs in this section were serial, one method per `adb shell am instrument -w -r
-e class ...` invocation. The original source line numbers below refer to the
initial runs; the changed source locations are also given.

| Test | Classification and evidence | Fix and final result |
|---|---|---|
| `DemoNavigationTest.themeChoicePersistsAcrossActivityRecreation` | **PRODUCT_BUG**: initial `DemoNavigationTest.kt:134` assertion saw `theme_DARK` text `تیره`, not `✓ تیره`. `AndroidThemeSettingsStorage.kt:10` used `keys` inside `buildMap`, resolving the empty builder map's keys instead of the storage key list. | Qualify `Companion.keys`; individual rerun passed, full suite passed. |
| `DemoNavigationTest.lightAndSystemChoicesPersistAcrossActivityRecreation` | **PRODUCT_BUG**: initial `DemoNavigationTest.kt:147` saw `روشن`, not `✓ روشن`, after recreation; same empty-key storage read at `AndroidThemeSettingsStorage.kt:10`. | Same storage fix; individual rerun passed, full suite passed for both modes. |
| `DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation` | **ENVIRONMENT + TEST_BUG + PRODUCT_BUG**: initial `DemoNavigationTest.kt:115` raised `RootViewWithoutFocusException`. Device logcat reported `ANR in com.android.systemui`, `Reason: ... failed to complete startup`; `dumpsys window` showed `Application Not Responding: com.android.systemui` as current focus. After dismissing the ANR, `DemoNavigationTest.kt:110` failed an exact text match for `21:15` even though the node text was `شروع حالت تیره: 21:15`. The storage read bug also affected schedule recreation. | Recover the API 36.1 emulator from its SystemUI startup ANR; target the dialog root; assert each full time label exactly (stored settings remain asserted); fix storage. Full suite passed. |
| `VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress` | **PRODUCT_BUG**: initial timeout `TimeoutKt.TimeoutCancellationException(Timeout.kt:188)`; diagnostic timeout reported `decodeStatus=STOPPING`, `reading=false`. In `VideoImportViewModel.kt:176`, returning from IO to the cancelled coroutine could prevent the terminal-state update. | Run cancellation cleanup and state transition in `NonCancellable`; individual rerun and full suite passed, including frame count and checkpoint assertions. |
| `VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress` | **PRODUCT_BUG**: same initial timeout frame; diagnostic reported `decodeStatus=STOPPING`, `reading=false`, after immediate pause/cancel. | Same cancellation cleanup fix; individual rerun and full suite passed, including cleared checkpoint. |
| `VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission` | **TEST_BUG**: initial timeout at `Timeout.kt:188`; diagnostic reported `reading=true`. Device logcat showed `FATAL EXCEPTION` in the separately started test-provider process: `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics` at `TestVideoProvider.openFile(Unknown Source:2)` (original `TestVideoProvider.kt:12`), caused by `ClassNotFoundException`. Its static fixture reference was also process-local. | Java test provider `TestVideoProvider.java:14` serves the test APK's uncompressed synthetic asset independently of process state; permission cleanup is in `finally`. Individual rerun and full suite passed with grant and release assertions intact. |

No case was classified FLAKY. The environment requirement is a booted
`Pixel_7_API_36` API 36.1 Google APIs emulator with no system ANR dialog
obscuring window focus; its startup ANR was dismissed before final validation.
The successful run used the JDK 17 and Android SDK paths documented above:

- `.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon --offline --console=plain`
  — **21 passed, 0 failed, 0 skipped** on `Pixel_7_API_36(AVD) - 16`.
- `.\gradlew.bat :app:testDebugUnitTest --no-daemon --offline --quiet` — passed.
- `git diff --check` — passed before this append.

No screenshot baselines were updated. No failures remain requiring a TASKS.md
follow-up. The initial raw per-test instrumentation outputs and diagnostic
reruns in this section preserve the failure traces; media timeout diagnostics additionally
record the last observed state.

### com.example.iranplatereader.app.DemoNavigationTest#scheduledThemeAndConfiguredTimesPersistAcrossRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

INSTRUMENTATION_STATUS: stream=
Error in scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest):
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 25.198
There was 1 failure:
1) scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest)
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### com.example.iranplatereader.app.DemoNavigationTest#lightAndSystemChoicesPersistAcrossActivityRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=lightAndSystemChoicesPersistAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ روشن' (ignoreCase: false))
Semantics of the node:
Node #184 at (l=42.0, t=721.0, r=1038.0, b=826.0)px, Tag: 'theme_LIGHT'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[روشن]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_LIGHT')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.lightAndSystemChoicesPersistAcrossActivityRecreation(DemoNavigationTest.kt:147)

INSTRUMENTATION_STATUS: stream=
Error in lightAndSystemChoicesPersistAcrossActivityRecreation(com.example.iranplatereader.app.DemoNavigationTest):
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ روشن' (ignoreCase: false))
Semantics of the node:
Node #184 at (l=42.0, t=721.0, r=1038.0, b=826.0)px, Tag: 'theme_LIGHT'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[روشن]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_LIGHT')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.lightAndSystemChoicesPersistAcrossActivityRecreation(DemoNavigationTest.kt:147)

INSTRUMENTATION_STATUS: test=lightAndSystemChoicesPersistAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 16.438
There was 1 failure:
1) lightAndSystemChoicesPersistAcrossActivityRecreation(com.example.iranplatereader.app.DemoNavigationTest)
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '✓ روشن' (ignoreCase: false))
Semantics of the node:
Node #184 at (l=42.0, t=721.0, r=1038.0, b=826.0)px, Tag: 'theme_LIGHT'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[روشن]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'theme_LIGHT')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.lightAndSystemChoicesPersistAcrossActivityRecreation(DemoNavigationTest.kt:147)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### com.example.iranplatereader.app.media.VideoImportViewModelTest#selectedVideoCanPauseResumeAndClearItsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: stream=
Error in selectedVideoCanPauseResumeAndClearItsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest):
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.898
There was 1 failure:
1) selectedVideoCanPauseResumeAndClearItsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest)
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### com.example.iranplatereader.app.media.VideoImportViewModelTest#cancelDuringImmediatePauseDiscardsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: stream=
Error in cancelDuringImmediatePauseDiscardsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest):
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.344
There was 1 failure:
1) cancelDuringImmediatePauseDiscardsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest)
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### com.example.iranplatereader.app.media.VideoImportViewModelTest#terminalDecodeStatesReleasePersistableContentUriPermission
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: stream=
Error in terminalDecodeStatesReleasePersistableContentUriPermission(com.example.iranplatereader.app.media.VideoImportViewModelTest):
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.294
There was 1 failure:
1) terminalDecodeStatesReleasePersistableContentUriPermission(com.example.iranplatereader.app.media.VideoImportViewModelTest)
kotlinx.coroutines.TimeoutCancellationException: Timed out waiting for 15000 ms
	at kotlinx.coroutines.TimeoutKt.TimeoutCancellationException(Timeout.kt:188)
	at kotlinx.coroutines.TimeoutCoroutine.run(Timeout.kt:156)
	at kotlinx.coroutines.EventLoopImplBase$DelayedRunnableTask.run(EventLoop.common.kt:505)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.DefaultExecutor.run(DefaultExecutor.kt:105)
	at java.lang.Thread.run(Thread.java:1563)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.DemoNavigationTest#themeChoicePersistsAcrossActivityRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=themeChoicePersistsAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=.
INSTRUMENTATION_STATUS: test=themeChoicePersistsAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_RESULT: stream=

Time: 8.724

OK (1 test)


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.DemoNavigationTest#lightAndSystemChoicesPersistAcrossActivityRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=lightAndSystemChoicesPersistAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=.
INSTRUMENTATION_STATUS: test=lightAndSystemChoicesPersistAcrossActivityRecreation
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_RESULT: stream=

Time: 11.159

OK (1 test)


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.DemoNavigationTest#scheduledThemeAndConfiguredTimesPersistAcrossRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

INSTRUMENTATION_STATUS: stream=
Error in scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest):
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 21.952
There was 1 failure:
1) scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest)
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@2c92533, window-token=android.view.ViewRootImpl$W@2c92533, has-window-focus=false, layout-params-type=1, layout-params-string={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=1080, height=2400, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(fillxfill) ty=BASE_APPLICATION wanim=0x103030d
  fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH DRAWS_SYSTEM_BAR_BACKGROUNDS
  pfl=NO_MOVE_ANIMATION EDGE_TO_EDGE_ENFORCED FORCE_DRAW_STATUS_BAR_BACKGROUND FIT_INSETS_CONTROLLED
  bhv=DEFAULT
  fitSides=
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=3}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:115)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:92)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#selectedVideoCanPauseResumeAndClearItsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress$lambda$0(VideoImportViewModelTest.kt:36)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda15.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress(VideoImportViewModelTest.kt:24)

INSTRUMENTATION_STATUS: stream=
Error in selectedVideoCanPauseResumeAndClearItsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest):
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress$lambda$0(VideoImportViewModelTest.kt:36)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda15.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress(VideoImportViewModelTest.kt:24)

INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.944
There was 1 failure:
1) selectedVideoCanPauseResumeAndClearItsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest)
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress$lambda$0(VideoImportViewModelTest.kt:36)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda15.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.selectedVideoCanPauseResumeAndClearItsProgress(VideoImportViewModelTest.kt:24)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#cancelDuringImmediatePauseDiscardsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress$lambda$0(VideoImportViewModelTest.kt:118)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda14.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress(VideoImportViewModelTest.kt:108)

INSTRUMENTATION_STATUS: stream=
Error in cancelDuringImmediatePauseDiscardsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest):
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress$lambda$0(VideoImportViewModelTest.kt:118)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda14.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress(VideoImportViewModelTest.kt:108)

INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.331
There was 1 failure:
1) cancelDuringImmediatePauseDiscardsProgress(com.example.iranplatereader.app.media.VideoImportViewModelTest)
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=VideoMetadata(mimeType=video/avc, width=64, height=48, durationUs=1000000, rotationDegrees=0), reading=false, decodeStatus=STOPPING, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress$lambda$0(VideoImportViewModelTest.kt:118)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda14.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.cancelDuringImmediatePauseDiscardsProgress(VideoImportViewModelTest.kt:108)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Diagnostic rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#terminalDecodeStatesReleasePersistableContentUriPermission
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=null, reading=true, decodeStatus=IDLE, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission$lambda$0(VideoImportViewModelTest.kt:154)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda25.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission(VideoImportViewModelTest.kt:139)

INSTRUMENTATION_STATUS: stream=
Error in terminalDecodeStatesReleasePersistableContentUriPermission(com.example.iranplatereader.app.media.VideoImportViewModelTest):
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=null, reading=true, decodeStatus=IDLE, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission$lambda$0(VideoImportViewModelTest.kt:154)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda25.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission(VideoImportViewModelTest.kt:139)

INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 15.241
There was 1 failure:
1) terminalDecodeStatesReleasePersistableContentUriPermission(com.example.iranplatereader.app.media.VideoImportViewModelTest)
java.lang.AssertionError: Timed out waiting for state; last state: VideoImportState(metadata=null, reading=true, decodeStatus=IDLE, decodedFrames=0, checkpoint=null, preview=null, previewError=null, durableResume=false, resumeWarning=null, error=null)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$awaitState$1.invokeSuspend(VideoImportViewModelTest.kt:180)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
	at kotlinx.coroutines.internal.ScopeCoroutine.afterResume(Scopes.kt:28)
	at kotlinx.coroutines.AbstractCoroutine.resumeWith(AbstractCoroutine.kt:100)
	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:47)
	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:99)
	at kotlinx.coroutines.EventLoopImplBase.processNextEvent(EventLoop.common.kt:263)
	at kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:95)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking(Builders.kt:69)
	at kotlinx.coroutines.BuildersKt.runBlocking(Unknown Source:1)
	at kotlinx.coroutines.BuildersKt__BuildersKt.runBlocking$default(Builders.kt:47)
	at kotlinx.coroutines.BuildersKt.runBlocking$default(Unknown Source:1)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.awaitState(VideoImportViewModelTest.kt:178)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission$lambda$0(VideoImportViewModelTest.kt:154)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest$$ExternalSyntheticLambda25.invoke(D8$$SyntheticClass:0)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo(SyntheticVideo.kt:17)
	at com.example.iranplatereader.app.media.SyntheticVideoKt.withSyntheticVideo$default(SyntheticVideo.kt:9)
	at com.example.iranplatereader.app.media.VideoImportViewModelTest.terminalDecodeStatesReleasePersistableContentUriPermission(VideoImportViewModelTest.kt:139)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Fix rerun com.example.iranplatereader.app.DemoNavigationTest#scheduledThemeAndConfiguredTimesPersistAcrossRecreation
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@16c90f0, window-token=android.view.ViewRootImpl$W@16c90f0, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

INSTRUMENTATION_STATUS: stream=
Error in scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest):
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@16c90f0, window-token=android.view.ViewRootImpl$W@16c90f0, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 18.221
There was 1 failure:
1) scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest)
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@16c90f0, window-token=android.view.ViewRootImpl$W@16c90f0, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Fix rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#selectedVideoCanPauseResumeAndClearItsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=.
INSTRUMENTATION_STATUS: test=selectedVideoCanPauseResumeAndClearItsProgress
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_RESULT: stream=

Time: 0.885

OK (1 test)


INSTRUMENTATION_CODE: -1

```

### Fix rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#cancelDuringImmediatePauseDiscardsProgress
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=.
INSTRUMENTATION_STATUS: test=cancelDuringImmediatePauseDiscardsProgress
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_RESULT: stream=

Time: 1.046

OK (1 test)


INSTRUMENTATION_CODE: -1

```

### Fix rerun com.example.iranplatereader.app.media.VideoImportViewModelTest#terminalDecodeStatesReleasePersistableContentUriPermission
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.media.VideoImportViewModelTest:
INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.media.VideoImportViewModelTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=.
INSTRUMENTATION_STATUS: test=terminalDecodeStatesReleasePersistableContentUriPermission
INSTRUMENTATION_STATUS_CODE: 0
INSTRUMENTATION_RESULT: stream=

Time: 0.494

OK (1 test)


INSTRUMENTATION_CODE: -1

```

### Scheduled test after emulator SystemUI ANR recovery
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@201b735, window-token=android.view.ViewRootImpl$W@201b735, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

INSTRUMENTATION_STATUS: stream=
Error in scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest):
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@201b735, window-token=android.view.ViewRootImpl$W@201b735, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 32.926
There was 1 failure:
1) scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest)
androidx.test.espresso.base.RootViewPicker$RootViewWithoutFocusException: Waited for the root of the view hierarchy to have window focus and not request layout for 10 seconds. If you specified a non default root matcher, it may be picking a root that never takes focus. Root:
Root{application-window-token=android.view.ViewRootImpl$W@201b735, window-token=android.view.ViewRootImpl$W@201b735, has-window-focus=false, layout-params-type=2, layout-params-string={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, decor-view-string=DecorView{id=-1, visibility=VISIBLE, width=840, height=1141, has-focus=false, has-focusable=true, has-window-focus=false, is-clickable=false, is-enabled=true, is-focused=false, is-focusable=false, is-layout-requested=false, is-selected=false, layout-params={(0,0)(wrapxwrap) gr=CENTER sim={adjust=pan} ty=APPLICATION fmt=TRANSLUCENT wanim=0x103030e
  fl=DIM_BEHIND SPLIT_TOUCH HARDWARE_ACCELERATED
  pfl=EDGE_TO_EDGE_ENFORCED
  bhv=DEFAULT
  fitTypes=statusBars navigationBars captionBar systemOverlays
  frameRateBoostOnTouch=true
  dvrrWindowFrameRateHint=true}, tag=null, root-is-layout-requested=false, has-input-connection=false, x=0.0, y=0.0, child-count=1}}
	at dalvik.system.VMStack.getThreadStackTrace(Native Method)
	at java.lang.Thread.getStackTrace(Thread.java:2842)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:34)
	at androidx.test.espresso.base.EspressoExceptionHandler.handleSafely(EspressoExceptionHandler.java:26)
	at androidx.test.espresso.base.DefaultFailureHandler$TypedFailureHandler.handle(DefaultFailureHandler.java:158)
	at androidx.test.espresso.base.DefaultFailureHandler.handle(DefaultFailureHandler.java:120)
	at androidx.test.espresso.ViewInteraction.waitForAndHandleInteractionResults(ViewInteraction.java:385)
	at androidx.test.espresso.ViewInteraction.desugaredPerform(ViewInteraction.java:212)
	at androidx.test.espresso.ViewInteraction.perform(ViewInteraction.java:140)
	at com.example.iranplatereader.app.DemoNavigationTest.setDialogTime(DemoNavigationTest.kt:116)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:93)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```

### Scheduled test after dismissal of SystemUI startup ANR
```text
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stream=
com.example.iranplatereader.app.DemoNavigationTest:
INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: 1
INSTRUMENTATION_STATUS: class=com.example.iranplatereader.app.DemoNavigationTest
INSTRUMENTATION_STATUS: current=1
INSTRUMENTATION_STATUS: id=AndroidJUnitRunner
INSTRUMENTATION_STATUS: numtests=1
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '21:15' (ignoreCase: false))
Semantics of the node:
Node #195 at (l=570.0, t=1195.0, r=1038.0, b=1300.0)px, Tag: 'dark-start'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[شروع حالت تیره: 21:15]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'dark-start')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:110)

INSTRUMENTATION_STATUS: stream=
Error in scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest):
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '21:15' (ignoreCase: false))
Semantics of the node:
Node #195 at (l=570.0, t=1195.0, r=1038.0, b=1300.0)px, Tag: 'dark-start'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[شروع حالت تیره: 21:15]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'dark-start')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:110)

INSTRUMENTATION_STATUS: test=scheduledThemeAndConfiguredTimesPersistAcrossRecreation
INSTRUMENTATION_STATUS_CODE: -2
INSTRUMENTATION_RESULT: stream=

Time: 14.751
There was 1 failure:
1) scheduledThemeAndConfiguredTimesPersistAcrossRecreation(com.example.iranplatereader.app.DemoNavigationTest)
java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '21:15' (ignoreCase: false))
Semantics of the node:
Node #195 at (l=570.0, t=1195.0, r=1038.0, b=1300.0)px, Tag: 'dark-start'
BackgroundColor = 'Color(0.0, 0.0, 0.0, 0.0, sRGB IEC61966-2.1)'
Focused = 'false'
Role = 'Button'
Shape = 'RoundedCornerShape(topStart = CornerSize(size = 50.0%), topEnd = CornerSize(size = 50.0%), bottomEnd = CornerSize(size = 50.0%), bottomStart = CornerSize(size = 50.0%))'
Text = '[شروع حالت تیره: 21:15]'
Actions = [ClearTextSubstitution, GetTextLayoutResult, OnClick, RequestFocus, SetTextSubstitution, ShowTextSubstitution]
MergeDescendants = 'true'
Has 7 siblings
Selector used: (TestTag = 'dark-start')

	at androidx.compose.ui.test.AssertionsKt.assert(Assertions.kt:348)
	at androidx.compose.ui.test.AssertionsKt.assert$default(Assertions.kt:338)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains(Assertions.kt:292)
	at androidx.compose.ui.test.AssertionsKt.assertTextContains$default(Assertions.kt:288)
	at com.example.iranplatereader.app.DemoNavigationTest.scheduledThemeAndConfiguredTimesPersistAcrossRecreation(DemoNavigationTest.kt:110)

FAILURES!!!
Tests run: 1,  Failures: 1


INSTRUMENTATION_CODE: -1

```
