# V1 feature and evidence audit

Latest known successful phase-3 [CI](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52626774611):
commit 91d7c7f81853c7b85d16bb7b353355d1e1a91291, 214 host tests,
0 failures/errors/skips, Lint, debug APK and 25 actual synthetic emulator tests.
Commit 03e45bddf03d28d32337e6050b5de9471af9a4f7 changed only docs/Python;
[CI](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52628235966)
214 unit, 19 data and 18 benchmark tests, Lint/build passed.
Phase-4 UI commit bcd030fad08fdc40c9a2d6f6860cbceb0e262b29:
[CI 52629425702](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52629425702)
passed 214 host tests, 27 executed emulator tests, Lint and APK; 20 actual PNGs
were downloaded and independently checksum-verified against MANIFEST.
Visual review (320×640) identified clipped horizontal tabs, light-system-bar
contrast, report/edit screenshots obscured by IME and dashboard captured while
counts were still loading. UX corrections are in progress on claude/complete.

| V1 gate | Evidence / status |
|---|---|
| Input and decode | 6 abstract clips, 1,000 frames decoded on host and emulator; synthetic metadata/rotation/VFR/resume tests. Physical phone and 10-minute test NOT MEASURED. |
| Plate box/crop | Existing whole-frame video rectangle and paired crop verified synthetically; camera whole-frame derivative correction is in the new candidate; must pass tests. Normalized persistent coordinates not present in Room observation v6: BLOCKED_SCHEMA. |
| One passage, best frame | Existing bounded geometry-based synthetic session tests and no same-text merge; complete/partial and confidence-ranked winner. True sharpness/size scoring, short pass, misses, configurable window and real inference accuracy NOT MEASURED/UNVERIFIED. |
| Review and export | Local pending/confirmed/rejected, explicit selection and paired evidence; strict snapshot validation must reject changed reviewed data. Never claim transport/server compatibility. |
| UI | Operational menus only by default; phase4 20 screenshots verified; visual issues above, no fake data. |
| Model, accuracy | NO-GO pending LICENSE_DECISION and controlled evaluation. Pinned file not present in default APK. |
| Inference latency budget ≤80 ms, peak RAM ≤300 MB | NOT MEASURED on physical mid-range phone. |
| 10-minute resilience, process death recovery | NOT MEASURED; existing one-minute synthetic decode not enough. |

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
| Dashboard route and four counts | Room reads; navigation verified, screenshot loading state needs better waiting. |
| Dashboard start/review/history shortcuts | Navigation tested; no implicit capture. |
| Input file picker | File metadata, synthetic decode, pause/resume/cancel, bad/changed input tested on emulator; SAF selection UI and physical permissions separately unverified. |
| Camera start/stop/zoom | Existing CameraX controls; explicit start button verified, actual camera/moving-source test NOT MEASURED. |
| Video sampling/evidence size | Choice state/navigate between Import and Settings checked; true model effect and process restart persistence unverified. |
| Report/history date start/end | Invalid range emulator verified and inclusive date/time host tests; source registration date, not capture date. |
| Plate/category/address/status filters | Host filter tests; plate negative search tested on emulator; no real records. |
| Card checkboxes/select/clear | Explicit-selected-only host tests; no empty=all. |
| Detail correction/reject/reopen | Actual synthetic UI operations passed. Approval requires paired selected observation and metadata; stale snapshot regression added, candidate tests pending. |
| CSV/XLSX/ZIP | Host synthetic workbook/image/ZIP checks; no complete live SAF destination test on physical device. UI disabled for incomplete records verified. |
| General theme light/dark/system/schedule | Actual persistence tests on emulator; status bar contrast fix proposed. |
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
wholesale merge. New end-to-end fake-recognizer UI path and phone performance
remain pending, not completed by existing synthetic Room/decoder tests.

## Phase evidence ledger (branch candidate)
- P1/P2 phase4 baseline bcd030f: 214 host +27 emulator, 20 verified PNGs; build/Lint green. New compact-navigation/IME/contrast checks require fresh candidate CI.
- P3 current candidate: full camera outline and atomic stale-review/selection guards implemented with synthetic regressions; tests pending. Sharpness/voting, normalized stored bbox, short-pass and long-device budgets not validated.
- P4 existing synthetic decoder/Room and export tests cover component workflow; a single test-only fake-recognizer full SAF flow still pending.
- P5 phase4 actual emulator navigation and screenshots green; new branch audit pending. P6 real accuracy and P7 physical device test NOT MEASURED.

UI references (not copied): [Android compact navigation](https://developer.android.com/develop/ui/compose/components/navigation-bar),
[Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3),
[Window insets](https://developer.android.com/develop/ui/compose/system/insets-ui),
[Google Drive scanning workflow](https://support.google.com/drive/answer/3145835).
The new candidate makes primary input/review/home immediately visible and
secondary menus explicit; puts start action above stats; groups export and settings
controls in compact rows; handles insets, keyboard and light-system-bar contrast.
No external app, cloud sharing or network controls are added.

P4 candidate: `SyntheticV1FlowTest` uses actual Android decode and test-only
opaque synthetic readings, then real evidence persistence, explicit human
correction/approval, and readback of CSV/XLSX/ZIP. It never runs the model.
The test-only ten-minute blank H.264 fixture (320×180, 10 FPS, 6,000 frames)
was generated from a solid gray source and independently decoded on host;
SHA-256 `8f56f3565716306fcd6906b084dda9d9dfc22ba48e0f1bfc15d6360749f1a930`.
Android emulator decode and new end-to-end instrumentation are pending.
This is not a measurement of mid-range physical device RAM or inference.

V1 cleanup candidate removes unreachable demo route definitions, sample record
repository and fake project/violation/detail screens from MainActivity entirely.
No operational destination removed. The older standalone experimental pipeline
classes are not the actual user entrypoint; they require separate dependency
audit before any deletion. Debug model gate and legacy optional lock remain
unchanged; no new out-of-scope function.
