# Tasks

Phase names and numbers match [ROADMAP.md](ROADMAP.md) and [docs/SPEC_v1.1.md](docs/SPEC_v1.1.md) exactly.

## P0 — Repo structure + docs + build  (IN PROGRESS)
- [x] 0.1 Inspect repo and environment
- [x] 0.2 Create folder tree and doc stubs (no dependencies)
- [x] 0.3 Version proposal approved; AGP changed from 9.5.3 to 9.3.1 based on official Kotlin compatibility matrix
- [x] 0.4 Gradle Kotlin DSL, version catalog, Compose, navigation, lint, unit-test infra, pinned versions, CI, ADRs, empty app build/test/lint — debug build and lint pass; unit-test task passes with NO-SOURCE. Compile API is 37 minor 1; targetSdk remains 37.

## P1 — Persian RTL UI (mock data)
- [ ] Compose + Vazirmatn (license in NOTICE)
- [ ] Screens: Dashboard, Video Import, Processing, Results, Vehicle Detail, Reports/Export, History, Settings (minimal model-info), About
- [ ] Themes: System / Light / Dark / Scheduled (user-configurable times, no default hours)
- [ ] Mock repositories marked as demo data
- [ ] Tests: navigation, theme persistence

## P2 — Video import + decoder
- [ ] SAF / Photo Picker, metadata
- [ ] MediaExtractor/MediaCodec streaming decode, PTS preserved
- [ ] Cancel, pause/resume checkpoints, unsupported-codec errors
- [ ] Tests: metadata, PTS monotonicity, corrupt file, long video, rotation metadata, VFR

## P3 — Data collection & labeling
- [ ] labeling_guide.md, dataset_manifest.csv schema
- [ ] Validation + split-by-video scripts
- [ ] Stats per condition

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
## P10 — Export / reports
## P11 — Android optimization + QA on real devices
## P12 — Release candidate

(Detailed checklists for P5–P12 are filled in when each phase starts.)

P0 is complete. P1 has not started and awaits approval to proceed.
