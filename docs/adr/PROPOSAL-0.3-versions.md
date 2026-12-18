# PROPOSAL 0.3 — versions, minSdk, devices, runtime (NOT APPLIED — awaiting client approval)

Status: **proposed**. Nothing here has been applied to the repo; no build files exist yet. Data gathered 2026-12-16 from Google Maven, Maven Central and developer.android.com. Compatibility between the proposed versions has **not** been verified by a build (no JDK 17 / Gradle / Android SDK on this machine); it will be verified in step 0.4 and any mismatch reported.

## 1. Tool versions

| Item | Proposed | Latest seen | Reason / caveat |
|---|---|---|---|
| JDK (build) | 17 (Temurin) | — | AGP 9.5 minimum and default is JDK 17. Machine currently has JDK 11 (javac) and JRE 8 (default `java`); neither works. |
| Gradle | 9.6.0 | 9.6.0 | AGP 9.5 minimum and default is Gradle 9.6.0. |
| Android Gradle Plugin | 9.5.3 | 9.5.3 | Latest patch of 9.5; 9.5.2 fixed an AGP 9.5.0-alpha09 Compose-preview configuration failure. Max API level supported: 37. |
| SDK Build Tools | 36.0.0 | — | AGP 9.5 minimum/default. |
| compileSdk / targetSdk | 37 / 37 | API 37 is AGP 9.5's maximum | Play Store target-API requirements are to be re-checked in P12. |
| Kotlin | 2.4.21 | 2.5.0 (Dec 2026) | Proposed conservative: latest patch of the previous minor. 2.5.0 is about two weeks old; fallback upgrade path if 0.4 shows no issue. Compose compiler plugin version follows Kotlin. |
| Compose | BOM 2026.12.00 | 2026.12.00 | Latest BOM; individual library versions come from the BOM. |
| ONNX Runtime (Android) | `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` | 1.32.0 (2026-11-13) | One runtime for Python evaluation (P4) and the app gives the easiest numeric-parity check (P4.3). Alternative 1.31.1 if 1.32.0 shows a regression. Package-size/ABI split to be measured in P11. |
| TFLite/LiteRT (alternative) | `com.google.ai.edge.litert:litert:2.4.2` | 2.4.2 | Only if P4.3 shows ONNX conversion or latency problems. |

Prerequisites to install on this machine (need approval): JDK 17, Android SDK command-line tools + platform 37 + build-tools 36.0.0 (or Android Studio), `ANDROID_HOME`, `JAVA_HOME`. Gradle itself comes from the wrapper.

## 2. minSdk (placeholder — proposal)

Proposed **minSdk 29 (Android 10)**: scoped storage by default, mature MediaCodec/Photo Picker behavior, and devices able to run two detectors + OCR on-device. Alternative: **minSdk 26** (wider reach, more legacy storage/decoder behavior to test). Compose and ONNX Runtime both support much lower levels, so this is a product choice, not a technical limit.

## 3. Target devices (placeholder — proposal)

QA on **at least two real devices** (spec P11): one mid-range and one flagship-class Android phone, both Android 10+. Exact models, RAM and SoC are for the client to name; none are assumed here.

## 4. Runtime choice

Proposed: **ONNX Runtime** as the primary runtime, with detector/vehicle/OCR behind interfaces so TFLite/LiteRT stays swappable.
- For: single model format across Python evaluation and the app; CRNN/CTC and YOLO-style detectors export routinely to ONNX; numeric parity check in P4.3 is straightforward.
- Against / risk: hardware-delegate coverage (NNAPI/GPU) varies per device; TFLite may be faster on some SoCs. Final decision after P4.3 and device benchmarks (P6, P11).

## 5. Not proposed (stay undecided until baseline with the client)

Accuracy targets (exact-plate, character), per-frame latency, peak RAM. These are never chosen by the agent.

## 6. Decisions needed from the client for step 0.4 ADRs

1. Retention period for derived files (crops, thumbnails) and project data. Derived files are deleted with the project (fixed by spec); the retention period is open.
2. Encryption of Room database and files: decided in an ADR, not "if needed". The agent can give options (SQLCipher vs file-level encryption via Android Keystore vs platform-only protection) with trade-offs once the client states the threat model.
3. `applicationId` / package name (also needed before creating the `app/src/main/java/...` package tree).
4. Whether the repository should be `git init`-ed and where CI runs (GitHub Actions assumed).

## 7. Approval requested

Reply with: approve as-is, or list changes (e.g., Kotlin 2.5.0, minSdk 26, ORT 1.31.1), plus answers to section 6. After approval, step 0.4 starts with installing JDK 17 and the Android SDK, only with your OK.
