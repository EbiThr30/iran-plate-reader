# Agent handoff

## PROJECT HANDOFF
- **Project Name:** Iranian Plate Reader (Android)
- **Current Version:** 0.1.0 (P0 skeleton; debug APK build verified)
- **Current Status:** P0 step 0.4 complete. P1 has not started; wait for client approval before beginning it.
- **Architecture:** Modular Kotlin/Compose app (`app`, `core/*`, `feature/*`); detector, tracker, OCR, fusion, UI behind interfaces. Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Completed Modules:** empty Compose app shell, Gradle/CI/test/lint infrastructure; no product features yet.
- **Pending Modules:** everything; see [ROADMAP.md](ROADMAP.md).
- **Technical Decisions:** JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime Android 1.32.0, minSdk 29 draft, compile SDK API 37 minor 1 and targetSdk 37; applicationId temporary `com.example.iranplatereader`; encryption recommendation remains proposed. Approved tool/dependency versions were not changed.
- **Dependencies:** Compose UI/Material3, Activity Compose, Navigation Compose 2.10.2, JUnit 4.13.2; ONNX Runtime pinned in the catalog but not integrated yet.
- **Known Issues:** lint passes with six warnings (four version suggestions, deprecated backup attribute, missing icon). AGP legacy-DSL/Kotlin compatibility deprecation warnings remain. Unit-test source set is empty. CI has not run because the repository is not on GitHub. No preview license was accepted.
- **Tests Performed:** `:app:assembleDebug` passed and produced a 33,841,148-byte APK; `:app:testDebugUnitTest` passed with NO-SOURCE; `:app:lintDebug` passed with six warnings. Exact commands/results are in [TEST_REPORT.md](TEST_REPORT.md).
- **Next Tasks:** await approval before P1; no feature phase has started. When approved, begin P1 Persian RTL UI with mock data. GitHub Actions CI will run after the repository is published to GitHub.
- **Files Created/Modified:** added Gradle wrapper/build scripts/catalog, CI workflow, empty Compose app and package skeleton, ADRs and phase documentation; updated app compile SDK to API 37 minor 1 and refreshed status/test/handoff docs. See [CHANGELOG.md](CHANGELOG.md) and [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md) for the project inventory. No files were deleted.
- **Acceptance Criteria (P0):** debug APK build succeeds; unit-test and lint tasks run with honest results; Gradle/Compose/CI skeleton and package tree are present. All met; unit-test task has no test sources yet and lint has six warnings.

## Next-agent entry point

Start with [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md), then read
[docs/SPEC_v1.1.md](docs/SPEC_v1.1.md), [PROJECT_STATUS.md](PROJECT_STATUS.md), and
the P1 checklist in [TASKS.md](TASKS.md). P0 means only that the build and
documentation skeleton is ready; there is no working plate-reading workflow yet.
The next action is client approval to begin P1, not P2 or model integration.

Current unresolved decisions and risks:
- Target devices are undecided; `minSdk = 29` is a draft and `applicationId` is temporary.
- The ADR-0003 retention/encryption recommendation is not approved; decide before P9.
- Accuracy, latency, and peak-RAM targets are not set; baseline and agree before
  using them as acceptance thresholds.
- P4's model, data, license, and conversion evaluation is a mandatory GO/NO-GO gate.
- Unit tests have no source yet; the latest passing task is NO-SOURCE, not behavioral
  coverage. CI has not run on GitHub.

Before editing, inspect current repository status and files and preserve all
pre-existing changes. Work on one approved phase, add focused tests, run the
relevant build/test/lint tasks, update the status/report/handoff documents, and
stop at the phase gate for client approval. See the development guide for exact
local setup and the complete engineering guardrails.
