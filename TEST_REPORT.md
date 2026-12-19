# Test report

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
- P4 gate verdict: **NO-GO**. The synthetic benchmark is not real Iranian-plate
  accuracy evidence. Real model/dataset/device gates remain blocked.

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
