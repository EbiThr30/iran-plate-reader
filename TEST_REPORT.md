# Test report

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
