# NEXT_ACTION

**Branch:** `claude/finish` (from `origin/codex/plate-integration` @ `61caf0e`)
**Last verified:** 2026-12-28

## Done
- ✅ Branch created from `origin/codex/plate-integration` (commit `61caf0e`)
- ✅ YOLOv8 ONNX model integration exists (PlateProcessor, not RecognitionPipeline)
- ✅ CameraX + video decode share PlateProcessor
- ✅ Room persistence, evidence images, manual review, CSV/XLSX/ZIP export
- ✅ SHA-256 pinned model import (user-provided, not in repo)
- ✅ Sampling: 200ms video, 500ms camera, 0.45 threshold
- ✅ **P1 Baseline verified** (2026-12-28): `:app:assembleDebug` BUILD SUCCESSFUL, `:app:testDebugUnitTest` + `:core:database:testDebugUnitTest` BUILD SUCCESSFUL
- ✅ APK SHA-256: `d8a074264c9f1afd41724a20f733c0443b0aeebc0c2db68938dc34661f9a01fb` (131 MB)

## Evidence
- Commits `a70b9a5`, `59a3173`, `7b0f80e`, `9a4c888`, `61caf0e` on `codex/plate-integration`
- README.md documents model card and limits
- No vehicle detection (YOLOv8 plate+glyph only)
- No measured accuracy (no labeled eval data)

## Blockers
- **P2 Measurement:** No labeled videos/images in `data/eval/` (git-ignored)
- **P4 Tracking:** No vehicle detection model (license-compatible)
- **P6 Product:** Demo/sample screens remain in MainActivity (RESULTS, VEHICLE, HISTORY, MODELS, REPORTS show sample data when demoMode=true; real mode only shows DASHBOARD/IMPORT/RESULTS/SETTINGS/ABOUT)
- **P7 Release:** Commercial rights not cleared for YOLOv8 weights
- **Device testing:** No physical Android device available

## Next Exact Command
```bash
# Verify build and tests on claude/finish
./gradlew :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon
```

## Phase Status
- **P1 Baseline:** ✅ COMPLETE — build verified, tests pass, APK SHA-256 recorded
- **P2 Measurement:** ❌ BLOCKED — needs labeled eval data in `data/eval/`
- **P3 Accuracy:** ❌ BLOCKED — depends on P2 measurement
- **P4 Tracking:** ❌ BLOCKED — needs vehicle detection model (license-compatible)
- **P5 Robustness:** ⚠️ PARTIAL — pause/resume/cancel implemented in VideoImportViewModel; camera zoom/backpressure untested on device
- **P6 Product:** ⚠️ IN PROGRESS — demo screens exist behind DemoFeaturePolicy; need audit for release mode
- **P7 Release:** ❌ BLOCKED — commercial rights unclear, no device testing

## What Owner Must Provide
1. **Labeled eval dataset** for P2: videos/images with ground-truth plate numbers in `data/eval/` (CSV format: filename,plate_number,timestamp)
2. **Vehicle detection model** for P4: license-compatible ONNX model or decision to skip vehicle detection
3. **Commercial license clarification** for YOLOv8 weights (currently debug-only)
4. **Physical Android device** for P5/P7 device testing

## Next Step
Audit demo screens for P6: verify which screens show sample data vs real data in release mode (demoMode=false). The current navigation shows only DASHBOARD/IMPORT/RESULTS/SETTINGS/ABOUT in release mode — RESULTS maps to RoomBatchScreen (real data). Demo screens (PROCESSING, VEHICLE, HISTORY, MODELS, REPORTS) are gated behind demoMode=true.
