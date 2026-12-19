# W1 A-UX — static UI and screenshot audit

## Scope and evidence

Audited `wp/a-ux` at `9591699`. The user's subsequent clarification supplies the current master-request map: bottom Home/Projects/Settings navigation, New project FAB and adaptive layout; onboarding; import metadata/presets/advanced/start; processing preview/progress/counters/pause-resume-cancel; searchable/filterable results with review status; vehicle evidence/pager/timeline/actions and segmented edit; CSV/XLSX export with preview and SAF; projects; settings/about; loading/empty/error/success/demo label for each screen; Persian resources, RTL/bidi, accessibility, 48dp touch targets, font scale 1.3, both themes, portrait/landscape, tokens and contrast.

The clarification explicitly parks v1.2 camera/violation/batch/model-manager UI: existing code for these is inventoried only, not treated as a current requirement or acceptance gap. Older repository documents (`docs\SPEC_v1.1.md:106-117`, `docs\SPEC_v1.2.md:11-51`, `tools\local-agent\phases\P1.md:7-22`) are historical context, not the current map where they differ.

Static inspection and existing image inspection only. No Gradle, emulator, device, live visual, interaction, screen-reader, contrast, keyboard, lifecycle, permission, or performance testing was performed. Existing test source and historical reports are not results of this audit. Findings below describe code paths and gaps, not verified runtime behavior.

For brevity, `UI` means `app\src\main\java\com\example\iranplatereader\app\MainActivity.kt`, `CAM` means `app\src\main\java\com\example\iranplatereader\app\media\LiveCameraPreview.kt`, and `SHOT` means `app\src\test\java\com\example\iranplatereader\app\ui\ScreenshotTests.kt`.

## Product map and states

| Area | Source evidence and coverage | Missing or unverified |
|---|---|---|
| Shell / Home | Ten routes in a horizontally scrolling top row, demo banner and start/results links (`UI:84-95,172-200,218-222`). | No bottom Home/Projects/Settings navigation, New project FAB or adaptive layout branch in this shell. Actual navigation, back behavior and narrow/wide discoverability unverified. |
| Onboarding | Navigation starts on dashboard (`UI:186-200`). | No onboarding route or flow in the route enum or NavHost (`UI:84-95,186-200`). |
| Import | SAF picker, metadata, reading/error and start-decoding control (`UI:225-244,278-282`); project name is local sample form state (`UI:227-235`). | No preset selection, advanced settings or project-start flow. Picker cancellation has no explicit feedback (`UI:228-230`); ERROR uses generic retry branch plus error text (`UI:240-241,278-282`). |
| Processing | Demo-only processing page and results link (`UI:289-293`). Import separately exposes frame preview/counter and decode progress, pause/resume/cancel (`UI:251-282`); decoder states/errors: `app\src\main\java\com\example\iranplatereader\app\media\VideoImportViewModel.kt:21-32,135-172,221-260`. | Required processing page lacks its own preview, progress, counters, pause/resume/cancel and success/error/recovery states. Import's progress indicator is indeterminate (`UI:263-266`); do not infer absent decoder controls. |
| Results | Two fixed demo cards (`UI:296-307`; `app\src\main\java\com\example\iranplatereader\app\DemoRepository.kt:5-10`). | No search/filter UI or review status, no loading/error or true empty branch. Fixed indexes preclude an empty dataset in this composable (`UI:301-307`). A separate filter helper exists (`app\src\main\java\com\example\iranplatereader\app\ui\batch\BatchManagement.kt:47-60`), but is not wired into the results composable (`UI:296-325`). |
| Vehicle detail | Generic placeholder evidence and local sample approve/reject state (`UI:328-338`). | No selected vehicle identity is passed (`UI:194-195,324,329`); no evidence image/pager, timeline, vehicle-specific actions or segmented edit. |
| Reports/export | Disabled real export (`UI:340-344`). | No CSV/XLSX format selection, export preview, SAF destination, progress, success, cancellation or failure UI. |
| Projects | History shows static empty-project text and links to import (`UI:346-350`; `app\src\main\java\com\example\iranplatereader\app\DemoRepository.kt:11`). | No Projects route/screen, populated project list or project creation (`UI:84-95,186-200,227-235`); loading/error/success states absent. |
| Settings / about | Four theme choices, explicit schedule times, saving state, validation toast and model information (`UI:359-405`); font license and demo disclaimer (`UI:408-425`). | Save errors and invalid times are toast-only (`UI:136-140,370-375,390-395`); persistence and form retention have test *source* (`app\src\androidTest\java\com\example\iranplatereader\app\DemoNavigationTest.kt:86-116,127-150,159-170`) but were not executed here. |

Existing camera preview, violation/batch controls and mock model manager are visible at `UI:285,296-323,353-356` and `CAM:46-99`; the request requires them to be parked, but that parking has not yet been implemented.

### Per-screen state coverage

The current request asks for loading, empty, error, success and a demo label on **each** screen. The global demo banner (`UI:172-173`) is present in the common shell but does not establish a separate per-screen label or independently cover the requested states. This is a source inventory, not a claim that every state is reachable at runtime:

