# Agent handoff

## PROJECT HANDOFF
- **Project Name:** Iranian Plate Reader (Android)
- **Current Version:** 0.0.0 (no build)
- **Current Status:** P0 steps 0.1–0.3 complete. Waiting for client approval of `docs/adr/PROPOSAL-0.3-versions.md` before step 0.4.
- **Architecture:** Modular Kotlin/Compose app (`app`, `core/*`, `feature/*`); detector, tracker, OCR, fusion, UI behind interfaces. Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Completed Modules:** none (structure and docs only).
- **Pending Modules:** everything; see [ROADMAP.md](ROADMAP.md).
- **Files Created/Modified:** see CHANGELOG.md and the P0 report; folder tree per spec, 12 doc files + `docs/adr/PROPOSAL-0.3-versions.md`, `.env.example`, `.gitignore`.
- **Technical Decisions:** none approved yet. Proposed: JDK 17, Gradle 9.6.0, AGP 9.5.3, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime Android 1.32.0, minSdk 29, compile/target SDK 37.
- **Dependencies:** none added.
- **Known Issues:** no JDK 17+, Gradle or Android SDK on the dev machine; no Android build possible yet. Not a git repository.
- **Tests Performed:** none (nothing to test yet).
- **Next Tasks:** 1) client approves/changes versions and answers section 6 of the proposal; 2) install JDK 17 + Android SDK (with approval); 3) step 0.4: Gradle Kotlin DSL, Compose, navigation, lint, unit-test infra, CI, ADRs, build empty app.
- **Acceptance Criteria (P0):** documented build command succeeds; tree matches spec v1.1.

Rules for the next agent: read [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) first; one phase per turn; check current file state before editing shared files.
