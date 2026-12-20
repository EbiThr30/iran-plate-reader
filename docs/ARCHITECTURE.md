# Architecture

## Current requirements — 2026-12-20

The target architecture accepts both a selected video and the phone's live
camera through a shared bounded frame-source interface. It preserves source
identity, timestamps and rotation, performs processing off the UI thread, and
routes frames to the same replaceable vehicle detector/tracker, plate detector,
OCR, conservative per-track fusion and evidence-selection pipeline. This is a
target, not a claim that the pipeline is wired or that models exist.

The operator reviews entries and manually assigns violation type/address.
Export must associate each entry with its real evidence in a ZIP containing
CSV, JSON and XLSX with embedded images. Review/export, recovery, camera zoom,
thermal behavior, permissions and real-device validation are incomplete unless
separately verified. Recognition is local; sending frames or plates requires
explicit user action. No automated violation or legal decision is permitted.
See [SCOPE_REGISTER.md](SCOPE_REGISTER.md) and
[../PROJECT_STATUS.md](../PROJECT_STATUS.md).

## Historical architecture notes

Status: partial. The app contains the P1 demo and initial P2 Android
`MediaExtractor` metadata reader, `MediaCodec` streaming decoder and preview
controls under `app/.../media`; these are not device-verified. Configured
foundation modules now include `core:model`, `core:common`, `core:database`,
`core:media` and `core:export`. Their domain, Room, incremental-frame and export
contracts do not yet form a production processing pipeline.

The decoder checkpoint combines source PTS and decoded-frame index,
so equal timestamps do not merge frames. Resume replays from the beginning and
verifies the checkpoint rather than seeking; long-file resume may be slow. The
caller hashes the entire selected source, then checks the hash before decoding
and again on restoration. This costs a full read and does not protect against a
source changing while decoding; inputs must remain unchanged during processing.
For document URIs with a persisted read grant, a checkpoint is saved periodically
and when paused, and restored after process death. Abrupt termination may replay
frames since the last save. Without a persisted grant, resume remains in memory.
The activity-scoped ViewModel survives configuration changes and navigation;
background execution is not guaranteed. These checkpoints count preview frames
only; they are not transactional checkpoints for a future results pipeline.

The initial file preview samples at most one frame per 500 ms of elapsed time,
uses bounded-size YUV-to-RGB output and applies track rotation metadata. Its
BT.601 limited-range colors are approximate, not evidence-quality; unsupported
image layouts produce an explicit preview error. None of this is device-verified.

The opt-in CameraX preview binds preview and `ImageAnalysis` to the import page
lifecycle; leaving the page unbinds them. The analyzer closes each frame and
does not save or perform recognition on it. Camera timestamps are displayed in
nanoseconds in the camera source timebase, not wall-clock time and not necessarily
comparable to file PTS. Permission, rotation, lifecycle, concurrency, timestamp
semantics and frame release still require real-device tests.

Principles (from spec v1.1):
- Detector, tracker, OCR, fusion and UI are replaceable modules behind interfaces.
- No inference inside Activity/Composable; UI calls use cases.
- Raw model outputs and source-video PTS timestamps are preserved.
- Low confidence is never turned into a plate reading; it goes to the review queue.

Runtime pipeline (see Flowchart 2 in [SPEC_v1.1.md](SPEC_v1.1.md)):
video (SAF) -> decode (PTS, rotation, VFR) -> frame sampler -> vehicle detector -> tracker -> plate detector (vehicle ROI + optional full frame) -> plate-to-vehicle association -> crop + quality -> OCR (raw + N-best) -> plate-type parser -> temporal fusion per Track -> auto result or review queue -> Room -> export.

The [v1.2 scope changes](SPEC_v1.2.md) add a live phone-camera source and an
officer-reviewed batch violation workflow. File and live sources must preserve
their own timing semantics; the current domain can represent source timebases
and optional wall-clock anchors, but the live capture-to-export mapping still
needs device verification. The officer, not the model, decides violations.
Manual ZIP export must link each text record to its corresponding vehicle
image. Initial CSV/XLSX and evidence-selection interfaces exist in `core/export`;
batch workflow, ZIP output, serializers and image persistence remain unimplemented.

Configured Gradle modules: `:app`, `:core:model`, `:core:common`,
`:core:database`, `:core:media` and `:core:export`. Remaining planned modules
include `core/{vision,tracking,ocr,fusion,security}` and
`feature/{project,processing,review,export}`. The offline benchmark harness is
separate under `benchmark/`; synthetic metrics do not establish model accuracy.
