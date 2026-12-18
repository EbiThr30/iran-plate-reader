# Agent handoff

## PROJECT HANDOFF
- **Project Name:** Iranian Plate Reader (Android)
- **Current Version:** 0.0.0 (no build)
- **Current Status:** P0 step 0.4 in progress after client approval. Toolchain and CI setup are being verified.
- **Architecture:** Modular Kotlin/Compose app (`app`, `core/*`, `feature/*`); detector, tracker, OCR, fusion, UI behind interfaces. Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Completed Modules:** none (structure and docs only).
- **Pending Modules:** everything; see [ROADMAP.md](ROADMAP.md).
- **Files Created/Modified:** see CHANGELOG.md and the P0 report; folder tree per spec, 12 doc files + `docs/adr/PROPOSAL-0.3-versions.md`, `.env.example`, `.gitignore`.
- **Technical Decisions:** approved JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime Android 1.32.0, minSdk 29 draft, compile/target SDK 37; applicationId temporary `com.example.iranplatereader`; encryption recommendation remains proposed.
- **Dependencies:** Compose UI/Material3, Activity Compose, Navigation Compose 2.10.2, JUnit 4.13.2; ONNX Runtime pinned in the catalog but not integrated yet.
- **Known Issues:** platform-tools metadata requires the separate `android-sdk-preview-license`; local installation is being withheld unless it satisfies the approved Google-license constraint. Build/test/lint are not verified yet.
- **Tests Performed:** compatibility matrix checked against official Kotlin and Android docs; full build/test/lint pending.
- **Next Tasks:** finish approved SDK setup; generate Gradle wrapper 9.6.0; run assembleDebug, unit-test task, and lint; update final P0 report.
- **Acceptance Criteria (P0):** documented build command succeeds; tree matches spec v1.1.

Rules for the next agent: read [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) first; one phase per turn; check current file state before editing shared files.
