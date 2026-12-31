# Tasks

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This file preserves the pre-activation
> task ledger. See `LICENSE_DECISION.md`, `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

## Current interpretation — 2026-12-20

The checklists below contain historical phase and scope claims; they are not an
acceptance report. See [PROJECT_STATUS.md](PROJECT_STATUS.md) and
[docs/TRACEABILITY.md](docs/TRACEABILITY.md) for current evidence. The latest
request requires live camera and manual violation/batch operations in v1; see
[docs/SCOPE_REGISTER.md](docs/SCOPE_REGISTER.md).

Current critical work: rerun instrumented tests and resolve conflicting prior
results; complete the synthetic demo workflow; obtain permissioned data and
cleared model weights; evaluate and integrate detection, tracking and OCR after
the P4 gate; connect persistent review/evidence and export; verify privacy,
performance and end-to-end behavior on real devices.

## Wave 1 progress — 2026-12-19

- [x] A0 — domain recognition contracts and deterministic fakes
- [x] P1 — bounded worker foundation
- [x] P2 — independent reviewer foundation
- [x] P3 — persisted human approval workflow
- [x] A1 — Room review fields and repository adapters
- [x] A2 — review ViewModel and independent record editing
- [x] A3 — batch selection, filters and counts
- [x] A4 — ZIP, CSV, JSON, evidence and session metadata foundation
- [x] R1 — P4 model gate recorded as not activated before owner risk acceptance (2026-12-31)

## Wave 2 progress — 2026-12-19

- [x] I1 — platform worker/reviewer/approval persisted demo
- [x] I2 — Android review/edit/export integration test
- [x] I3 — device test plan
- [x] P5' — pre-activation demo recognizer remained explicitly labeled; owner activation later enabled a user-installed model for personal/non-commercial use

The P0–P12 names below match the historical plan in [ROADMAP.md](ROADMAP.md);
they do not supersede the current scope.

## P0 — Repo structure + docs + build  (COMPLETE)
- [x] 0.1 Inspect repo and environment
- [x] 0.2 Create folder tree and doc stubs (no dependencies)
- [x] 0.3 Version proposal approved; AGP changed from 9.5.3 to 9.3.1 based on official Kotlin compatibility matrix
- [x] 0.4 Gradle Kotlin DSL, version catalog, Compose, navigation, lint, unit-test infra, pinned versions, CI, ADRs, empty app build/test/lint — debug build and lint pass; unit-test task passes with NO-SOURCE. Compile API is 37 minor 1; targetSdk remains 37.

## P1 — Persian RTL UI (mock data) (PARTIAL; ACCEPTANCE PENDING)
- [x] Compose + Vazirmatn (license in NOTICE)
- [x] Screens: Dashboard, Video Import, Processing, Results, Vehicle Detail, Reports/Export, History, Model Manager, Settings and About
- [x] Themes implemented: System / Light / Dark / Scheduled (user-configurable times, no default hours); Android persistence verification pending
- [x] Mock repository and sample content marked as demo data
- [ ] Tests: navigation, theme persistence and form state across theme changes — instrumented tests written, device execution pending
- [x] Demo source selection and officer review / batch-code workflow, clearly mock

## P2 — Video import + decoder (IN PROGRESS)
- [ ] SAF / Photo Picker, metadata — picker and metadata reader added; persistent URI grant lifecycle, source fingerprints and device tests remain
- [ ] MediaExtractor/MediaCodec streaming decode, PTS preserved — initial decoder and UI wired; Android execution remains
- [ ] Cancel, pause/resume checkpoints, unsupported-codec errors — initial in-memory controls added; device verification, source identity and durable checkpoints remain
- [ ] Frame preview and progress — sampled preview and frame/PTS progress added; Android color, rotation, performance and long-video verification remain
- [ ] Tests: metadata, PTS monotonicity, corrupt file, 1-minute long video, rotation metadata, VFR — regression tests added and compiled; device execution remains
- [ ] Live phone-camera capture — opt-in CameraX preview and frame timestamps added; live processing and permission/lifecycle/resource tests on devices remain

## P3 — Data collection & labeling (TOOLING IN PROGRESS)
- [x] labeling_guide.md, dataset_manifest.csv schema
- [x] Validation + split-by-video tool with synthetic tests
- [ ] Permissioned labeled set and audited stats per condition

## P4 — Model evaluation + license audit + conversion feasibility  (gate record)
- [x] 4.1 License audit (candidate screening documented; owner risk acceptance signed 2026-12-31 for personal/non-commercial use; upstream rights NOT VERIFIED)
- [x] 4.2 Detector / OCR / end-to-end evaluation — NOT MEASURED; no real model/dataset/phone results
- [ ] 4.3 ONNX/TFLite conversion check (strings + logits, documented tolerance)
- [ ] 4.4 Wider-scope gate decision — not authorized for public/commercial distribution; personal scope is owner-enabled

## P5 — Vehicle detection + tracking
- [ ] After P4 GO, add replaceable detector/tracker and independent tracks with source PTS
- [ ] Measure ID switches and fragmentation; run multi-vehicle and occlusion tests
## P6 — Plate detector integration
- [ ] Integrate only numerically validated plate detector; implement preprocessing, NMS and ROI/full-frame association with ambiguity review
- [ ] Test coordinate mapping and golden images; benchmark CPU fallback on devices
## P7 — Persian OCR + plate-type parser
- [ ] Integrate validated recognizer; preserve raw output and N-best readings
- [ ] Implement separate passenger/motorcycle/other grammars and normalization without coercing invalid results; test and benchmark
## P8 — Temporal fusion + best frame
- [ ] Fuse per-track observations, detect conflicts and select distinct best vehicle/plate evidence
- [ ] Test repeated/contradictory observations and distinct vehicles with identical OCR
## P9 — Database (Room) + review UI
- [ ] Approve and apply retention/encryption ADR; initial entities, DAOs and 1→2 migration exist; production integration, deletion and recovery remain
- [ ] Officer decisions and batch violation codes, evidence and edit audit trail
- [ ] Run migration, repository, review and process-death tests
## P10 — Export / reports
- [x] Implement dependency-free CSV/XLSX and selected-image export foundations in `core:export`, including Persian-safe UTF-8 output and source timestamps; Android adapters remain
- [ ] Agree text syntax and filenames; implement and validate manual ZIP save/share with text and images
- [ ] Test round trips, empty/ambiguous results, record-image association and partial failures
## P11 — Android optimization + QA on real devices
- [ ] Measure speed, RAM, battery/thermal behavior, app size and crash rate on at least two real devices
- [ ] Test offline use, low storage, backgrounding, process death, rotation and interrupted export
## P12 — Release candidate
- [ ] Complete end-to-end acceptance, privacy/user/developer documentation, notices and model cards
- [ ] Replace temporary applicationId; document signing, review package contents and release checklist

Each checklist remains subject to its technical prerequisites and acceptance tests.

The A–E foundation wave added core contracts and evaluation tooling without
completing P2, P4, P9 or P10. P0 is complete; P1 implementation awaits device
verification; P2/P3 foundations remain incomplete.
The user requested continued development. Agreed changes are in
[docs/SPEC_v1.2.md](docs/SPEC_v1.2.md); the batch export contract and other
open questions are tracked in [docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
