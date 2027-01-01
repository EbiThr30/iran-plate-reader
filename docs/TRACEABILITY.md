# Demo traceability — initial audit

## Scope note — 2026-12-20

The table below is a historical demo audit. The latest user request also
requires live phone-camera processing, manual violation/address batch review,
and ZIP/XLSX with embedded evidence for v1. A historical `PARKED` or
out-of-scope label does not mean these requirements were withdrawn. See
[SCOPE_REGISTER.md](SCOPE_REGISTER.md). Neither source is currently connected
to a real detection/OCR pipeline.

This is an incomplete baseline, not a completion claim. SPEC v1.1 does not
define FR-01..FR-15 identifiers; the identifiers below are a provisional mapping
to its product/phase requirements, not quotations from the specification.
Status is OK, PARTIAL, MISSING, BROKEN, PARKED or BLOCKED.

| ID | Requirement | Status | Evidence / remaining work |
|---|---|---|---|
| FR-01 | On-device, offline input | PARTIAL | SAF document picker in `MainActivity.kt`; full privacy and offline checks pending |
| FR-02 | Project management | PARTIAL | Room repository foundation; current history is sample content |
| FR-03 | Video metadata, decode and source PTS | PARTIAL | `app/.../media` implements a decoder; device regression evidence incomplete |
| FR-04 | Background, pause, cancel and recovery | PARTIAL | Import ViewModel implements controls; background processing and durable end-to-end recovery incomplete |
| FR-05 | Detector, tracker and OCR contracts | PARTIAL | `core/model/RecognitionContracts.kt` and `fake/Fakes.kt`; no real validated models |
| FR-06 | Multiple independent vehicle tracks | PARTIAL | Domain and fake tracker foundations; integrated multi-vehicle pipeline missing |
| FR-07 | Separate plate-type parsing and N-best | PARTIAL | Draft configurable parser preserves candidates and marks disagreement; non-passenger grammars need explicit configuration and app integration is missing |
| FR-08 | Per-track temporal fusion and best evidence | PARTIAL | Fake fusion only; quality scoring and persisted best images missing |
| FR-09 | Persist projects, tracks and observations | PARTIAL | Room entities and repositories exist; integrated transactional lifecycle incomplete |
| FR-10 | Human review and edit audit | PARTIAL | Review ViewModel exists; current screen is mock and edit audit incomplete |
| FR-11 | Results search, filtering and selection | PARTIAL | Review/batch foundations exist; the screen does not provide the requested workflow |
| FR-12 | CSV, XLSX and selected image export | PARTIAL | `core/export/TabularExporters.kt` provides writers; SAF UI and end-to-end flow missing |
| FR-13 | Appearance and scheduled theme | PARTIAL | Theme settings and scheduler exist; device persistence not independently verified |
| FR-14 | Settings, privacy, retention and model info | PARTIAL | Theme and model info only; retention and deletion incomplete |
| FR-15 | Demo and explicit recognition boundary | PARTIAL | Global demo header in `MainActivity.kt`; integrated demo pipeline and per-state verification missing |

## Non-functional requirements

| Requirement | Status | Evidence / remaining work |
|---|---|---|
| RTL, Persian resources and bidi-safe plates | PARTIAL | RTL is forced; UI has hard-coded strings and plate segmentation is unverified |
| Accessibility, touch targets, font scale 1.3 | PARTIAL | Accessibility and scaling matrix not verified |
| Light/dark design tokens and contrast | PARTIAL | Requested tokens and demo banner are wired; full device and screen-state validation remains |
| No plate text, image or private URI logs | PARTIAL | Redacting logger exists; full privacy sweep pending |
| No inference in Activity or composable | PARTIAL | Current code is demo-only; full pipeline not implemented |
| Preserve original OCR, source PTS and edits | PARTIAL | Domain and decoder foundations; edit history integration missing |
| Do not merge tracks by OCR | PARTIAL | Domain contracts exist; end-to-end invariant unverified |
| Rotation, process death and theme change | PARTIAL | Some state/checkpoint foundations; complete lifecycle matrix not verified |
| Derived files removed on project deletion | MISSING | `RoomProjectRepository.delete` deletes database row only |
| Code, weights, dataset and font licensing | PARTIAL | License audit exists; model weights and dataset rights are unresolved |
| Emulator and real-device QA | PARTIAL | AVD installed; current `adb devices -l` has no connected device |
| Model activation / accuracy / real recognition | Activation ENABLED (owner personal risk acceptance); accuracy and clearance NOT VERIFIED / NOT MEASURED | Upstream rights and validation evidence absent; no public/commercial GO |

## Screen and state matrix

`P` means partial implementation, `M` missing and `U` not independently verified.
The demo label is global, not yet verified in each screen/state.

| Screen | Loading | Empty | Error | Success | Demo label | Evidence |
|---|---|---|---|---|---|---|
| Onboarding | M | M | M | M | M | No onboarding flow found |
| Home | M | M | M | P | U | `Dashboard` in `MainActivity.kt` |
| Import | P | P | P | P | U | `ImportScreen` and `VideoImportViewModel` |
| Processing | M | M | M | P | U | `ProcessingScreen` is static demo |
| Results | M | M | M | P | U | `ResultsScreen` uses sample data |
| Vehicle detail | M | M | M | P | U | `VehicleScreen` is static demo |
| Edit plate | M | M | M | M | M | No segmented edit screen |
| Export | M | M | M | P | U | `ReportsScreen` disables real export |
| Projects | M | M | M | P | U | `HistoryScreen` uses sample content |
| Settings / About | P | M | P | P | U | `SettingsScreen` and `AboutScreen` |

Some later-scope controls are parked in the default UI; see `SCOPE_REGISTER.md`.
No row should become OK without independent evidence and relevant tests.
