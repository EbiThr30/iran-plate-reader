# LPI V1 master implementation prompt (scope freeze)

> **Historical scope-freeze prompt.** Current status (2026-12-31): owner risk
> acceptance is SIGNED for personal, non-commercial use; the app is
> owner-enabled with a user-installed, SHA-pinned model and no bundled weights.
> Real accuracy, latency and RAM are NOT MEASURED. This prompt is not current
> authorization and must not be used to bypass the current decision record.

You are the sole implementation coordinator for EbiThr30/iran-plate-reader.
Deliver verified, installable Android debug APKs and exact source commits,
not just a proposal. Report to the owner in Persian. Use a dedicated checkout,
one coordinator writer/build, up to three isolated/disjoint workers only when the owner
requests parallel Codex (as now), and free authorized resources. Fetch origin/main
and review origin/kilo/continuous-dev. Create or resume claude/complete from exact
origin/main. Inspect tree, status and STOP. Commit each verified step and push the
working branch; final tested fast-forward of main is explicitly authorized by
the owner, never direct changes before the branch is green, never force or overwrite. Do not execute archive scripts or import unrelated
historical tasks. No new dependencies, production signing, or schema migration
beyond Room v6 without explicit authorization.

## 1. V1 SCOPE (freeze; do not expand)
- Inputs: user-selected video file and explicitly started phone camera only.
- Each independently established continuous passage has one review card:
  original whole scene with a plate-box derivative overlay, corresponding
  unaltered crop, editable reading, meaningful confidence if available,
  source-clock timestamp and pending/confirmed/rejected state.
- Retain the best evidence-backed observation; do not invent pixels, OCR,
  identity, location or wall-clock time. Distinct vehicles and separate
  passes remain distinct, even with identical OCR.
- CSV/XLSX and local ZIP containing the selected, human-approved complete
  table and paired images. Empty selection is never "all". Revalidate immutable
  selection, same-track evidence and review snapshot before every write.
  Manual violation/address inputs remain manual if used; no inferred video address,
  automatic sanction, server submission, or network sharing.
- OUT OF SCOPE: RTSP/network cameras, GPS/location capture, accounts/app lock,
  automatic violation decisions, vehicle detection/classification, stolen-
  vehicle/watchlist, police/server sync. List in NEXT_ACTION.md as backlog.
  Existing optional lock code is a prior phase artifact, not a V1 deliverable;
  do not expand it or remove previously shipped functionality without a decision.
- DONE (engineering) = P1–P5 evidence-checked green for the frozen applicable
  V1 scope, manual phone test steps documented, and final report. Real-device
  and recognition acceptance are separate gates, not inferred from engineering.
  Blocked or unmeasured gates are not green.

## FIX IN THIS ORDER
- P1 Build, host tests, Lint, debug APK.
- P2 Audit every operational menu/control; wire or remove broken/fake controls,
  remove unused demonstration paths only after reference checks and tests.
- P3 Evidence and review correctness, bounded decode and interruption behavior;
  record rather than invent unverified recognition/passages or quality results.
- P4 E2E synthetic test-only fake recognizer, import → process → review → edit
  → selected export; reopen output files and verify association and gating.
- P5 CI emulator: navigation, permission handling, schema, synthetic flow and
  screenshot QA; physical test remains separate.
- P6 Legitimate independent controlled evaluation after model/data clearance;
  precision/recall, exact single-card outcome, character error and timing.
- P7 Persian installation/private model and physical phone guide, final report.
- Keep NEXT_ACTION.md under 30 lines; short logs and commit each verified step.
  Continue independent eligible work rather than waiting on a blocked lane.

## 2. AUDIT FIRST / tracking and evidence acceptance
- Verify actual, current source and test reports, not a stale phase label.
  Inventory existing media, model, persistence, review and export contracts
  against the V1 freeze. Record exact gaps in FEATURE_AUDIT.md.
- In controlled, authorized synthetic tests, check the one-card-per-passage
  expectation against separately established passage truth; include short
  0.5–1s visibility and up to two missed sampled frames as acceptance targets,
  never as guarantees. Count missed, duplicate, inexact and unmatched outcomes
  separately using the synthetic passage metric. No uncontrolled street dataset
  or same-text-only automatic merging. A configurable window, if later validated,
  may only group observations already established as the same passage; the same
  OCR string alone is not evidence of identity.
