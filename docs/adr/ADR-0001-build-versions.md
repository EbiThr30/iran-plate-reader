# ADR-0001: Build toolchain and pinned versions

- **Status:** Accepted (2026-12-18)
- **Scope:** P0 build, app skeleton

## Context

The approved proposal initially specified AGP 9.5.3 with Kotlin Gradle Plugin (KGP) 2.4.21. JetBrains' official compatibility table lists KGP 2.4.20–2.4.21 as fully supporting Gradle 7.6.3–9.7.0 and AGP 8.5.2–9.3.1. AGP 9.5.3 is outside that supported range.

Android's AGP 9.3 release notes specify JDK 17, Gradle 9.5.0 minimum/default, SDK Build Tools 36.0.0 minimum/default, and maximum API level 37. Kotlin 2.4.21 supports Gradle 9.6.0.

## Decision

Use the following pinned versions:

| Component | Version / value |
|---|---|
| JDK | Temurin 17 |
| Gradle wrapper | 9.6.0 |
| Android Gradle Plugin | 9.3.1 |
| Kotlin Gradle Plugin | 2.4.21 |
| Compose compiler plugin | 2.4.21 (same as Kotlin) |
| Compose BOM | 2026.12.00 |
| Android ONNX Runtime | 1.32.0 |
| compileSdk / targetSdk | API 37 minor 1 / 37 |
| Build Tools | 36.0.0 |
| minSdk | 29 (draft; revisit using real-device evidence in P11) |
| applicationId | `com.example.iranplatereader` (temporary; replace before P12) |

Keep the requested versions unchanged unless a build failure is reported and the client approves a version change. An actual Gradle build is the integration check for Gradle 9.6.0 + AGP 9.3.1 + KGP 2.4.21.
Set both Java source/target compatibility and Kotlin bytecode target to JVM 17, matching the approved JDK.

AGP 9 enables built-in Kotlin and its new DSL by default. This project disables built-in Kotlin to keep the approved KGP 2.4.21 compiler version pinned, and temporarily opts out of the new DSL because KGP 2.4.21 cannot apply against that DSL. AGP's exact diagnostic recommends `android.newDsl=false` as the temporary bypass. Revisit this migration before AGP 10, where disabling built-in Kotlin is no longer supported.

## Consequences

- Kotlin plugin compatibility is within the official full-support range.
- API 37 and Build Tools 36.0.0 are within AGP 9.3's documented maximum/default values.
- The target-device list and performance targets remain undecided.
- `applicationId` must be replaced before P12. A changed ID affects installed-app identity and upgrade/signing continuity, manifest/package references and any later integrations; it does not require renaming the repository. Keep source namespace/package separate if a stable source package is desired.
- The version matrix is not considered verified until `:app:assembleDebug`, unit tests and lint run successfully.

## Verification finding and resolution

The first integration run resolved Compose 1.13.1 from the approved Compose BOM
2026.12.00. Its AAR metadata requires `minCompileSdk=37` and
`minCompileMinorSdk=1`; the app currently compiles against API 37.0. Consequently
`:app:assembleDebug`, `:app:testDebugUnitTest`, and `:app:lintDebug` all stop at
`:app:checkDebugAarMetadata`. No dependency or SDK version was changed.

AGP 9.3 documents a `minorApiLevel` setting for compile SDK. To preserve the
approved BOM and target SDK, the implementation uses API 37 minor 1 while keeping
`targetSdk=37`, and installs platform `android-37.1` (67,500,655 bytes, standard
`android-sdk-license`). No approved tool or dependency version changed. This
configuration passed the debug build and lint; the unit-test task passed with
NO-SOURCE. The decision follows the least-disruptive documented path; P1 remains
subject to client approval. See [TEST_REPORT.md](../../TEST_REPORT.md).

## Sources

- [Android Gradle Plugin 9.3 release notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes)
- [AGP 9.3 CompileSdkSpec](https://developer.android.com/reference/tools/gradle-api/9.3/com/android/build/api/dsl/CompileSdkSpec)
- [Kotlin Gradle project compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html)
- [Compose compiler Gradle plugin setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)
- [AGP built-in Kotlin migration guide](https://developer.android.com/build/migrate-to-built-in-kotlin)
