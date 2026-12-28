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
- **P6 Product:** Sample/mock screens may remain (needs audit)
- **P7 Release:** Commercial rights not cleared for YOLOv8 weights
- **Device testing:** No physical Android device available

## Next Exact Command
```bash
# Verify build and tests on claude/finish
git checkout claude/finish
./gradlew :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon
```

## Next Phase
**P1 Complete:** Build verified, tests pass, APK available locally.
**P2 Measurement:** Create eval tool using same preprocessing as app; needs labeled data in `data/eval/`.
**P6 Product:** Audit remaining screens for sample/mock content and design system compliance.
