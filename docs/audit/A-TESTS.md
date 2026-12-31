# A-TESTS static audit

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This audit preserves the pre-activation
> inspection. See `LICENSE_DECISION.md`, `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

Audited source revision: `959169950242650b681e873b099ffb711c70f4de` on
`wp/a-tests`. Scope: tracked JVM, Roborazzi and Android instrumentation sources,
their configuration, test plans and checked-in evidence. This is static
inspection, not execution: no Gradle, device, emulator or test was run for
this audit. A test's existence is not a result.

Scope correction: the user's current master prompt makes
`docs/SPEC_v1.1.md` the only active specification and mandates the screenshot
matrix below. `docs/TEST_PLAN.md:3-14` is a stub and includes later-scope
additions; it is not the scope authority. The roadmap separately requires
emulator screenshots and device acceptance
(`docs/MASTER_ROADMAP_v2.md:5-13`). Live camera, violation/enforcement,
batch workflows and extra v1.2 ZIP features are parked. Existing tests for
them are historical/out-of-scope context, not acceptance requirements. The
optional images/ZIP mentioned in v1.1 remain part of v1.1
(`docs/SPEC_v1.1.md:163-165`), distinct from those extra ZIP features.

For compact citations, `ScreenshotTests.kt` means
`app/src/test/java/com/example/iranplatereader/app/ui/ScreenshotTests.kt`,
`DemoNavigationTest.kt` means
`app/src/androidTest/java/com/example/iranplatereader/app/DemoNavigationTest.kt`,
`VideoImportViewModelTest.kt` means
`app/src/androidTest/java/com/example/iranplatereader/app/media/VideoImportViewModelTest.kt`,
and `RecognitionContractsTest.kt` means
`core/model/src/test/kotlin/com/example/iranplatereader/core/model/RecognitionContractsTest.kt`.

## High-priority misleading or insufficient checks

1. **Empty results screenshot is not results.** `ScreenshotTests.kt:56-60`
   clicks `nav_IMPORT` and captures `results_empty.png`. Navigation maps
   IMPORT and RESULTS to different screens (`app/src/main/java/com/example/iranplatereader/app/MainActivity.kt:192-194`).
   No empty-results state is set or asserted. A matching baseline can therefore
   verify the wrong page. Navigate to real results with an empty fixture, assert
   its title and empty-state semantics, and intentionally review a new baseline.
2. **Screenshot evidence lacks semantic or device assertions.** The six tests
   at `app/src/test/java/com/example/iranplatereader/app/ui/ScreenshotTests.kt:34-72`
   capture roots without asserting page title/state, contrary to the add-screen
   procedure in `docs/SCREENSHOT_TESTING.md:36-42`. The class uses Robolectric
   SDK 35 and one `w1080dp-h1920dp` configuration (`ScreenshotTests.kt:21-27`).
   The screenshot script's emulator portion only pulls whatever screen is
   visible, if an emulator is detected (`tools/run-screenshots.ps1:31-38`);
   it does not navigate, compare or assert an emulator image. The Roborazzi
   verify task is separate (`tools/run-screenshots.ps1:13-18`).
3. **Long-video and rotation test names overstate their oracles.**
   `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoFrameDecoderTest.kt:61-74`
   checks swapped preview dimensions, not pixel orientation; `:78-89` checks
   600 timestamps/count and monotonicity, but no memory bound or whole-file
   read behavior. Add asymmetric pixel landmarks and measured/observable
   bounded-memory behavior; a successful second decode after cancellation
   (`:37-46`) is indirect evidence, not a direct resource-leak measurement.
4. **Current Room migration is not exercised.** Both instrumentation tests
   explicitly migrate only 1 to 2
   (`core/database/src/androidTest/kotlin/com/example/iranplatereader/core/database/PlateReaderDatabaseMigrationTest.kt:21-38,70-93`);
   the database is version 3 and registers 2 to 3
   (`core/database/src/main/kotlin/com/example/iranplatereader/core/database/PlateReaderDatabase.kt:18,54-63`).
   Add populated 2-to-3 and chained 1-to-3 schema/data/foreign-key tests and
   actual DAO/repository persistence and process-recreation checks.

## Coverage matrix

Cells describe source coverage, not passing results. “Missing” means no
corresponding case found in the inspected JVM/instrumentation test sources;
it does not assert that a feature is implemented.

| Requirement | Existing source evidence | Missing / limitations |
|---|---|---|
| P1 navigation and theme (`docs/SPEC_v1.1.md:106-111`) | Demo routes, links and title checks in `app/src/androidTest/java/com/example/iranplatereader/app/DemoNavigationTest.kt:50-85`; light/system/dark/schedule activity recreation at `:88-150`; JVM schedule/storage checks in `app/src/test/java/com/example/iranplatereader/app/theme/ThemeSettingsTest.kt:10-41`. | Real process death, system theme changes and changes during actual processing remain unverified; activity recreation is not process death. Demo flow explicitly asserts real export disabled (`DemoNavigationTest.kt:81-85`). |
| P2 file metadata, PTS, corrupt, long, rotation, VFR (`docs/SPEC_v1.1.md:113-117`) | Android metadata `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoMetadataReaderTest.kt:12-27`; decoder/resume/VFR `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoFrameDecoderTest.kt:16-89`; corrupt/changed source and pause/cancel `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoImportViewModelTest.kt:24-121`; JVM replay/error cases `app/src/test/java/com/example/iranplatereader/app/media/FrameResumeTrackerTest.kt:11-30` and `core/media/src/test/kotlin/com/example/iranplatereader/core/media/VideoMediaTest.kt:13-72`. | Synthetic inputs only; rotation and memory oracles above. Actual SAF picker and permission revocation, positive restore across process death, varied codecs and real-world long/VFR/rotation files are not established. Missing permission rejection and resume-store round-trip (`VideoImportViewModelTest.kt:90-101,123-135`) are not a successful restart. |
| P4 model gate (`docs/SPEC_v1.1.md:125-133`) | Fake recognition contracts at `core/model/src/test/kotlin/com/example/iranplatereader/core/model/RecognitionContractsTest.kt:60-74`. | Authorized golden images, converted/reference logits and decoded strings with documented tolerances and model/device evaluation are not provided by fake contracts. Respect the gate decisions. |
| P5-P8 tracking, detector, parser, fusion (`docs/SPEC_v1.1.md:135-156`) | Fake fusion disagreement test `RecognitionContractsTest.kt:73-74`; contract checks `:14-59`. | Synthetic multi-vehicle occlusion, ID switches/fragmentation, detector golden images/benchmarks, per-type parser and ambiguous characters, exact-plate metrics, repeated and contradictory readings and same-reading separate vehicles require actual implementations and task-specific tests. Fakes are not recognition accuracy evidence. |
| P9 migration, repository, recovery, review audit (`docs/SPEC_v1.1.md:158-161`) | Room 1-to-2 test above; mapper cases `core/database/src/test/kotlin/com/example/iranplatereader/core/database/DomainMappersTest.kt:29-30,68-69,127-143`; fake review approve/reject `feature/review/src/test/kotlin/com/example/iranplatereader/feature/review/ReviewViewModelTest.kt:24-42`. | Migration to current schema, real DAO/repository transactions, process-death recovery, persistence/edit audit history and cross-record isolation through the actual UI/database path. The fake review test is not a persistence test. |
| P10 CSV/XLSX and optional images/ZIP (`docs/SPEC_v1.1.md:163-165`) | CSV escaping/BOM, XLSX XML and empty output `core/export/src/test/kotlin/com/example/iranplatereader/core/export/TabularExporterTest.kt:27-97`; tabular evidence partial failure `:140-176`. | Independent parser round trips for empty/ambiguous results, selected fields, SAF destination, timestamps, and actual optional image behavior. Extra v1.2 ZIP format and batch workflow tests are not acceptance criteria. |
| P11 real-device acceptance (`docs/SPEC_v1.1.md:167-170`) | Activity recreation tests above. | At least two real devices, performance/thermal evidence, airplane mode, low storage, backgrounding, process death, rotation, theme during processing and export interruption for the v1.1 video workflow; record device/API, commands, artifacts and outcome. |
| Cross-cutting privacy (`docs/SPEC_v1.1.md:9-14,24`) | Typed logger tests `core/common/src/test/kotlin/com/example/iranplatereader/core/common/RedactingLoggerTest.kt:10-35`; entity redaction `core/database/src/test/kotlin/com/example/iranplatereader/core/database/DomainMappersTest.kt:88-89`. | Runtime logs, network egress and URI/image/OCR handling across video import, persistence and export are not proven by string/typed-event tests. |

## Mandated demo screenshot matrix and evidence gaps

The current master prompt mandates **light and dark; portrait and landscape;
1.3 font scale; RTL/accessibility; and loading, empty, error, success and demo
states** for demo screens. Apply the axes and relevant states to the v1.1 P1
screens (`docs/SPEC_v1.1.md:106-111`): dashboard, video import, processing,
results, vehicle detail, reports/export, history, settings (including minimal
model info) and about. Document any state that genuinely does not apply instead
of silently treating it as covered. Use deterministic state fixtures, semantic
preconditions, reviewed references and accessibility checks; image comparisons
alone do not verify accessibility. Emulator verification is distinct from JVM
captures; P11 real-device checks remain required (`docs/SPEC_v1.1.md:167-170`).

| Mandated dimension | Existing source | Uncovered or unverified |
|---|---|---|
| Screens and state: loading, empty, error, success, demo | Six captures in `ScreenshotTests.kt:34-72`; mock results and detail are represented. `DemoNavigationTest.kt:51-67` checks route titles, not screenshots. | Import, processing, reports, history, settings' other states, about and relevant screen/state combinations lack capture cases; `results_empty` captures import rather than empty results. No explicit fixture/assertion matrix for loading, empty, error, success and demo. |
| Light / dark | Only dashboard explicitly selects each mode (`ScreenshotTests.kt:34-47`). | Both themes for each other applicable screen/state; selected mode alone does not establish visually correct rendering. |
| Portrait / landscape | One `w1080dp-h1920dp` Robolectric qualifier (`ScreenshotTests.kt:24`). | Landscape and per-orientation coverage across screens/states are absent. |
| Font scale 1.3 | Same single class configuration (`ScreenshotTests.kt:21-27`). | No 1.3 font-scale test or overflow/clipping checks in the screenshot class. |
| RTL / accessibility | Captures use the Persian demo; historical RTL visual-review claim at `TEST_REPORT.md:387-395`. | No explicit RTL layout-direction, reading order, accessible labels, focus or other accessibility assertions in the screenshot class (`ScreenshotTests.kt:34-72`). Historical visual inspection cannot substitute for these. |

## Historical out-of-scope tests

The camera button visibility check (`DemoNavigationTest.kt:153-157`) does not
test actual camera behavior. The in-memory batch selection/filter tests
(`app/src/test/java/com/example/iranplatereader/app/ui/batch/BatchManagementTest.kt:27-54`)
do not establish a batch acceptance requirement.

The extra-ZIP test
(`core/export/src/test/kotlin/com/example/iranplatereader/core/export/ZipExporterTest.kt:32-63`)
supplies identical arbitrary bytes as PNG for each image, checks `.jpg` names
and count, never reads report or image contents, and joins names into its `csv`
variable. The fake review/export test
(`app/src/test/java/com/example/iranplatereader/app/ui/ReviewExportIntegrationTest.kt:37-71`)
also checks entry names only. Neither establishes image decodability,
format/extension agreement, record association or edited exported values.
These parked-feature tests do not establish the v1.1 CSV/XLSX round-trip or
optional-image behavior.

## Historical execution evidence

- `screenshots/report.html:28-48` contains a six-image historical report with
  relative build-output image links. `TEST_REPORT.md:3-20` reports an earlier
  screenshot verification and 15/21 connected result; later
  `TEST_REPORT.md:379-385,398-420` reports a subsequent 21/21 app and 2/2
  database run on one emulator, with diagnosis between runs. These are
  historical claims, not contradictory same-run outcomes and not independent
  verification of this audited revision. Baseline visual acceptance is claimed
  at `TEST_REPORT.md:387-396`, but the wrong-page empty test makes that label
  unreliable. `AGENT_HANDOFF.md:28-31` also says no emulator was connected,
  reflecting a different historical snapshot. Do not infer current device
  availability or current test status from any of these.
- Preserve per-run source commit, commands, device/API or JVM configuration,
  timestamps, exact case counts/skips/failures, raw JUnit/connected results,
  screenshots/diffs and baseline review. Tie report to artifacts and state any
  missing items. A checked-in image or report alone does not establish a fresh
  successful run; `docs/TEST_PLAN.md:16` requires actual execution for pass
  claims. Coordinate runs with the integrator rather than running them here.
