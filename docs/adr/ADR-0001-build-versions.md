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
| compileSdk / targetSdk | 37 / 37 |
| Build Tools | 36.0.0 |
| minSdk | 29 (draft; revisit using real-device evidence in P11) |
| applicationId | `com.example.iranplatereader` (temporary; replace before P12) |

Keep the requested versions unchanged unless a build failure is reported and the client approves a version change. An actual Gradle build is the integration check for Gradle 9.6.0 + AGP 9.3.1 + KGP 2.4.21.

AGP 9 enables built-in Kotlin. This project will explicitly disable AGP built-in Kotlin while applying the approved KGP 2.4.21, so that the compiler version stays pinned and the documented KGP/AGP matrix applies. This is a temporary migration setting; revisit before AGP 10, where disabling built-in Kotlin is no longer supported.

## Consequences

- Kotlin plugin compatibility is within the official full-support range.
- API 37 and Build Tools 36.0.0 are within AGP 9.3's documented maximum/default values.
- The target-device list and performance targets remain undecided.
- `applicationId` must be replaced before P12. A changed ID affects installed-app identity and upgrade/signing continuity, manifest/package references and any later integrations; it does not require renaming the repository. Keep source namespace/package separate if a stable source package is desired.
- The version matrix is not considered verified until `:app:assembleDebug`, unit tests and lint run successfully.

## Sources

- [Android Gradle Plugin 9.3 release notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes)
- [Kotlin Gradle project compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html)
- [Compose compiler Gradle plugin setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)
- [AGP built-in Kotlin migration guide](https://developer.android.com/build/migrate-to-built-in-kotlin)
