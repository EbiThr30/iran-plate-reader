# Linux reference → actual Android menu/field audit

Reference: the 11 Linux JPEG uploads in the user's pelak collection, 9 unique
images after byte-identical duplicate detection. Only UI labels and visible
function categories were used. No actual plate numbers, credentials, addresses,
reference photographs, screenshots or tokens are committed. The other
unrelated photo in the collection is excluded.

| Linux reference menu / field | Android operational equivalent | Verification / limits |
|---|---|---|
| Dashboard, read/confirmed/rejected counts | Dashboard reads Room counts | No fake accuracy percentage; unknown until model test. |
| Dashboard camera/server/GPS indicators | Actual source hardware/permission and file status; explicit unavailable/offline labels | Network cameras and server connection not implemented; GPS evidence off. No fabricated Online indicators. |
| Input/recording and review | Phone camera opt-in, local video picker, progress/stop/resume, full marked frame and crop, manual review | Existing synthetic decoder and resume tests, no model activated. Device/lens/field tests outstanding. |
| Report plate segments, violation, status, address, from/to date, row count | Local batch registration-date range; selected group has plate/category/status/address filters and count | Registration date is not recording wall-clock time; Gregorian date input is explicitly labeled. Filters do not auto-select. |
| Reports export button | Local CSV/XLSX/ZIP; selected-only, human-approved complete evidence | Empty/incomplete/hidden selection disables export. Existing export tests plus synthetic UI assertion. |
| General theme/night toggle, touch | Android dark/system/light/scheduled theme and touch; now video processing controls shared between settings and import | Night recognition is not validated; dark theme is not night OCR. |
| General resolution, storage path | Actual video evidence resolution and interval; Android file picker for explicit local save destination | No fixed Linux absolute path. Source resolution bounds evidence; choices are session-local. |
| Violation list / add/edit/delete | Manual local catalog add, safe replacement/deactivation; earlier report labels unchanged | Test actual title entry and catalog lifecycle with synthetic data. No automatic violation assignment. |
| Camera config: four directional network endpoints | Phone camera and video input, truthful network unavailable indicator | RTSP/multi-camera deferred under agreed scope. No credential reuse. |
| Vehicle list / stolen vehicles | Not copied | Out of scope (watchlist); do not add a dummy menu. |
| Account / password / lock | Optional Android local device credential lock; no separate server account or plain text password | Actual credential unlock needs secure device; state-machine tests, no claim of separate account. |
| Server code/token/automatic sending / police test | Not copied | Out of agreed offline scope; no fake controls or online status. |
| Exit | Normal Android back/home lifecycle and optional lock | No force-exit control needed. |
| Model settings (Android-specific) | Local model status and checksum, explicit absent/unknown status | Model rights and real-data/mobile accuracy remain unvalidated. |

## Phase 4 change
Default installed application opens real operational routes even in the Debug
build: dashboard, input, card review, report/export, history, model manager,
settings and about. Mock processing/result/vehicle pages and fake project-name
field are no longer in the primary navigation. Debug still uses the existing
weight/recognition gates.

Instrumentation test `OperationalScreensAuditTest` exercises real menu
navigation, video options across screens, invalid date filter, model status,
violation lifecycle, manual plate edit, rejection/reopen and ZIP/approval gating.
It captures 20 actual screenshots only on a fresh isolated Android emulator
with empty or clearly labeled synthetic test records; no real media or model
inference is run. Existing UI tests are updated to operational routes.
The CI script checks PNG signatures/dimensions and exact screenshot count;
an incomplete archive is not a successful audit. Physical-phone/model/GPS
acceptance remains separately required.

## Android UX review — integrated candidate
Reviewed the actual 320×640 synthetic emulator captures, then compared the
Linux reference functional categories above. The previous Android UI used
long undifferentiated text, repetitive outlined controls, small touch targets,
and placed the primary input actions below model/options. The mobile redesign
keeps the existing local workflow and truthfully unavailable states rather
than transplanting desktop layout or network controls. It adds static card
surfaces, active icon+label navigation, four dashboard count cards,
prioritized video/phone actions, grouped report/filter/evidence/manual-review
and export panels, and 48–56dp targets. No image bytes, approval or export
contract changed. Palette contrast checks and eight vector XML parses passed;
new actual emulator screenshots, large-font/device acceptance and real model
accuracy remain pending until measured. No dummy Linux controls are added.
