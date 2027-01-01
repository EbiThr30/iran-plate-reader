# Project status

## Current reconciled engineering baseline (2026-12-31)

The current owner-personal offline Android candidate is **implemented and synthetically verified**, not a mock-only foundation and not a production-ready plate reader. At exact integration commit `3ca6947f54bed05e79034106308251fafe0d74d1`, [Android CI 53050916908](https://github.com/EbiThr30/iran-plate-reader/actions/runs/53050916908) passed 356 JVM tests, 63 synthetic app/JNI tests, 14 database instrumentation tests and 24 actual screenshots. Separately, the pinned real model executed successfully on host Java ONNX Runtime 1.32.0 and 1.22.0; this is not physical Android inference or independent field accuracy. New changes require fresh exact-SHA validation.

The app has actual camera/video processing, bounded plate/glyph recognition, review/evidence and selected local CSV/XLSX/ZIP export. It does not have verified independent whole-vehicle identity or commercial/operational clearance. Owner personal-only activation remains in effect; upstream weight/data rights and physical Samsung S21 + second-device acceptance are still unverified. Read [Current engineering status](docs/CURRENT_ENGINEERING_STATUS.md), [Field readiness and architecture](docs/FIELD_READINESS.md), and [Next actions](docs/NEXT_ACTION.md) for active evidence and remaining gates.

Everything below is preserved as **historical** dated material; it is not the current gate, branch, runtime, feature or test status. Do not merge old bundles or reuse historical APKs for current acceptance.

## Historical: full integration complete — 2026-12-28 21:30

All integration branches merged to `claude/finish`. Working tree clean.
**All tests pass. Full build (test + assembleDebug) succeeds.**

### All branches now merged

- **claude/ui-workflow** — Added real UI screens (Dashboard, ImportVideo, Results, History, Settings, About, VehicleDetail, Export, Processing, ModelManager)
- **claude/media-pipeline** — RecognitionPipeline with PipelineFrameProcessor
- **claude/review-export** — RoomBatchScreen with review/export

### New UI screens added (claude/ui-workflow)

- `DashboardScreen` — Entry point with live camera and video import options
- `ImportScreen` — Video file selection with SAF picker
- `ResultsScreen` — Batch review with filter/select/deselect all
- `HistoryScreen` — Past projects/batches with review counts
- `SettingsScreen` — Theme mode (system/light/dark/scheduled) with schedule times
- `AboutScreen` — App version and info
- `VehicleDetailScreen` — Plate details with approve/reject actions
- `ExportScreenHost` — ZIP export via SAF
- `ProcessingScreen` — In-progress processing view
- `ModelManagerScreen` — Model status and selection

### Build verified

- Offline build: **test + assembleDebug SUCCESSFUL**
  - 117 actionable tasks
  - JVM tests: 0 failures/errors
  - Debug APK built

### Remaining gaps (v1 incomplete)

- P4 gate still NO-GO: model weights user-installed (DEBUG only), no licensed
  evaluated weights or authorized dataset in repo.
- Device testing: Instrumented tests last verified on API 36.1 emulator (22 app
  + 5 DB passed). No physical-device acceptance yet.
- OCR grammar: `core:ocr/PlateParser` is draft; passenger-only default, not full
  Persian plate type grammar wired to recognition path.

## Historical foundation update — 2026-12-20

This dated update superseded earlier implementation and verification claims at the time.
The app is **not yet a working plate reader**.

- Bounded common camera/video frame-source adapters, conservative temporal
  fusion, and a Room v4 batch/review schema have been developed. The adapters
  are not connected to recognition or review; Room migration tests passed on
  an isolated emulator, not on physical hardware.
- A ZIP/XLSX foundation passed synthetic JVM tests and independent ZIP/workbook
  reading. Its evidence mapping is supplied explicitly by the caller, source
  time/type remain unavailable, and Android export is not connected or proven.
- Sample result routes are gated by a DEMO build flag; a camera preview and
  zoom control are under verification and have not been tested on hardware.
  Camera telephoto selection, pause/lifecycle acceptance and actual OCR are not
  complete.
- An initial isolated emulator attempt timed out. A separate API 36.1 x86_64
  emulator subsequently booted: all 22 current app instrumentation tests and
  all 5 Room instrumentation tests passed. This is not physical-device or
  camera hardware acceptance.
- Current host verification passed: 39 app, 6 database and 25 export tests;
  debug and unsigned release APKs built. Release `DEMO` is false. These results
  do not prove camera hardware or Android end-to-end behavior.
- P4 remains NO-GO: no licensed and evaluated plate models or authorized
  labeled dataset. No real recognition accuracy is claimed.

## Product scope update — 2026-12-20

The latest user request supersedes earlier demo-scope decisions. Both live
phone-camera and selected-video sources, a shared on-device recognition
pipeline, manual batch review, and evidence ZIP/XLSX export are required for v1.
Manual violation classification is not automatic detection or a legal decision.
See [docs/SCOPE_REGISTER.md](docs/SCOPE_REGISTER.md). The implementation
assessment below remains a snapshot and must be read with current test evidence.

## Historical assessment — 2026-12-20

This assessment took precedence over the older historical snapshots below at the time. The
repository is a foundation and mock-UI prototype, not a working plate reader or
an end-to-end demo. The current v1 scope is described in
[docs/SCOPE_REGISTER.md](docs/SCOPE_REGISTER.md).

- Persian RTL mock screens, video selection and initial decoding controls exist.
  Results and review screens use sample data; the real export UI is disabled.
- Recognition contracts and fakes, draft plate parsing and temporal fusion,
  Room/review foundations, and CSV/XLSX/ZIP writers exist but are not wired into
  an actual video-to-reviewed-result-to-export workflow.
- P4 is **NO-GO**: the dataset manifest contains no recordings, the model
  manifest and model directories contain no model weights, and no authorized
  real-data evaluation or cleared weights are documented. Synthetic tests do
  not establish recognition accuracy.
- Persisting evidence, end-to-end review and deletion, model inference,
  vehicle/plate detection and tracking, real OCR and app-connected export
  remain incomplete. Live camera and manual violation workflows are required
  for v1 but are not completed production features.
- Previous JVM/build checks succeeded; the instrumented-test evidence is
  conflicting. A historical report says 15 of 21 emulator tests passed, while
  a locally saved 21-test XML reports zero failures. Their precise relationship
  to each other and to the current revision is not established. Rerun on a
  safely available emulator and on real devices; see [TEST_REPORT.md](TEST_REPORT.md).
- The existing debug APK predates the latest fusion change and is not proof of
  current app behavior. No tests or builds were run in this documentation audit.

Next: verify device regressions and connect a clearly labeled synthetic demo;
in parallel obtain a permissioned, representative dataset and evaluate
license-cleared models. Do not present either the demo or synthetic benchmarks
as real recognition. Resolve retention, deletion, security, accuracy and
device-performance acceptance criteria before production release.

## Historical snapshots

The dated notes below preserve earlier work and can contain superseded scope,
test availability, implementation status and next-step claims. Use the current
reconciled engineering baseline at the top and [current engineering status](docs/CURRENT_ENGINEERING_STATUS.md) for present test and scope status.

## Wave 1 implementation — 2026-12-19

- Implemented domain recognition contracts and fake implementations for demo use.
- Implemented bounded engineering worker, independent reviewer and persisted
  human approval workflow.
- Extended Room entities to include violation, address and GPS review fields.
- Added pure batch selection/filter/count logic and review ViewModel foundations.
- Added a real ZIP archive writer with CSV, JSON, XLSX, README, session metadata
  and per-record evidence placeholders.
- P4 remains NO-GO: no authorized dataset or license-cleared model weights.
- Device verification remains blocked by no connected device or emulator.

## Wave 2 integration — 2026-12-19

- Platform worker, independent reviewer and human approval flow pass one
  persisted end-to-end integration test.
- Android review edits, approval and ZIP report/evidence creation pass an
  integration test.
- Device test plan is documented but not executable without Android hardware
  or an emulator.

## Fresh audit — 2026-12-19

## Fresh completion check — 2026-12-19

- Android full JVM-test, lint and debug-assembly run passed.
- Engineering platform and dataset suites pass.
- P4 remains NO-GO because no authorized dataset or licensed model weights
  are available.
- Real device and instrumented UI checks remain blocked by lack of hardware.

- Android JDK 17 baseline build, unit tests and lint pass with JDK 17 and the
  local Android SDK.
- No Android device or emulator is connected; instrumented and live-device
  behavior remain unexecuted.
- The repository is on `main`, 11 commits ahead of `origin/main`, with no
  uncommitted source changes at audit start.
- 19 dataset-tool tests pass on synthetic fixtures; no authorized labeled
  dataset is present.
- The synthetic benchmark passes but is not model evaluation.
- Ollama is available with two small local models and actual local generation
  was verified. This does not satisfy P4.

Phase 1 mock UI implementation is in place; Android UI execution and visual
verification remain blocked by the absence of a device or emulator. The current
A–E foundation wave is complete; the next wave has not been started, as
requested. See [TEST_REPORT.md](TEST_REPORT.md). The earlier P0–P12 terminology
below records historical work and does not override the current phase plan in
[ROADMAP.md](ROADMAP.md).

## Current foundation wave — Tracks A–E

The requested A–E foundation wave is implemented and its available build,
lint, JVM and Python checks pass. The next wave has not been started, as
requested. Android UI and Room migration instrumentation tests compile but
remain unexecuted because no device or emulator is available.

- **A — Domain/common:** typed project, track, observation, result and export-job
  models; source timestamps/metadata; result/error and dispatcher contracts;
  redacting logging.
- **B — Database/media:** Room v2 entities, DAOs, mappers, v1 schema fixture and
  1→2 migration; incremental frame-stream and metadata-extractor interfaces.
- **C — UI:** Persian RTL demo screens, theme preferences and mock data; not a
  production processing UI.
- **D — Evaluation/license:** offline metric harness and candidate license
  screening. Synthetic fixtures only; real evaluation and candidate clearance
  remain blocked.
- **E — Export:** fixed CSV/XLSX column, BOM, timestamp and selected-evidence
  contracts only; no export writer.

- Project: Iranian Plate Reader (Android)
- Version: 0.1.0 (P1 demo, P2/P3 foundations, A–E contracts in progress)
- Spec basis: v1.0 + v1.1 + v1.2 overrides
- Current phase: **P1 implemented, device verification pending**; independent P2/P3 work preserved
- Approved versions: Temurin JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime 1.32.0, compileSdk API 37 minor 1 / targetSdk 37, minSdk 29 draft
- Target devices: undecided
- applicationId: temporary `com.example.iranplatereader` (must change before P12)
- Data policy: ADR-0003 proposed; encryption choice awaits client approval
- Placeholders still undecided: accuracy targets, latency, peak RAM
- Compile API is 37 minor 1 to satisfy Compose 1.13.1; targetSdk remains 37. The app has a Persian RTL demo, video picker and initial frame-counting, preview and pause/resume controls. An opt-in phone-camera preview and frame timestamps have been added. Neither path has been executed on Android; no recognition exists. P3 has validation/splitting tools but no authorized labeled dataset. See [TEST_REPORT.md](TEST_REPORT.md).

## What this status means

The project is at the **foundation stage**, not an MVP: P0 is complete; P1 has
a demo UI awaiting device verification, and initial file metadata, dataset
tools, domain/database/media foundations and export contracts exist. No real
plate-processing workflow is implemented. Navigation, Android preference
persistence, video metadata reading and the Room migration test require device
execution.
A phase count is not a completion percentage:
the later model, persistence, export, and real-device QA phases carry substantially
more product work.

## Implemented code and placeholders

- `app/.../media` contains initial video import/decoding and camera-preview code;
  `app/.../theme` and `MainActivity.kt` contain the demo theme and screens.
  Android execution remains unverified.
- `data-collection/` contains dataset validation/splitting tools and synthetic
  tests, not an authorized dataset.
- `core/model`, `core/common`, `core/database`, `core/media` and `core/export`
  now contain foundation code/contracts. `benchmark/` contains an offline
  evaluator tested only with a synthetic fixture. `feature/` and most
  recognition/conversion tools remain placeholders. No model weights, real
  recognition pipeline, evidence persistence or export writer exists.
- P2 media code now includes source fingerprints, stall guards, resume stores,
  checkpoint guards and lifecycle changes, but remains device-unverified.
- P3 dataset tooling passes synthetic validation and split tests; no authorized
  labeled dataset exists.
- P9 mapper and migration foundations advanced, while production officer-review
  persistence remains incomplete.
- P10 dependency-free CSV/XLSX foundations and evidence association exist, but
  they are not integrated with a complete project/review/export workflow.
- [TASKS.md](TASKS.md) lists the outstanding deliverables for every phase;
  [TEST_REPORT.md](TEST_REPORT.md) distinguishes executed checks from test code
  that has only been compiled.

## Remaining work and gates

- **Device verification:** execute P1 UI and Room migration instrumented tests
  when a device is available. The current A–E wave is otherwise complete; do not
  treat APK compilation as device-test acceptance.
- For existing P2 foundations:
  execute P2 instrumented tests and real-device camera checks;
  complete verified source identity, durable resume and live-camera processing.
- **P3:** complete a permissioned labeled set and audited split/condition
  statistics; tooling and synthetic tests alone do not satisfy acceptance.
- **P4:** evaluate models, licensing and conversions on that set; the GO/NO-GO
  gate is mandatory before model integration.
- **After P4 GO:** P5–P10 detection/tracking, plate OCR, temporal fusion,
  production Room/review integration, then export. Current Room and export
  modules are foundations only. P4 NO-GO requires a documented fallback decision.
- **Release work:** P11 optimization and QA on at least two real devices; P12
  release candidate and privacy/license/user/developer documentation.

Before the affected later phases, resolve target devices and final minSdk, approve
the data-retention/encryption proposal before P9, agree performance/accuracy
targets after measurement, and replace the temporary applicationId before P12.
See [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md) for the next-agent
reading order, local build setup, verification commands, and engineering rules.

## Legacy system references — scope updated

The user requested the capabilities shown in legacy-system photos and video:
Android first, later PC (Windows and/or Linux), offline-first, with video-file
input and live phone-camera capture. External multi-camera RTSP is deferred.
The officer decides violations and assigns codes in batches. The requested
output is a manually saved/shared ZIP of text and images; the exact text schema
is unresolved. Agreed changes are recorded in [docs/SPEC_v1.2.md](docs/SPEC_v1.2.md).
See [docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