| Screen | Existing source | Requested states not explicitly represented on that screen |
|---|---|---|
| Home | Static dashboard and shared demo banner (`UI:172-173,218-222`). | Loading, empty, error and success; dedicated screen demo label. |
| Onboarding | No route (`UI:84-95,186-200`). | All five states/label. |
| Import | Reading, error, metadata and decode complete (`UI:239-244,280`); global demo banner. | Explicit empty/no-file, import-success and dedicated demo-label states; picker cancellation feedback. |
| Processing | Static sample notice (`UI:289-293`). | Loading/progress, empty, error and success; sample notice is its demo label. |
| Results | Two fixed demo cards and sample title (`UI:296-307`). | Loading, true empty, error and non-demo success; sample title/cards label demo. |
| Vehicle | Placeholder evidence and local sample decision (`UI:328-338`). | Loading, explicit empty, error and persisted success; sample title labels demo. |
| Export | Disabled placeholder (`UI:340-344`) and global demo banner. | Loading, empty, error and successful export; dedicated demo label. |
| Projects | No Projects screen; static empty history (`UI:346-350`). | All five states/label for Projects. |
| Settings | Saving text, selected choice and error toast (`UI:136-140,359-382`) and global demo banner. | Explicit empty and dedicated success state, dedicated demo label; error is transient toast only. |
| About | Static about/license content (`UI:408-425`) and global demo banner. | Loading, empty, error and success states; text identifies a demo. |

## Persian RTL and accessibility

- RTL is explicitly set for the Compose subtree (`UI:126-131`) and enabled in the manifest (`app\src\main\AndroidManifest.xml:4-8`); the English license is deliberately LTR (`UI:416-422`). Vazirmatn is assigned to selected typography styles (`UI:97-100,116-125`), not necessarily every text style.
- User-visible Persian is embedded in Kotlin rather than the requested Persian resources, including navigation labels (`UI:84-95`) and errors/metadata (`UI:239-261`); the launcher label is hard-coded English (`app\src\main\AndroidManifest.xml:6`). No `strings.xml` was found under `app\src\main\res`. Extract text and address pluralization and locale-aware formatting; mixed-direction MIME, timestamps and numbers (`UI:243-244,251-252,403-404`) need Persian/Latin bidi and digit-format validation rather than assuming failure.
- A video-frame image has a Persian content description (`UI:253-259`). Page titles are plain `Text` with a test tag (`UI:205-212`), current navigation is distinguished visually via a button with an empty click (`UI:175-183`), and theme choice uses a checkmark in text (`UI:368-382`); no explicit heading/selected-state semantics appear in those implementations. Verify actual Material/Compose semantics with TalkBack, including selected state, focus order and horizontal navigation; do not assume default semantics are absent.
- Progress and save errors are text/toasts (`UI:140,240-241,263-266`), with no explicit live-region semantics in these paths. Verify announcements, color-independent errors, focus on validation and the required minimum 48dp touch targets; no explicit 48dp constraint is present in these UI controls, but Material defaults and actual bounds require measurement.
- The code uses Material default light/dark color schemes and a partial typography override (`UI:116-131`), not an evidenced product-specific token system. Validate tokens and contrast in both themes, font scale **1.3**, portrait and landscape, including narrow/adaptive layouts. No device or live visual tests established any of these.

## Screenshot baseline identity

The six files under `screenshots\baselines` and same-named files under `screenshots\current` were SHA-256 compared in this audit: all six pairs are byte-identical (`dashboard_dark`, `dashboard_light`, `results_empty`, `results_with_data`, `settings`, `vehicle_detail`). This proves only identity of stored files, not freshness, visual correctness or a newly passing screenshot test. `screenshots\report.html:35-44` is a historical report of six unchanged images; `docs\SCREENSHOT_TESTING.md:3-8,19-26` describes its provenance.

**Identity defect:** `SHOT:56-60` names the capture `results_empty.png` but navigates to `nav_IMPORT`, not results. The existing baseline visibly shows the input page (“انتخاب ورودی”), not an empty results page; `UI:296-307` always renders two sample vehicles. Thus the image name and test name do not establish empty-results coverage. `SHOT:50-53,62-71` covers only default populated demo results, settings and vehicle detail; `SHOT:34-47` covers dashboard light/dark. The test configuration is one `w1080dp-h1920dp` qualifier (`SHOT:21-24`); it does not establish phone-size, RTL stress, larger font, rotation or other states. Existing baseline images inspected: dashboard light, results empty, results with data, settings and vehicle detail. No screenshots were generated or changed.

## Priorities / acceptance risks

1. Correct the mislabeled empty-results test only alongside a real injectable empty-results state and title/state assertion (`docs\SCREENSHOT_TESTING.md:36-41`); review intentional baseline changes separately.
2. Implement the clarified shell, onboarding, projects, import, processing, results, detail and export map with explicit per-screen state coverage and demo labels. Camera/violation/batch/model-manager UI remains parked.
3. Externalize Persian UI text; specify numbers, bidi handling, tokens and accessible semantic selection/announcements. Add state-focused tests for import error/cancel, processing, empty/error results, detail, export and settings failures.
4. On actual devices validate screen-reader behavior, focus, 48dp targets, contrast, font scale 1.3, both themes, portrait/landscape, adaptive layouts, RTL/mixed text and theme/navigation state preservation; none were verified here.