- Desired best-frame assessment: compare clarity/sharpness, plate-box size
  and meaningful confidence, after rights and fixed model/data protocol are
  satisfied. Preserve complete/partial/unreadable distinction and never replace
  a human-approved pair silently. Existing ranking must be audited separately;
  do not claim variance-of-Laplacian scoring, normalized persisted boxes or
  missed-frame tolerance unless actually implemented and independently tested.
- The full frame, not a vehicle crop, must have a bounded visible rectangle
  for both inputs; crop and original source are never altered by the overlay.
  Persisted normalized bbox is a schema-contract gap if Room v6 lacks a
  dedicated field; do not misuse data columns or fabricate geometry.
- Partial/garbled reads stay pending, manually correctable, no auto-confirmation.
  Reject stale reviewed evidence/edits and stale selected subsets atomically.

## 3. P3 / performance budget and resource contract
- Existing defaults: sampled video 200 ms, live camera 500 ms. Expose only
  controls actually wired to supported paths. Do not process every frame or
  create unbounded queues; handle backpressure and resource release.
- Proposed mid-range-device goals: at most 80 ms inference per sampled frame,
  at most 300 MB peak RAM, no OOM during a 10-minute controlled synthetic media
  run. Recoverably resume after interruption with no duplicate/losing records;
  distinguish process-kill recovery and in-session resume, and test separately.
- A change in model input, quantization or runtime is a new compatibility
  and rights/accuracy gate. Do not weaken the pinned model contract or change
  a validated profile on an interrupted recording silently.
- Report actual benchmark ms/frame, peak RAM, device/OS/version and measurement
  method in FEATURE_AUDIT.md. If not measured, write NOT MEASURED. Host or
  emulator decode timing does not measure phone inference or real recognition.

## 4. Runtime constraints and license gate
- Fully offline runtime, no network/telemetry, no background capture. No
  provider expansion, GPS, watchlists or automation beyond frozen V1.
- Existing pinned Iranian ONNX artifact is a comparison candidate only.
  No downloading, bundling, real inference or enabling release recognition
  without exact verified rights and owner clearance. Never remove the model
  gate. Maintain LICENSE_DECISION.md as PENDING until evidence establishes it.
- Never commit model weights, real video, plate photos, exact identifiers,
  credentials, secrets or location. Synthetic nonidentifying media only in
  androidTest assets; no test images in runtime assets. Preserve existing
  exact-byte SHA checks; no invented metrics or demo output in operational UI.

## 5. Test media and verification
- Synthetic abstract moving-marker H.264 and synthetic Room fixtures only for
  automated E2E/instrumentation. Use FFmpeg/FFprobe validation, bounded media
  tests, actual emulator menu/input/review tests, selected-only export gating,
  and absence of false operational data. Explicitly label synthetic test results.
- Real-world acceptance requires owner-controlled, lawful, consented,
  nonidentifying staged material and a physical device. Follow PHONE_TEST.md
  click-by-click; no public traffic collection or unauthorized third-party
  media. Mark NOT MEASURED until genuinely performed. Any recognition accuracy
  figure must come from a valid independent P6 evaluation protocol with actual
  authorized observations; published mAP, synthetic outcomes and UI tests are
  not accuracy. Do not promise universal recognition or "<3%" error.
- Run exact candidate APK build, host tests, lint, applicable Room and device
  tests, then verify reports, APK signature/SDK/hash and archive integrity.
  Never count compilation as device execution. Capture actual emulator UI
  screenshots only using empty/synthetic test records, not fake operational
  counters or user photos.

## 6. Final report and handoff
- Commit hash list per verified step; report exact tested tree, APK artifact,
  test counts (failures/skips), actual screenshots and measurement method.
- One-line status for each out-of-scope item and every pending gate; do not
  present any deferred field as functional.
- Owner-only decisions: rights and model artifact clearance, authorized
  nonidentifying staged video/independent ground truth, physical phone test
  and approval before any deployment or schema change.
- Continue independent eligible work if a gate blocks recognition. Provide
  actual verified partial candidate and remaining gates, never fake complete.
