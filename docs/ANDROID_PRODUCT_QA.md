# Android product team QA — frozen offline V1

> **Superseded for current status:** owner risk acceptance was signed 2026-12-31
> for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This product-branch record preserves the
> pre-activation state. See `LICENSE_DECISION.md`, `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

Starting integration revision: 721afe328ec4f6064798299af68abab7e578bd3f.
Product branch: team/android-product. Model/benchmark ownership is separate.
No main update, force-push, model activation, network/location collection or
new identification capability. AGENTS.md is absent in this tree; the current
user scope, AGENT_PROTOCOL.md and NEXT_ACTION.md govern the work.

## Baseline and control inventory

The verified previous candidate 5e1b8ef / CI 52728671072 has 256 unit,
41 synthetic Android and 51 Python tests, build/Lint/schema green, and 20
independently verified actual emulator PNGs. The 721afe3 docs-only baseline
host CI 52731282141 also passed. Product branch creation CI 52741341729 is
separate. On current checkout, local Python 19 dataset +32 benchmark tests
passed; SDK/ADB/KVM unavailable locally. New Android changes require hosted CI.

| Screen or path | Existing verified evidence / remaining limitation |
|---|---|
| Dashboard, navigation, counts, start | OperationalScreensAuditTest and DemoNavigationTest; no fabricated counts. |
| Import metadata, decoder, pause/resume/cancel, errors | VideoImportViewModelTest, VideoMetadataReaderTest, VideoFrameDecoderTest; app-private source grants; physical SAF flow unmeasured. |
| Explicit camera preview and stop | CameraPreviewStatusTest and visible entry/exit controls; physical permission, camera and lifecycle unmeasured. |
| Review groups, date and record filters, history | RoomBatchScreenTest, RoomBatchFilterTest, ReviewPageTest and operational captures; source registration date explicitly labeled. |
| Local manual edit, reject, reopen, approve | RoomBatchRepositoryTest, EvidenceBoundsPersistenceTest and synthetic flow; approval requires valid distinct paired evidence. |
| Full frame and crop preview | Private bounded decode, normalized geometry, disk reopen and synthetic ZIP checks. Missing/corrupt evidence not usable. |
| Report selected-only CSV/XLSX/ZIP | ZipExporterTest, StagedFileExportTest, SyntheticV1FlowTest, PlateSessionTest. No implicit all selection. Staging capped; partial provider failure cannot guarantee rollback. |
| Settings and about | ThemeSettingsTest, DemoNavigationTest, OperationalScreensAuditTest; session-only video settings; catalog manual only. |
| Model, unsupported capabilities | Owner-enabled personal/non-commercial path; truthful status, user-installed SHA-verified model, no bundled weights; accuracy NOT MEASURED. No new model changes. |
| Physical phone and release | NOT MEASURED; phone plan in PHONE_TEST.md; debug candidate only. |

## Verified-by-code defects / targeted improvements (new CI required)

- Installation README contradicted the pre-activation model-gate wording; current docs describe owner-enabled personal use with a user-installed, SHA-verified model and no bundled weights.
- CI emulator gate had no independent product branch path. Allow only the
  named product branch with the existing explicit smoke-commit marker; keep
  all host prerequisites and existing branch conditions.
- Export followed a symlink which private review rejected; reuse the private
  regular-file/no-follow read and add a host synthetic sentinel regression.
- Export accepted marker-only locally damaged JPEG after human approval;
  recheck bounded file decodability/dimensions before opening target.
  Tests corrupt one owned synthetic crop and assert no CSV/XLSX/ZIP target
  opens; restore original fixture and verify unchanged record. Recheck
  decodes sequentially, recycles bitmaps; adds CPU at export, not capture.
- Malformed saved theme strings/types could throw on startup; safe in-memory
  fallback without rewriting preferences on read. Explicit save repairs known
  keys only. Pure and Robolectric persistence regressions.
- Input card now explicitly describes the owner-enabled model status and SHA requirement, not merely a missing file.
- Review status selected state, headings and status announcements are exposed
  through accessibility semantics. Existing operational route tests are
  strengthened; stress tests use synthetic 200% local font-scale/viewport,
  not a claim about physical font settings or TalkBack.
- Recreation checks session-only video option retention; durable process
  death recovery is not inferred.

## Acceptance

Use hosted Android CI with [emulator-smoke] on the product branch. Verify
actual host test counts, no failures or skipped tests in expected suite,
Lint/schema and APK build; synthetic Android suite, screenshot manifest,
matching host/emulator APK SHA and blank-decoder benchmark. Real model,
accuracy, battery, hardware camera, Android system font and TalkBack,
physical SAF, and actual process death remain NOT MEASURED. No unsupported
model or data path is enabled. Reproduce any failure without weakening
the assertions. Record exact tested revision and results after CI.

Branch audit: see BRANCH_INTEGRATION_AUDIT.md for all ten exact branch
tips and safe selected adaptations. Initial product CI 52742282650
compiled APK but failed test compilation due to unsupported DpRect
width/height in the new UI assertions. Edge subtraction preserves
the measured bounds assertions. The new smoke run is required; do not
report product-branch acceptance until seen.

## Database contention follow-up

Product candidate 6eec47d, CI 52743265440: APK, schema, Lint, 266
unit tests with no errors/failures/skips, 51 Python and local-agent
checks passed. 39/42 emulator tests passed. Three operational screen
tests failed: two exact zero-count waits and a SQLite BUSY transaction
failure during synthetic fixture write. No screenshot archive accepted.
The new patch removes the dashboard's write-reserving read transaction
in favor of one aggregate SELECT (same four real counters); ordinary
healthy opens avoid trigger DDL while missing-trigger repair remains.
The local UI routes reuse a process-owned Room handle instead of closing
a database while a composition's work may be unwinding. Independently
opened synthetic test handles continue to close even if cleanup fails.
Desktop SQLite verified empty/mixed counts and consistent committed read
during a concurrent writer; this does not prove Android resolution.
Existing tests retain all zero/one/count assertions and independent
writes. Added mixed status snapshots, missing-trigger repair and actual
synthetic review-screen removal/remount check. Exact new emulator CI
required. Do not merge this candidate before tests pass.
