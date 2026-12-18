# Agent handoff

## PROJECT HANDOFF
- **Project Name:** Iranian Plate Reader (Android)
- **Current Version:** 0.1.0 (P1 demo in progress; debug APK built)
- **Current Status:** Current phase 0 skeleton build and JVM checks passed; Android tests need a device. Stop for user approval before phase 1. Earlier P1 demo, P2 media preview and P3 dataset foundations are preserved but not accepted as complete; see the current phase plan in [ROADMAP.md](ROADMAP.md).
- **Architecture:** Kotlin/Compose app with planned `core/*` and `feature/*` boundaries. A ViewModel owns the initial video-import state; detector/tracker/OCR/fusion interfaces are planned. Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Completed Modules:** Gradle/CI/test/lint infrastructure. P1 demo, P2 picker/metadata, and P3 validation/splitting tooling exist but their phases remain incomplete. No real plate-reading workflow exists.
- **Pending Modules:** P1 device verification and all real processing modules; see [ROADMAP.md](ROADMAP.md).
- **Technical Decisions:** JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime Android 1.32.0, minSdk 29 draft, compile SDK API 37 minor 1 and targetSdk 37; applicationId temporary `com.example.iranplatereader`; encryption recommendation remains proposed. Approved tool/dependency versions were not changed.
- **Dependencies:** Compose UI/Material3, Activity Compose, Navigation Compose 2.10.2, Lifecycle ViewModel 2.11.0, CameraX 1.6.2, JUnit 4.13.2; AndroidX test runner, extension and Compose UI test dependencies were added for P1. ONNX Runtime is pinned but not integrated.
- **Known Issues:** lint has twelve warnings; AGP legacy-DSL/Kotlin compatibility deprecations remain. No Android emulator or device was available to run the instrumented tests or visually validate the UI. CI has not run on GitHub.
- **Tests Performed:** debug app and Android-test APKs built; fourteen JVM tests, eleven synthetic dataset-tool tests and local-agent script tests passed; lint passed. Instrumented tests were compiled, not executed. Exact commands/results are in [TEST_REPORT.md](TEST_REPORT.md).
- **Next Tasks:** run device/emulator tests, including phone-camera permission, rotation and lifecycle; add verified immutable source identity, durable checkpoints and live processing; collect and audit an authorized labeled dataset for P3. Do not bypass P4's GO/NO-GO gate. Clarify batch text schema before P10. Android is first, eventual Windows/Linux, offline-first; external cameras are deferred.
- **Files Created/Modified:** P1/P2 changes include `MainActivity.kt`, theme settings/storage, media metadata reader, font/license assets, JVM/instrumented tests and Gradle test dependencies. P3 adds dataset tooling and tests. See [CHANGELOG.md](CHANGELOG.md).
- **Acceptance Criteria (P1):** demo screens, theme and tests exist; UI navigation and actual Android preference persistence require device execution. P1 is not yet declared complete.

## Next-agent entry point

Start with [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md), then read
[docs/SPEC_v1.1.md](docs/SPEC_v1.1.md), [docs/SPEC_v1.2.md](docs/SPEC_v1.2.md), [PROJECT_STATUS.md](PROJECT_STATUS.md), and
the P1 checklist in [TASKS.md](TASKS.md). The user has supplied legacy-system
photos and video and requested its capabilities; review
[docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
P0 means only that the build and
documentation skeleton is ready; there is no working plate-reading workflow yet.
The user requested continued development. P1 may use mock data while the final
batch-export format remains unresolved.

Current unresolved decisions and risks:
- Target devices are undecided; `minSdk = 29` is a draft and `applicationId` is temporary.
- The ADR-0003 retention/encryption recommendation is not approved; decide before P9.
- Accuracy, latency, and peak-RAM targets are not set; baseline and agree before
  using them as acceptance thresholds.
- P4's model, data, license, and conversion evaluation is a mandatory GO/NO-GO gate.
- JVM tests cover theme logic/fake storage and metadata validation, not real
  Android persistence or extraction. Instrumented tests have not run; CI has
  not run on GitHub. Dataset tests use synthetic files only.

Before editing, inspect current repository status and files and preserve all
pre-existing changes. Add focused tests, run relevant build/test/lint tasks and
update status/report/handoff documents. Wait for explicit approval between the
current phases, without bypassing technical gates or unresolved user decisions.
