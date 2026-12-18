# Tasks

Phase names and numbers match [ROADMAP.md](ROADMAP.md); requirements are
[v1.1](docs/SPEC_v1.1.md) with [v1.2 overrides](docs/SPEC_v1.2.md).

## P0 — Repo structure + docs + build  (COMPLETE)
- [x] 0.1 Inspect repo and environment
- [x] 0.2 Create folder tree and doc stubs (no dependencies)
- [x] 0.3 Version proposal approved; AGP changed from 9.5.3 to 9.3.1 based on official Kotlin compatibility matrix
- [x] 0.4 Gradle Kotlin DSL, version catalog, Compose, navigation, lint, unit-test infra, pinned versions, CI, ADRs, empty app build/test/lint — debug build and lint pass; unit-test task passes with NO-SOURCE. Compile API is 37 minor 1; targetSdk remains 37.

## P1 — Persian RTL UI (mock data) (IN PROGRESS)
- [x] Compose + Vazirmatn (license in NOTICE)
- [ ] Screens: Dashboard, Video Import, Processing, Results, Vehicle Detail, Reports/Export, History, Settings (minimal model-info), About
- [ ] Themes: System / Light / Dark / Scheduled (user-configurable times, no default hours)
- [ ] Mock repositories marked as demo data
- [ ] Tests: navigation, theme persistence
- [ ] Demo source selection and officer review / batch-code workflow, clearly mock

## P2 — Video import + decoder (IN PROGRESS)
- [ ] SAF / Photo Picker, metadata — picker and metadata reader added; device tests, lasting access and complete workflow remain
- [ ] MediaExtractor/MediaCodec streaming decode, PTS preserved — initial decoder and UI wired; Android execution remains
- [ ] Cancel, pause/resume checkpoints, unsupported-codec errors — initial in-memory controls added; device verification, source identity and durable checkpoints remain
- [ ] Frame preview and progress — sampled preview and frame/PTS progress added; Android color, rotation, performance and long-video verification remain
- [ ] Tests: metadata, PTS monotonicity, corrupt file, long video, rotation metadata, VFR
- [ ] Live phone-camera capture — opt-in CameraX preview and frame timestamps added; live processing and permission/lifecycle/resource tests on devices remain

## P3 — Data collection & labeling (TOOLING IN PROGRESS)
- [x] labeling_guide.md, dataset_manifest.csv schema
- [x] Validation + split-by-video tool with synthetic tests
- [ ] Permissioned labeled set and audited stats per condition

## P4 — Model evaluation + license audit + conversion feasibility  (GO/NO-GO gate)
- [ ] 4.1 License audit (code, weights, datasets, fonts)
- [ ] 4.2 Detector / OCR / end-to-end evaluation
- [ ] 4.3 ONNX/TFLite conversion check (strings + logits, documented tolerance)
- [ ] 4.4 GO/NO-GO recommendation (+ fallback plan if needed)

## P5 — Vehicle detection + tracking
## P6 — Plate detector integration
## P7 — Persian OCR + plate-type parser
## P8 — Temporal fusion + best frame
## P9 — Database (Room) + review UI
- [ ] Officer decisions and batch violation codes, evidence and edit audit trail
## P10 — Export / reports
- [ ] Agree text syntax and filenames; implement and validate manual ZIP save/share with text and images
## P11 — Android optimization + QA on real devices
## P12 — Release candidate

(Detailed checklists for P5–P12 are filled in when each phase starts.)

P0 is complete; P1 is in progress and independent P2/P3 foundations have started.
The user requested continued development. Agreed changes are in
[docs/SPEC_v1.2.md](docs/SPEC_v1.2.md); the batch export contract and other
open questions are tracked in [docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
