# Phase 0 — Repository Forensics & Baseline

> **Historical phase record.** Current status (2026-12-31): owner risk
> acceptance is SIGNED for personal, non-commercial use; the app is
> owner-enabled with a user-installed, SHA-pinned model and no bundled weights.
> Real accuracy, latency and RAM are NOT MEASURED. This forensics report
> preserves the pre-activation baseline. See `LICENSE_DECISION.md`,
> `MODEL_GATE_DECISION.md` and `CURRENT_ENGINEERING_STATUS.md`.

**Date:** 2026-12-28 · **Branch:** `claude/finish` · **Commit:** `90a5128` (= `origin/main`, consolidated merge)
**Auditor:** Orchestrator (single agent; reviewer subagent not yet spawned — Phase 0 gate first)

## 1. Source of truth

`origin/main` @ `90a5128` ("Consolidate audited integration histories") is the integration
source of truth. It is a merge of `claude/finish` + `cloud/complete` + `b0-fixes` whose
**tree is byte-identical to the previously verified `claude/finish` tree** (`b536343`).
Local `claude/finish` was fast-forwarded to `90a5128` and pushed (no force-push needed —
remote was an ancestor). Older docs (`PROJECT_STATUS.md`, `docs/PROGRESS.md` W0–W3,
`TEST_REPORT.md` historical sections) describe pre-consolidation states; the
codex/plate-integration commits (`a70b9a5`…`61caf0e`) are the newest *feature* work and
are contained in this tree.

## 2. Baseline build & test evidence (this session, fresh `--rerun-tasks`)

Command (process-scoped env via `scripts/env.ps1`, JDK 17.0.21.1, offline):
```
./gradlew :app:assembleDebug :app:testDebugUnitTest :core:database:testDebugUnitTest \
  :core:model:test :core:common:test :core:media:test :core:ocr:test :core:fusion:test \
  :core:pipeline:test :core:export:test :feature:review:test \
  --rerun-tasks --offline --no-daemon --console=plain
```
Result: **BUILD SUCCESSFUL**, 87 tasks executed. JUnit XML aggregate: **29 suites,
151 tests, 0 failures, 0 errors, 0 skipped.**
APK: `app/build/outputs/apk/debug/app-debug.apk` (~131 MB, debug `DEMO=true`).
Earlier up-to-date run also passed. No device/emulator attached (`adb` not exercised).

## 3. Implemented / partial / missing / blocked matrix

| Area | Status | Evidence |
|---|---|---|
| Video import + decode (MediaCodec, real PTS, rotation, VFR, pause/resume/cancel, durable checkpoint) | IMPLEMENTED (device-unverified) | `VideoImportViewModel`, `VideoFrameDecoder`, `DecodeCheckpoint`, `DecodeResumeStore` |
| Live camera (CameraX analyzer, 500 ms throttle, frame.close, zoom UI) | IMPLEMENTED (device-unverified) | `LiveCameraPreview`, `CameraFrameSource` |
| Plate detection + glyph OCR (YOLOv8 ONNX, letterbox 640, 0.45 thr, 200 ms video sampling) | IMPLEMENTED — **debug builds only** | `LocalModel`, `Engine`, `IranianYolo`, `PlateProcessor`, `PlateSession` |
| Track/session persistence (Room v6, evidence JPEGs, review decisions) | IMPLEMENTED | `PlateSession.record`, `PlateReaderDatabase`, `EvidenceStore` |
| Review UI (Persian RTL, search/filter/select, manual plate edit, approve/reject) | IMPLEMENTED | `RoomBatchScreen`, `RoomBatchRepository`, `feature:review` |
| Export CSV/XLSX/ZIP via SAF with evidence | IMPLEMENTED | `ExportScreen`, `CsvTabularExporter`, `XlsxTabularExporter`, `ZipExporter` |
| Persian RTL theme (Vazirmatn, light/dark/scheduled) | IMPLEMENTED | `MainActivity`, `ThemeSettings`, `UiSystemTokens` |
| Vehicle detection + multi-object tracking | **MISSING** | no vehicle model; YOLOv8 detects plates+glyphs only |
| Persian plate-type grammar / N-best parser | PARTIAL | `core:ocr/PlateParser` draft; passenger-only default; not wired to app OCR path |
| Temporal fusion / best-evidence selection | PARTIAL | `core:fusion` + `PlateSession` best-reading heuristic; not full spec fusion |
| `RecognitionPipeline` + adapter contracts | DEAD CODE | referenced only by two unused ViewModels |
| Measured accuracy (P2/P3) | NOT MEASURED | no `data/eval/` labeled data |
| Model license / commercial rights | Owner risk acceptance SIGNED for personal/non-commercial scope; upstream weight/data rights NOT VERIFIED; accuracy NOT MEASURED | YOLOv8 publisher metadata is not clearance; the activated candidate is risk-accepted, not license-cleared |
| Physical device testing | NOT MEASURED | no device attached |

