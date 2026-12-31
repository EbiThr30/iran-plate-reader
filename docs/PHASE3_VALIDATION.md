# Phase 3 validation handoff (offline Android)

> **Historical validation record.** Current status (2026-12-31): owner risk
> acceptance is SIGNED for personal, non-commercial use; the app is
> owner-enabled with a user-installed, SHA-pinned model and no bundled weights.
> Real accuracy, latency and RAM are NOT MEASURED. See `LICENSE_DECISION.md`
> and `CURRENT_ENGINEERING_STATUS.md`.

Base: `17828b12a0912b882ae550d9ed747441b779b2b7`.
Its main CI [run](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52622437487)
passed 213 unit tests, APK build, instrumented-test APK compilation and lint.
It did **not** execute device tests.

## Verified on host
- Six original abstract, silent H.264 media fixtures: moving markers, dim
  markers, occlusion, multiple markers, negative scene, and a 60-second
  stream. FFmpeg decoded all 1,000 frames successfully; FFprobe confirmed
  dimensions and exact frame counts. The fixtures intentionally have blank
  markers, not license plate text, and no people, places or real vehicles.
  They are only test assets, not training/evaluation street imagery.
- 14 existing metric-harness tests and 19 dataset-tool tests passed.
  The metric smoke fixture contains fabricated precomputed predictions;
  its numeric result is **not** recognition performance.
- Host lacks Android SDK, KVM and an emulator. New hosted CI smoke uses one
  previously built APK pair and a single disposable emulator, only with
  synthetic assets. The job is bounded to 20 minutes and opt-in
  (`[emulator-smoke]` on a main commit or a manual dispatch). It excludes
  any conditional model-runtime test; if the infrastructure cannot boot,
  it fails instead of claiming acceptance. CI fixture names are recorded
  in `AbstractVideoFixtureTest`; all six hashes were verified on host.
  No physical-device install or real recognition was performed.

## Model/dataset gate — no change
- [Published model metadata](https://huggingface.co/api/models/shahriarhd/iranian-car-plate-recognition-yolov8)
  declares MIT. The [tree metadata](https://huggingface.co/api/models/shahriarhd/iranian-car-plate-recognition-yolov8/tree/c9b650edd82507cc7ca2984971858ff1666b9dcc)
  at c9b650edd82507cc7ca2984971858ff1666b9dcc reports the same 12,297,320-byte
  ONNX file and SHA-256 `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`
  as the app's existing pin; these are publisher metadata, not a local
  checksum or accuracy test.
- [Author training repository](https://github.com/shahriar-hd/farsiplaterecognition)
  references Ultralytics YOLOv8 and IR-LPR imagery. [Ultralytics terms](https://www.ultralytics.com/license)
  must be reconciled with the actual checkpoint lineage, its license, and
  [IR-LPR](https://github.com/mut-deep/IR-LPR)'s data-specific rights.
  A software repository license is not clearance of all media or weights.
- [HezarAI dataset metadata](https://huggingface.co/api/datasets/hezarai/persian-license-plate-v1)
  did not declare a license in the inspected repository fields.
- No real street video, weights, images or plate identifiers were downloaded,
  processed, tested or committed. Owner risk acceptance now covers personal,
  non-commercial use; real accuracy remains NOT MEASURED and public/commercial
  distribution is not authorized. Source permissions and device evaluation
  cannot be replaced by synthetic clips.

## UI parity observations
Dashboard and camera/video input are present. The history page now shows
local registration time and recorded source kind (unknown remains unknown)
with the number of matching batches and explicit opening for review. Reports
keep their local per-group filters and selected-only export; no selection
means no export. Settings expose real manual violation catalog, video
sampling/evidence size, theme and local device credential lock; no separate
server account. Evidence retains the paired winning frame and crop, not all
source images. Night-specific inference, RTSP/multi-camera, GPS provenance
and physical acceptance still need their own validated implementation and
authorization. Police/server sync, automatic enforcement/sending and
watchlists are not in the agreed offline scope.
