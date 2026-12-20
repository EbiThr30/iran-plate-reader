# Scope register

## Current product request — 2026-12-20

The latest user request supersedes earlier scope decisions. Android v1 must
accept both user-selected video and live phone-camera frames into one on-device,
offline-first recognition pipeline. The camera is a required source, not a
permanently deferred feature. Camera preview alone does not satisfy this goal.

The operator manually assigns violation type and address; the app must not
detect violations, issue fines or make legal decisions. Batch review, selection,
editing, separate vehicle and plate evidence, and a ZIP with CSV, JSON and XLSX
including embedded images are required. No cloud upload of frames or plates is
permitted without explicit user action. IP/RTSP, simultaneous cameras, face
recognition and mandatory cloud processing are outside v1.

Recognition models and datasets remain subject to the P4 licensing and
validation gate. Fake recognition must never be treated as real recognition,
and release UI must not display fabricated results. The requested source
abstraction, inference pipeline, reviews and exports are not established by
this scope statement. See [../PROJECT_STATUS.md](../PROJECT_STATUS.md) and
[../TEST_REPORT.md](../TEST_REPORT.md) for verified implementation status.

### Acceptance requirements

- Both sources must expose frame index, source timestamp, bitmap, rotation and
  source ID through a common source contract. Video is streamed and cancellable;
  camera analysis is lifecycle-aware and bounded. Camera start, pause, stop,
  frame sampling, thermal/battery behavior and zoom are required; prefer a
  usable telephoto lens where exposed and fall back safely to digital zoom.
- The target pipeline assesses frame quality, detects and tracks vehicles,
  detects plates, extracts and scores crops, performs Persian OCR, applies soft
  validation, fuses per track, and selects independent vehicle and plate
  evidence. Preserve raw OCR. Never merge tracks solely by similar plate text;
  ambiguous or nonstandard results remain reviewable rather than being
  rejected or fabricated. Voting uses character-position evidence weighted by
  quality and OCR confidence, without claiming uncalibrated certainty.
- Persist projects, batches, tracks, frame and plate observations, plate
  entries, manual violation types and address presets. Batch defaults may be
  overridden per entry. A track should produce one entry, not one per frame;
  any broken-track reassociation must be conservative.
- Batch review needs evidence thumbnails, search/filter, select one/multiple/all,
  manual edit/reject/delete confirmation, batch assignment of manual violation
  and address, status counts and selected-entry export.
- The ZIP must contain `PlateReport/report.xlsx`, `report.csv`, `report.json`,
  per-record `evidence/record_NNNN/best_frame.jpg`, `plate_crop.jpg` and
  `metadata.json`, plus `session/session_metadata.json`. CSV has a UTF-8 BOM;
  XLSX embeds the actual images. Reopen and inspect the ZIP and spreadsheet
  end to end before declaring export complete.
- Before model GO, verify weight, code and dataset permissions separately,
  mobile conversion and runtime compatibility, model size, RAM, latency and
  exact-plate/character accuracy on representative permitted held-out data.
  Published model-card numbers and synthetic fixtures do not meet this gate.

## Historical demo scope

Earlier work parked camera and manual violation/batch features for a narrower
demo. That decision is superseded; previous reports referring to those items
as out of v1 scope are historical. The Model Manager is not a requirement for
the current product request. The `AUTO_CONFIRMED` 0.7 invariant remains a
historical, uncalibrated constraint and must not be interpreted as measured
recognition confidence or authorization.
