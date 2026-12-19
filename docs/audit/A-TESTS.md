# A-TESTS static audit

Audited source revision: `959169950242650b681e873b099ffb711c70f4de` on
`wp/a-tests`. Scope: tracked JVM, Roborazzi and Android instrumentation sources,
their configuration, test plans and checked-in evidence. This is static
inspection, not execution: no Gradle, device, emulator or test was run for
this audit. A test's existence is not a result.

The explicit phase matrix is `docs/TEST_PLAN.md:3-14`, amended by
`docs/SPEC_v1.2.md:38-53`; it is a stub, not a fully enumerated Cartesian
matrix. The roadmap separately requires emulator screenshots and device
acceptance (`docs/MASTER_ROADMAP_v2.md:5-13`). Additional screenshot dimensions
below are recommended coverage, not claimed approved requirements.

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
3. **ZIP tests demonstrate names, not usable or associated evidence.**
   `core/export/src/test/kotlin/com/example/iranplatereader/core/export/ZipExporterTest.kt:32-63`
   supplies the same three arbitrary bytes as PNG for every image, checks names
   ending in `.jpg` and count, never reads report or image contents; its `csv`
   variable is a join of entry names. The review/export test similarly uses an
   in-memory fake repository and image source, exports one record, and only
   checks entry names (`app/src/test/java/com/example/iranplatereader/app/ui/ReviewExportIntegrationTest.kt:37-71`).
   Neither establishes image decodability, format/extension agreement, per-record
   association, edited values in exports, selection exclusion, or Android
   save/share. Add distinct valid images and multiple records, parse report
   values and references, decode corresponding bytes, and exercise failures.
4. **Long-video and rotation test names overstate their oracles.**
   `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoFrameDecoderTest.kt:61-74`
   checks swapped preview dimensions, not pixel orientation; `:78-89` checks
   600 timestamps/count and monotonicity, but no memory bound or whole-file
   read behavior. Add asymmetric pixel landmarks and measured/observable
   bounded-memory behavior; a successful second decode after cancellation
   (`:37-46`) is indirect evidence, not a direct resource-leak measurement.
5. **Current Room migration is not exercised.** Both instrumentation tests
   explicitly migrate only 1 to 2
   (`core/database/src/androidTest/kotlin/com/example/iranplatereader/core/database/PlateReaderDatabaseMigrationTest.kt:21-38,70-93`);
   the database is version 3 and registers 2 to 3
   (`core/database/src/main/kotlin/com/example/iranplatereader/core/database/PlateReaderDatabase.kt:18,54-63`).
   Add populated 2-to-3 and chained 1-to-3 schema/data/foreign-key tests and
   actual DAO/repository persistence and process-recreation checks.
6. **Camera opt-in test only checks a label.**
   `app/src/androidTest/java/com/example/iranplatereader/app/DemoNavigationTest.kt:153-157`
   never requests/denies permission or starts the camera. It cannot establish
   opt-in, permission handling, timestamps, lifecycle, or resource release.

## Coverage matrix

Cells describe source coverage, not passing results. “Missing” means no
corresponding case found in the inspected JVM/instrumentation test sources;
it does not assert that a feature is implemented.