## 4. Dead / duplicate code (removal candidates — rule 4)

- `app/.../media/VideoProcessingViewModel.kt` — stub pipeline path, **no references**, contains placeholder crop comment.
- `app/.../media/CameraProcessingViewModel.kt` — same, dead.
- `core:pipeline` `RecognitionPipeline` + `core:model` `DetectorAdapter`/`RecognizerAdapter`/`StubModelFactory`/`Unavailable*Adapter` — a parallel contract stack used ONLY by the two dead ViewModels. Real path bypasses it entirely.
- `feature:processing`, `feature:project`, `feature:export` modules — present in tree; usage to confirm before any change.
- Demo/sample screens in `MainActivity` (`ProcessingScreen`, `VehicleScreen`, `HistoryScreen`, `ModelManagerScreen`, `ResultsScreen` demo branch, `ViolationBatchControls`) — gated by `demoMode`/`DemoFeaturePolicy`; debug-only.

## 5. Top risks (ranked)

1. **Pre-activation model gate + debug-only inference** — before the 2026-12-31 owner risk acceptance, `LocalModel.installed` required `BuildConfig.DEBUG`; release could not recognize and weight rights were unresolved. The owner risk acceptance now covers personal, non-commercial use; accuracy remains NOT MEASURED.
2. **No labeled eval data** — `data/eval/` absent; accuracy unmeasurable (P2/P3/P4 blocked).
3. **No vehicle detection/tracking** — spec requires per-vehicle tracks; current model yields plate/glyph boxes only.
4. **Two parallel recognition stacks** — dead `RecognitionPipeline` path risks confusion; must remove or wire, not leave ambiguous.
5. **Device-unverified media paths** — decode/camera/resume logic has instrumented tests compiled but current-device execution unproven (last emulator evidence is historical/conflicting per TEST_REPORT).
6. **Demo UI in debug** — `DEMO=true` debug builds show sample screens; must not leak into release.
7. **Design tokens differ from spec palette** — code uses `#0B1526/#121F36/#2DD4BF`, spec text cites `#0B1220/#111827/#22D3EE`; reconcile in P9.
8. **CI status unverified on this commit** — workflow exists; last run predates consolidation.
9. **applicationId still `com.example.iranplatereader`** — must change before P12.
10. **Disk-space stderr noise** during tests — transient; 118 GB free, not a real constraint.

## 6. First smallest safe task (proposed)

**Remove the two dead ViewModels + orphaned pipeline-adapter wiring** is NOT yet safe
without confirming `core:pipeline`/`core:model` adapter consumers and updating tests.
Safer first task: **P1 spec/acceptance contract** — produce the screen/state inventory +
requirements-to-test matrix from existing docs (no code risk), OR begin **P3 dataset
collection tooling** (override #4: start now, in parallel) since it needs no app code.

Recommended first implementation task (pending approval): author `data-collection/`
labeling manifest + consent template for the private-car plate type, and define the
`data/eval/` CSV label format — pure documentation/tooling, zero app risk, unblocks P2.

## 7. Baseline commands (reproducible)

```
. scripts/env.ps1
./gradlew :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon
./gradlew <all module test tasks> --rerun-tasks --offline --no-daemon
```
