# Test report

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
