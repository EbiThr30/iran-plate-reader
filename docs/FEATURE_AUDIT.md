# V1 feature and evidence audit

Baseline ea18ef079f33995ed594468f61a9e6971357deb1.
[CI 52633841677](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52633841677)
passed 218 unit, 29 executed synthetic Android instrumentation, 19 dataset + 18
benchmark tests, Lint and debug APK. Twenty actual disposable emulator PNGs were
independently checksum/dimension verified.
[main CI 52636154166](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52636154166)
also passed. No actual model, public-street material, physical phone or accuracy claim.

## Verified second engineering wave
Commit aa58858928352b4c089652d2f733f805201078be, [CI 52718278438](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52718278438), retry after transient Kotlin dependency resolution: 234 unit tests, 0 failures/errors/skips; 31 executed synthetic Android instrumentation, 19 dataset +22 benchmark tests, Lint and debug APK. Twenty PNGs independently verified. Exact generated Room v8 schema artifact checksum verified; v6 differs only by four nullable REAL bbox columns.
- Decoder-only emulator: generated 600-second gray clip, 6,000 delivered frames, interruption at 300, 5,700 resumed, 12,299.58 ms elapsed incl replay; 2.04993 ms per delivered frame; sampled app PSS peak 78,279 KiB (62 samples). These numbers are NOT inference or physical-phone measurements.
- The next branch revision 94385da includes further independent reviewed changes. [CI 52721237227](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52721237227) passed the host APK/Lint, 245 unit tests (0 failures/errors/skips), 27 benchmark + 19 dataset and local-agent tests; 31 executed emulator tests and 20 screenshots. Decoder-only repeat 6000 frames: 16,409.61 ms total, 2.73493 ms/frame and sampled peak PSS 76,898 KiB; physical phone and inference NOT MEASURED. Model contract and runtime workflows explicitly blocked/skipped model acquisition and execution. The emulator-verified [debug candidate APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52721237227/artifacts/18229470074) contains a raw APK SHA256 manifest. Further staged review integrity / export safety / dashboard / decoder restoration work is pending exact candidate CI.

| V1 gate | Evidence / status |
|---|---|
| G1 Model | PARTIAL/BLOCKED: pinned bounded SHA, private temp/atomic replace, debug-only picker/status and probe remain gated before any model file access; explicit pinned input/output metadata shape/class validation and synthetic unit tests passed; actual model execution blocked. LICENSE_DECISION PENDING, actual model and accuracy NOT MEASURED. |
| G2 Passage, best frame | PARTIAL: geometry + 1.5 s, valid/partial/blank rank then confidence, serial session and frozen human decisions; bounded sharpness/area/confidence evidence score for equivalent already-associated outcomes passed host tests; no new cross-passage association or OCR voting. Preserve distinct same-text passages. Real fast-pass tolerance NOT MEASURED. |
| G3 Plate box/crop | PARTIAL: video/camera full-frame burned rectangle, independently unmodified crop, paired evidence/atomic review tests green; normalized bbox persistence, v6→v8 migration and disk reopen/export passed synthetic instrumentation; legacy coordinates remain unknown and v7 proposal retained. Actual process death NOT MEASURED. |
| G4 Evaluation | PARTIAL: precomputed synthetic frame metric and opaque passage evaluator green; no app preprocessing or real model eval, actual accuracy and condition metrics NOT MEASURED. |
| G5 Stability and performance | PARTIAL: configurable 100/200/500ms video, hardcoded 500ms camera with KEEP_ONLY_LATEST, serial video, cancel checkpoint; actual emulator decoder-only 6000 frames and decoder-recreation checkpoint green with elapsed and sampled PSS above; durable recognition session process-death and physical-phone inference/RAM unmeasured. |
| Review and export | WORKS (synthetic): local explicit pending/confirmed/rejected, selection, paired evidence, stale snapshot rejected transactionally. No server compatibility claim. |
| UI | WORKS (synthetic): compact navigation and IME/contrast, dashboard awaits counts, 20 verified PNGs; demo routes removed. |
| Physical phone | NOT MEASURED: inference latency ≤80 ms, peak RAM ≤300 MB, model/permission/device acceptance. |

## Deferred / out of V1 scope
- RTSP/network cameras: not implemented, no endpoints reused.
- GPS: provenance/schema and consent contract not cleared; no storage or export.
- Accounts/application lock: previously optional local credential lock; parked
  as outside V1 acceptance, no expansion or security guarantee.
- Automatic violation decisions: prohibited by manual review contract.
- Vehicle detection/classification: not part of plate-only V1.
- Watchlists, police/server submission, automatic sending: excluded.


## Control-by-control status (actual tests; no inferred functionality)

| Menu/control | Evidence and status |
|---|---|
| Dashboard route and four counts | Room reads; navigation and loaded-zero screenshot state verified. |
| Dashboard start/review/history shortcuts | Navigation tested; no implicit capture. |
| Input file picker | File metadata, synthetic decode, pause/resume/cancel, bad/changed input tested on emulator; SAF selection UI and physical permissions separately unverified. |
| Camera start/stop/zoom | Existing CameraX controls; explicit start button verified, actual camera/moving-source test NOT MEASURED. |
| Video sampling/evidence size | Choice state/navigate between Import and Settings checked; true model effect and process restart persistence unverified. |
| Report/history date start/end | Invalid range emulator verified and inclusive date/time host tests; source registration date, not capture date. |
| Plate/category/address/status filters | Host filter tests; plate negative search tested on emulator; no real records. |
| Card checkboxes/select/clear | Explicit-selected-only host tests; no empty=all. |
| Detail correction/reject/reopen | Actual synthetic UI operations passed. Approval requires paired selected observation and metadata; stale snapshot regression and transaction guards passed. |
| CSV/XLSX/ZIP | Host synthetic workbook/image/ZIP checks; no complete live SAF destination test on physical device. UI disabled for incomplete records verified. |
| General theme light/dark/system/schedule | Actual persistence tests on emulator; status bar contrast/insets updated and actual screenshots verified. |
| Violation catalog | Actual synthetic add/replace/deactivate on emulator; manual labels only, no automatic decision. |
| Input source status | Real permission and hardware display; network/GPS explicit unavailable. |
| Model refresh/picker | Absent state and refresh verified, pinned-file checks existing. No weight or real inference. |
| About/license | Actual license expand/collapse navigation verified. |
| Account/lock | Prior optional local lock; parked outside V1. State unit tests, physical credential flow unverified. |

