# Project status

- Project: Iranian Plate Reader (Android)
- Version: 0.1.0 (P1 demo and P2/P3 foundations in progress)
- Spec basis: v1.0 + v1.1 + v1.2 overrides
- Current phase: **P0 complete**; P1 in progress; independent P2/P3 work started
- Approved versions: Temurin JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime 1.32.0, compileSdk API 37 minor 1 / targetSdk 37, minSdk 29 draft
- Target devices: undecided
- applicationId: temporary `com.example.iranplatereader` (must change before P12)
- Data policy: ADR-0003 proposed; encryption choice awaits client approval
- Placeholders still undecided: accuracy targets, latency, peak RAM
- Compile API is 37 minor 1 to satisfy Compose 1.13.1; targetSdk remains 37. The app has a Persian RTL demo, video picker and initial frame-counting, preview and pause/resume controls. An opt-in phone-camera preview and frame timestamps have been added. Neither path has been executed on Android; no recognition exists. P3 has validation/splitting tools but no authorized labeled dataset. See [TEST_REPORT.md](TEST_REPORT.md).

## What this status means

The project is at the **foundation stage**, not an MVP: P0 is the only completed
phase (1 of 13); P1 has a demo UI, and initial file metadata and dataset tools
exist, but no real plate-processing workflow is implemented. Navigation,
Android preference persistence and video metadata reading require device tests.
A phase count is not a completion percentage:
the later model, persistence, export, and real-device QA phases carry substantially
more product work.

## Remaining work and gates

- **Next:** execute P1/P2 instrumented tests and real-device camera checks;
  complete verified source identity, durable resume, and live-camera integration.
- **P3:** complete a permissioned labeled set and audited split/condition
  statistics; tooling and synthetic tests alone do not satisfy acceptance.
- **P4:** evaluate models, licensing and conversions on that set; the GO/NO-GO
  gate is mandatory before model integration.
- **After P4 GO:** P5–P10 detection/tracking, plate OCR, temporal fusion, Room and
  human review, then export. P4 NO-GO requires a documented fallback decision.
- **Release work:** P11 optimization and QA on at least two real devices; P12
  release candidate and privacy/license/user/developer documentation.

Before the affected later phases, resolve target devices and final minSdk, approve
the data-retention/encryption proposal before P9, agree performance/accuracy
targets after measurement, and replace the temporary applicationId before P12.
See [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) for the next-agent
reading order, local build setup, verification commands, and engineering rules.

## Legacy system references — scope updated

The user requested the capabilities shown in legacy-system photos and video:
Android first, later PC (Windows and/or Linux), offline-first, with video-file
input and live phone-camera capture. External multi-camera RTSP is deferred.
The officer decides violations and assigns codes in batches. The requested
output is a manually saved/shared ZIP of text and images; the exact text schema
is unresolved. Agreed changes are recorded in [docs/SPEC_v1.2.md](docs/SPEC_v1.2.md).
See [docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
