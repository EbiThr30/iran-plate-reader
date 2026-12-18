# Architecture

Status: partial. The app contains the P1 demo and an initial P2 Android
`MediaExtractor` metadata reader and initial `MediaCodec` streaming decoder under
`app/.../media`; `core/media` is still a placeholder, not a configured Gradle
module. A ViewModel connects it to initial frame-counting and pause/resume/cancel
controls; this path has not been tested on Android. The
remaining pipeline below is planned, not implemented.

The decoder's in-memory checkpoint combines source PTS and decoded-frame index,
so equal timestamps do not merge frames. Resume replays from the beginning and
verifies the checkpoint rather than seeking; long-file resume may be slow. The
current caller keeps the same selected URI in memory, but cannot detect changed
content at that URI; the user must keep the source unchanged. Verified immutable
source identity is required before this checkpoint is used by a real results
pipeline. The activity-scoped ViewModel survives configuration changes and
navigation, but it does not persist the URI or checkpoint across process death;
background execution is not guaranteed. Durable storage is not implemented.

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
their own timing semantics; the mapping from capture time to exported wall-clock
time is not yet designed. The officer, not the model, decides violations.
Manual ZIP export must link each text record to its corresponding vehicle image.
The detailed source, batch and export interfaces remain to be designed in their
respective phases; none are implemented yet.

Module map: `core/{common,model,database,media,vision,tracking,ocr,fusion,export,security}`, `feature/{project,processing,review,export}`, `app`.
Only `app` and the currently empty Kotlin/JVM `core:model` skeleton are
configured as Gradle modules. The app depends on `core:model`; the other
directories and processing interfaces remain planned rather than implemented.
