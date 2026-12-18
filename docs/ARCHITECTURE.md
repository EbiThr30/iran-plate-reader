# Architecture

Status: stub (P0). Filled in as modules are implemented.

Principles (from spec v1.1):
- Detector, tracker, OCR, fusion and UI are replaceable modules behind interfaces.
- No inference inside Activity/Composable; UI calls use cases.
- Raw model outputs and source-video PTS timestamps are preserved.
- Low confidence is never turned into a plate reading; it goes to the review queue.

Runtime pipeline (see Flowchart 2 in [SPEC_v1.1.md](SPEC_v1.1.md)):
video (SAF) -> decode (PTS, rotation, VFR) -> frame sampler -> vehicle detector -> tracker -> plate detector (vehicle ROI + optional full frame) -> plate-to-vehicle association -> crop + quality -> OCR (raw + N-best) -> plate-type parser -> temporal fusion per Track -> auto result or review queue -> Room -> export.

Module map: `core/{common,model,database,media,vision,tracking,ocr,fusion,export,security}`, `feature/{project,processing,review,export}`, `app`.