| Requirement | Existing source evidence | Missing / limitations |
|---|---|---|
| P1 navigation and theme (`docs/TEST_PLAN.md:5`) | Demo routes, links and title checks in `app/src/androidTest/java/com/example/iranplatereader/app/DemoNavigationTest.kt:50-85`; light/system/dark/schedule activity recreation at `:88-150`; JVM schedule/storage checks in `app/src/test/java/com/example/iranplatereader/app/theme/ThemeSettingsTest.kt:10-41`. | Real process death, system theme changes and changes during actual processing remain unverified; activity recreation is not process death. Demo flow explicitly asserts real export disabled (`DemoNavigationTest.kt:81-85`). |
| P2 file metadata, PTS, corrupt, long, rotation, VFR (`docs/TEST_PLAN.md:6`) | Android metadata `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoMetadataReaderTest.kt:12-27`; decoder/resume/VFR `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoFrameDecoderTest.kt:16-89`; corrupt/changed source and pause/cancel `app/src/androidTest/java/com/example/iranplatereader/app/media/VideoImportViewModelTest.kt:24-121`; JVM replay/error cases `app/src/test/java/com/example/iranplatereader/app/media/FrameResumeTrackerTest.kt:11-30` and `core/media/src/test/kotlin/com/example/iranplatereader/core/media/VideoMediaTest.kt:13-72`. | Synthetic inputs only; rotation and memory oracles above. Actual SAF picker and permission revocation, positive restore across process death, varied codecs and real-world long/VFR/rotation files are not established. Missing permission rejection and resume-store round-trip (`VideoImportViewModelTest.kt:90-101,123-135`) are not a successful restart. |
| P2 phone camera (`docs/SPEC_v1.2.md:42-44`, `docs/DEVICE_TEST_PLAN.md:9-16`) | Only import-page button visibility (`DemoNavigationTest.kt:153-157`). | Grant/deny, start/stop, rotation, background/foreground, timestamps, fake-label enforcement, resource release and offline/no-cloud checks on real devices. |
| P4 model gate (`docs/TEST_PLAN.md:7`) | Fake recognition contracts at `core/model/src/test/kotlin/com/example/iranplatereader/core/model/RecognitionContractsTest.kt:60-74`. | Authorized golden images, converted/reference logits and decoded strings with documented tolerances and model/device evaluation are not provided by fake contracts. Respect GO/NO-GO. |
| P5-P8 tracking, detector, parser, fusion (`docs/TEST_PLAN.md:8-11`) | Fake fusion disagreement test `RecognitionContractsTest.kt:73-74`; contract checks `:14-59`. | Synthetic multi-vehicle occlusion, ID switches/fragmentation, detector golden images/benchmarks, per-type parser and ambiguous characters, exact-plate metrics, repeated and contradictory readings and same-reading separate vehicles require actual implementations and task-specific tests. Fakes are not recognition accuracy evidence. |
| P9 migration, repository, recovery, review/batch audit (`docs/TEST_PLAN.md:12`) | Room 1-to-2 test above; mapper cases `core/database/src/test/kotlin/com/example/iranplatereader/core/database/DomainMappersTest.kt:29-30,68-69,127-143`; fake review approve/reject `feature/review/src/test/kotlin/com/example/iranplatereader/feature/review/ReviewViewModelTest.kt:24-42`; in-memory selection/filter `app/src/test/java/com/example/iranplatereader/app/ui/batch/BatchManagementTest.kt:27-54`. | Migration to current schema, real DAO/repository transactions, process-death recovery, persistence/audit history, batch decisions and cross-record isolation through the actual UI/database path. The fake review test is not a persistence test. |
| P10 CSV/XLSX/ZIP (`docs/TEST_PLAN.md:13`, `docs/SPEC_v1.2.md:47-51`) | CSV escaping/BOM, XLSX XML and empty output `core/export/src/test/kotlin/com/example/iranplatereader/core/export/TabularExporterTest.kt:27-97`; tabular evidence partial failure `:140-176`; ZIP cases and review/export integration above. | Independent parser round trips for empty/ambiguous/multiple records, ZIP missing/failed image and interrupted destination, real image association, selected/unselected records, Android save/share, approved text format. Partial-failure evidence for tabular export is not proof of ZIP behavior. Contract remains subject to agreement (`docs/SPEC_v1.2.md:27-35`). |
| P11/P12 real-device acceptance (`docs/TEST_PLAN.md:14`, `docs/SPEC_v1.2.md:52-53`) | Manual checklist in `docs/DEVICE_TEST_PLAN.md:3-34` explicitly makes no pass claim; activity recreation tests as above. | At least two real devices, airplane mode, low storage, backgrounding, process death, rotation, theme during processing and export interruption, across live/file/review/export; record device/API, commands, artifacts and outcome. |
| Cross-cutting privacy | Typed logger tests `core/common/src/test/kotlin/com/example/iranplatereader/core/common/RedactingLoggerTest.kt:10-35`; entity redaction `core/database/src/test/kotlin/com/example/iranplatereader/core/database/DomainMappersTest.kt:88-89`. | Runtime logs, network egress and URI/image/OCR handling across actual camera, import, persistence and export are not proven by string/typed-event tests. |

## Screenshot matrix and evidence gaps

- Existing captures are dashboard dark/light, mock results, purported empty
  results, settings and vehicle detail (`ScreenshotTests.kt:34-72`); only
  dashboard explicitly selects both themes. Import, processing, reports,
  history, models and about have navigation checks
  (`DemoNavigationTest.kt:51-67`) but no corresponding Roborazzi captures in
  that class. Review/batch/export, loading/error/permission states and genuinely
  empty/multiple/ambiguous results lack screenshot cases.
- Recommended matrix after product owners define acceptance: each applicable
  screen/state in light/dark, portrait/landscape, normal/large font, supported
  size/API and Persian RTL; include long text, permission/error and empty/data
  states. Do not equate this proposed expansion with a signed-off matrix.
  Add semantic preconditions and reviewed reference images for each; verify on
  emulator separately from JVM captures. Full device checks still require real
  devices (`docs/SPEC_v1.2.md:52-53`).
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