## Upstream review
Fetched kilo/continuous-dev f44da252d12a6db8ecea9a8e51b613fc3228435d; common
base e200205. Reviewed unmerged test/mapper/export and benchmark changes.
Main already has paired-image mapping, streaming ZIP and ownership checks;
root keeps its newer implementations. Kilo's unused pipeline change is
not the operational path. External-camera work is outside V1. Retain the
invalid-reading regression idea and only verified compatible changes, no
wholesale merge. Synthetic fake-outcome decode/review/export integration now passed; full UI SAF flow and phone performance remain pending.

## Phase evidence ledger (verified baseline)
- P1/P2 build, Lint, compact navigation, insets, count loading and IME screenshots green.
- P3 full camera/video outline and atomic stale-review/selection guards green.
  Bounded evidence quality and v6→v8 bbox migration green on synthetic tests. Real voting/short-pass inference acceptance remains pending.
- P4 SyntheticV1FlowTest green: real Android decode with test-only opaque fake outcome,
  paired evidence, manual correction/approval, and CSV/XLSX/ZIP readback. Does not
  run actual inference or exercise SAF selection.
- P5 31 actual emulator tests and 20 screenshots green in CI 52718278438.
- P6/P7 real accuracy, runtime inference, physical phone and RAM NOT MEASURED.

UI references (not copied): [Android compact navigation](https://developer.android.com/develop/ui/compose/components/navigation-bar),
[Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3),
[Window insets](https://developer.android.com/develop/ui/compose/system/insets-ui).
Primary destinations and secondary menus visible; export/settings controls compact.
No external app, cloud sharing or network controls added.

The test-only ten-minute blank H.264 fixture (320×180, 10 FPS, 6,000 frames)
is generated from solid gray by the CI fixture script, counted/validated on host
and decoded on emulator. Its former tracked binary was removed. Ten historical
synthetic test videos remain; no new videos are committed. This is not a
measurement of mid-range device RAM or inference. No actual plate imagery, model weights, secrets or credentials.

The V1 cleanup removed unreachable demo route definitions, sample record
repository and fake project/violation/detail screens from MainActivity entirely.
The older standalone experimental pipeline classes are not the operational path:
they call each other; the processor predicts twice and uses empty QualitySignals.
Do not wire or delete them without a dependency audit. Legacy optional lock unchanged. Model gate subsequently hardened (see below).

## UI redesign and independent regression review
7d9eafb CI 52722629649: 255 unit tests with no errors/failures/skips, 46 Python
and Lint/build passed; 37/38 instrumentation, one catalog action timed out and
15/20 screenshot files (not acceptance). 16c73b3 strengthens the real editable
text, IME handling, button, persisted catalog row and UI assertions; exact new
CI 52725133313 had host success and emulator verification pending at staging.
The parallel UX wave groups existing Persian menus, controls, status and
review/export panels; no new model, data, schema, external/recognition behavior
or copied Linux controls. See LINUX_ANDROID_UI_FIELD_AUDIT.md. Independent code
review found pending SAF permission ownership bugs; cancellation/supersession
and failed restored-source cleanup are fixed with 3 synthetic regression cases.
The actual new Android screenshots, integrated tests and physical phone/model
acceptance remain pending; do not treat static checks as execution.


## Current verified candidate (2026-12-30)
[5e1b8ef52b10a653778061ee76d1f7da053457eb](https://github.com/EbiThr30/iran-plate-reader/commit/5e1b8ef52b10a653778061ee76d1f7da053457eb)
[CI 52728671072](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52728671072):
256 unit tests (0 failures/errors/skips), 41 executed synthetic Android
instrumentation tests (all passed), 19 dataset + 32 benchmark Python tests,
local-agent checks, APK build, Room schema check and Lint all passed.
Twenty actual emulator PNGs were independently verified against their
manifest (SHA-256 and 320×640 dimensions) and visually inspected.
The model-contract and runtime workflows explicitly skipped actual model tests:
license status PENDING. No model artifact was accessed or enabled.
- [Emulator-verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52728671072/artifacts/18231473349)
  raw SHA-256: `457feaf777e7ad59457458f817068a9a8053e3af3630446f41df06f5ad8e1c58`;
  host and emulator logs agree. This APK does not perform real recognition.
- [Actual UI screenshot archive](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52728671072/artifacts/18230804870).
- Synthetic blank video decoder-only: 6000 delivered frames, 300 replayed,
  5700 resumed, 17904.72 ms elapsed, 2.98412 ms/frame, sampled app peak PSS
  75300 KiB (62 samples). Inference time, physical-phone RAM, real process
  death recovery and real accuracy are all NOT MEASURED.
- 6b51625 adds fixtures-only aggregate diagnostics; all actual acceptance
  remains BLOCKED. ff9133d prevents model staging/picker/runtime activation
  while rights are pending; 5e1b8ef restores visible report guidance and test.
- No main update. No external model/data download or activation. The
  remaining gate is independently documented artifact/data rights and a
  controlled lawful validation plan, then measured phone acceptance.
