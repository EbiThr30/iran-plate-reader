# Project status

- Project: Iranian Plate Reader (Android)
- Version: 0.1.0 (P0 skeleton)
- Spec basis: v1.0 + v1.1 overrides
- Current phase: **P0 complete**; P1 is not started and awaits approval
- Approved versions: Temurin JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime 1.32.0, compileSdk API 37 minor 1 / targetSdk 37, minSdk 29 draft
- Target devices: undecided
- applicationId: temporary `com.example.iranplatereader` (must change before P12)
- Data policy: ADR-0003 proposed; encryption choice awaits client approval
- Placeholders still undecided: accuracy targets, latency, peak RAM
- Compile API is 37 minor 1 to satisfy Compose 1.13.1; targetSdk remains 37 and the approved tool/dependency versions are unchanged. `assembleDebug` and `lintDebug` pass; `testDebugUnitTest` passes with NO-SOURCE. See [TEST_REPORT.md](TEST_REPORT.md). No P1 work has started.

## What this status means

The project is at the **foundation stage**, not an MVP: P0 is the only completed
phase (1 of 13); the app is an empty Compose shell and no end-user workflow is
implemented. P1, the Persian RTL UI with demo data, is next and awaits client
approval under the phase-gate rule. A phase count is not a completion percentage:
the later model, persistence, export, and real-device QA phases carry substantially
more product work.

## Remaining work and gates

- **Next:** approve and start P1; implement UI/navigation, Vazirmatn with recorded
  license, configurable themes, demo repositories, and navigation/theme tests.
- **Then:** P2 video import/decoding; P3 permissioned data and split/validation
  tooling; P4 model/license/conversion evaluation and its mandatory GO/NO-GO gate.
- **After P4 GO:** P5–P10 detection/tracking, plate OCR, temporal fusion, Room and
  human review, then export. P4 NO-GO requires a documented fallback decision.
- **Release work:** P11 optimization and QA on at least two real devices; P12
  release candidate and privacy/license/user/developer documentation.

Before the affected later phases, resolve target devices and final minSdk, approve
the data-retention/encryption proposal before P9, agree performance/accuracy
targets after measurement, and replace the temporary applicationId before P12.
See [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) for the next-agent
reading order, local build setup, verification commands, and engineering rules.
