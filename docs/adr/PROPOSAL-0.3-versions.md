# P0.3 proposal — versions, minSdk, devices, runtime

Status: **approved 2026-12-18**, with AGP changed from 9.5.3 to 9.3.1 after checking the official Kotlin compatibility matrix. Step 0.4 verifies the matrix with an actual command-line build. The target-device list remains undecided. This file records the proposal and approval; binding decisions are in [ADR-0001](ADR-0001-build-versions.md).

## 1. Tool versions

| Item | Proposed | Latest seen | Reason / caveat |
|---|---|---|---|
| JDK (build) | 17 (Temurin) | — | AGP 9.3 requires JDK 17. Existing JDK 11 and JRE 8 are left untouched. |
| Gradle | 9.6.0 | 9.6.0 | AGP 9.3 requires at least Gradle 9.5.0; Kotlin 2.4.21 fully supports Gradle through 9.7.0. |
| Android Gradle Plugin | 9.3.1 | 9.3.1 | Changed from approved 9.5.3 because Kotlin 2.4.21 officially supports AGP only through 9.3.1. AGP 9.3 supports API level 37. |
| SDK Build Tools | 36.0.0 | 36.0.0 | AGP 9.3's documented minimum/default. |
| compileSdk / targetSdk | API 37 minor 1 / 37 | API 37 is AGP 9.3's maximum; minor API level 1 is supported by its compile SDK DSL | Compose 1.13.1 metadata requires `minCompileSdk=37` and `minCompileMinorSdk=1`. Target SDK remains 37. Play Store target-API requirements are re-checked in P12. |
| Kotlin | 2.4.21 | 2.5.0 (Dec 2026) | Approved. Official KGP compatibility: Gradle 7.6.3–9.7.0, AGP 8.5.2–9.3.1. Compose compiler plugin uses the same Kotlin version. |
| Compose | BOM 2026.12.00 | 2026.12.00 | Latest BOM; individual library versions come from the BOM. |
| ONNX Runtime (Android) | `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` | 1.32.0 (2026-11-13) | One runtime for Python evaluation (P4) and the app gives the easiest numeric-parity check (P4.3). Alternative 1.31.1 if 1.32.0 shows a regression. Package-size/ABI split to be measured in P11. |
| TFLite/LiteRT (alternative) | `com.google.ai.edge.litert:litert:2.4.2` | 2.4.2 | Only if P4.3 shows ONNX conversion or latency problems. |

Local installs: Temurin JDK 17, Android command-line tools, Android platforms 37.0 and 37.1, Build Tools 36.0.0 and Platform Tools 37.0.3. Platform 37.1 was added to meet Compose 1.13.1's minimum compile minor API; it is API 37 and does not change `targetSdk=37`. Only the standard `android-sdk-license` was accepted; no preview-license file exists. Gradle itself comes from the pinned project wrapper. Environment variables are set only in the build process: `JAVA_HOME=C:\Users\EbiThr\tools\temurin-17\PFiles64\Eclipse Adoptium\jdk-17.0.21.10002-hotspot` and `ANDROID_HOME=C:\Users\EbiThr\tools\android-sdk`; user/system environment values remain unchanged. See [ADR-0001](ADR-0001-build-versions.md).

P0 build verification is complete: debug build and lint pass, and the unit-test
task passes with NO-SOURCE. Details are in [TEST_REPORT.md](../../TEST_REPORT.md).

## 2. minSdk (placeholder — proposal)

Approved as a **draft: minSdk 29 (Android 10)**. Revisit with real-device data in P11.

## 3. Target devices (placeholder — proposal)

Target devices are **not decided**. P11 requires QA on at least two real Android devices; exact models, RAM and SoC remain placeholders.

## 4. Runtime choice

Approved for the initial architecture: **ONNX Runtime** as the primary runtime, with detector/vehicle/OCR behind interfaces so TFLite/LiteRT stays swappable. Final runtime choice remains after P4.3 conversion testing and device benchmarks.
- For: single model format across Python evaluation and the app; CRNN/CTC and YOLO-style detectors export routinely to ONNX; numeric parity check in P4.3 is straightforward.
- Against / risk: hardware-delegate coverage (NNAPI/GPU) varies per device; TFLite may be faster on some SoCs. Final decision after P4.3 and device benchmarks (P6, P11).

## 5. Not proposed (stay undecided until baseline with the client)

Accuracy targets (exact-plate, character), per-frame latency, peak RAM. These are never chosen by the agent.

## 6. Resolved P0 choices

- `applicationId`: temporary `com.example.iranplatereader`; change before P12. It is an application/package identifier, not a filesystem rename: changing it affects the Android namespace/application ID, manifest references, generated `R`/`BuildConfig` imports, installed-app identity, signing/update continuity, and any deep links or integrations. Keeping namespace and applicationId separate can reduce source-package churn, but the ID change still means a different installed app.
- Git: initialized on `main`; first docs/structure commit exists. No remote or push.
- CI: GitHub Actions workflow is added; it runs after publishing the repo to GitHub.
- Data retention and encryption: see proposed [ADR-0003](ADR-0003-data-retention-and-encryption.md); encryption decision awaits client approval.
- Runtime and module boundaries: see [ADR-0002](ADR-0002-runtime-and-module-boundaries.md); final model runtime choice follows P4.3 and device benchmarks.
