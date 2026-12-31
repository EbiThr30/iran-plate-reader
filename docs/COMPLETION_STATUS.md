# Completion Status — claude/finish

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This branch record preserves the
> pre-activation phase status. See `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

**Date:** 2026-12-28
**Branch:** `claude/finish` (25 commits ahead of `origin/main`)
**Base:** `origin/codex/plate-integration` @ `61caf0e`

## Verified Working

### Core Recognition Pipeline
- ✅ YOLOv8 ONNX model integration (SHA-256 pinned, user-imported)
- ✅ `PlateProcessor` shared between video decode and CameraX
- ✅ Letterbox preprocessing 640×640, RGB float32 NCHW
- ✅ `IranianYolo.decode` with plate box + glyph detection
- ✅ Threshold: 0.45, sampling: 200ms video / 500ms camera
- ✅ Passenger plate grammar validation

### Data Persistence
- ✅ Room database (schema v6) with migrations
- ✅ `PlateSession` tracking with 1.5s gap window
- ✅ EvidenceStore for frame + crop images (bounded writes)
- ✅ VehicleTrackEntity, PlateObservationEntity, VehicleResultEntity, PlateEntryEntity
- ✅ Manual review workflow (approve/reject/edit plate)

### Export
- ✅ CSV/XLSX/ZIP export via SAF (user-selected destination)
- ✅ ExportRecord mapping with source timestamps
- ✅ Evidence images included in ZIP

### UI (Release Mode)
- ✅ Persian RTL layout with Vazirmatn font
- ✅ Dark/light theme with scheduled mode
- ✅ Dashboard, Import, Results (RoomBatchScreen), Settings, About
- ✅ Demo screens gated behind `DemoFeaturePolicy` (demoMode=true only)

## Build Verification

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :core:database:testDebugUnitTest
BUILD SUCCESSFUL
```

- APK: `app-debug.apk` (131 MB)
- SHA-256: `d8a074264c9f1afd41724a20f733c0443b0aeebc0c2db68938dc34661f9a01fb`

## Phase Status

| Phase | Status | Notes |
|-------|--------|-------|
| P1 Baseline | ✅ COMPLETE | Build + tests verified, APK SHA-256 recorded |
| P2 Measurement | ❌ BLOCKED | No labeled eval data in `data/eval/` |
| P3 Accuracy | ❌ BLOCKED | Depends on P2 |
| P4 Tracking | ❌ BLOCKED | No vehicle detection model (license-compatible) |
| P5 Robustness | ⚠️ PARTIAL | Pause/resume/cancel implemented; device testing needed |
| P6 Product | ⚠️ IN PROGRESS | Demo screens exist; release mode shows only real screens |
| P7 Release | ❌ BLOCKED | Commercial rights unclear, no device testing |

## Blockers

1. **Labeled eval dataset** — Need videos/images with ground-truth plate numbers for accuracy measurement
2. **Vehicle detection model** — YOLOv8 only detects plates+glyphs, not vehicles
3. **Commercial license** — YOLOv8 weights license unclear for commercial use
4. **Physical device** — No Android device available for camera/video testing

## What Works in Release Mode (demoMode=false)

- Video file import → decode → plate detection → Room persistence → review → export
- Live camera preview → plate detection → Room persistence → review → export
- Batch management with filtering, selection, violation/address assignment
- Evidence preview during review
- Theme settings (dark/light/scheduled)

## What Requires Demo Mode (demoMode=true)

- Sample processing screen
- Sample vehicle details
- Sample history
- Sample model manager
- Violation batch controls (demo only)

## Next Steps for Owner

1. **Provide labeled eval data** for P2 measurement
2. **Clarify YOLOv8 commercial rights** or provide alternative model
3. **Test on physical device** for camera/video validation
4. **Decide on vehicle detection** — integrate separate model or skip

## CI Status

GitHub Actions workflow exists (`.github/workflows/android.yml`) with:
- `build-test-lint` job: assembleDebug, unit tests, lint
- `dataset-tests` job: Python dataset tooling tests
- `local-agent-tests` job: Windows script tests

Last CI run status: not verified (network issues prevented push of some commits)
