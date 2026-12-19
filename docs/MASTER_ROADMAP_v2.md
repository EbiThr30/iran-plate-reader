# MASTER ROADMAP v2 — Completion Plan

Updated: 2026-12-19
Baseline: P0 done, P1 partial, P2 partial, P3 partial, P4-P13 pending
New requirement: emulator-based automated screenshot verification
New requirement: dataset collection + model training

## Non-negotiable rules
- Every phase ends with build + tests + lint + report + STOP.
- No phase is done without evidence in TEST_REPORT.md.
- P4 is a hard model gate: no P5-P7 code before GO.
- Emulator or device is required for P1, P2 and P12 acceptance.
- No fabricated results; every metric cites source.

## Wave 0 — Foundation (serial)
- [x] A0 — Domain models + interfaces + fakes
- [x] A1-emu — Emulator setup + AVD + headless launcher script
- [x] A2-shot — Roborazzi setup for Compose screenshot testing
- [x] A3-adb — adb screenshot capture + diff harness

## Wave 1 — Parallel
- [ ] P1-emu — P1 UI on emulator
- [ ] P2-emu — P2 video flow on emulator
- [ ] A1-db — Room entities, DAO and migration
- [ ] A2-ui — Review screens with fake repository
- [ ] A3-batch — Batch selection and filters
- [ ] A4-zip — ZIP export
- [ ] P1-plat — Platform worker loop
- [ ] P2-plat — Platform independent reviewer
- [ ] P3-plat — Platform approval workflow
- [ ] R1-dataset — Dataset and model license audit

## Wave 2 — Integration
- [ ] I1 — UI to DB to fake recognizer end-to-end
- [ ] I2 — Review to export integration
- [ ] I3 — Platform end-to-end demo
- [ ] I4 — Device test plan

## Wave 3 — Dataset & Model
- [ ] D1 — Collect/acquire 1000+ labeled frames
- [ ] D2 — Annotate vehicles
- [ ] D3 — Annotate plates
- [ ] D4 — Train vehicle detector
- [ ] D5 — Train plate detector
- [ ] D6 — Build OCR dataset
- [ ] D7 — Train Persian OCR
- [ ] D8 — Evaluate each model
- [ ] D9 — Export ONNX or TFLite
- [ ] D10 — Benchmark on emulator
- [ ] D11 — Update model card and license audit
- [ ] D12 — GO/NO-GO decision

## Wave 4 — Recognition integration
- [ ] P5 — Vehicle detection
- [ ] P6 — Plate detection and OCR
- [ ] P7 — Temporal fusion
- [ ] P8 — Persistence and review
- [ ] P9 — Violation and address UI
- [ ] P10 — Batch management
- [ ] P11 — Evidence ZIP

## Wave 5 — Real device QA
- [ ] Q1 — Real-device matrix
- [ ] Q2 — Camera live mode
- [ ] Q3 — Video file mode
- [ ] Q4 — ZIP export
- [ ] Q5 — Acceptance sign-off

## Wave 6 — Release
- [ ] R1 — applicationId change
- [ ] R2 — lint warnings cleared
- [ ] R3 — signed release APK
- [ ] R4 — final license audit
- [ ] R5 — changelog and README
- [ ] R6 — explicit publish approval
