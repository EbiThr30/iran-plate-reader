# Changelog

## [Unreleased]

### Current phase 0 skeleton
- Configured an initially empty `:core:model` Kotlin/JVM module and connected it
  to the existing app. Documented the current phase and approval gates.
- Built both APKs, passed 14 JVM tests and lint; device tests could not run
  because no Android device or emulator was available.

### Project audit and agent handoff
- Preserve top-level navigation state so demo form values can be restored after
  visiting settings; the new navigation/theme test requires Android execution.
- Corrected a rotation metadata test that was nested inside another test and
  therefore not discoverable by JUnit; device execution is still required.
- Updated local-agent prompts to include v1.2 and legacy requirements, use
  UTF-8 stdin for long prompts, and produce valid multiline model definitions
  in uniquely named temporary files. Added offline script tests.
- CI now builds the Android instrumentation-test APK and runs dataset and
  local-agent script tests; it does not run device tests.
- Added an Android regression test for corrupt video import; execution remains
  pending a device or emulator.
- Added a one-minute, 600-frame synthetic video fixture and streaming decoder
  regression test; Android execution remains pending.

### P2 preview and phone camera in progress
- Added a sampled, bounded-size video-frame preview and an indeterminate
  progress indicator. Preview colors are approximate; rotation and Android
  codec compatibility still need device tests.
- Added opt-in CameraX preview with runtime permission, lifecycle binding and
  transient source timestamps. Frames are closed and not saved or recognized.
  Camera behavior has not been tested on Android devices.

### P2 frame-counting UI in progress
- Wired the initial video decoder to in-memory frame counts, pause/resume and
  cancel controls using an activity-scoped ViewModel. At that stage preview,
  recognition and durable checkpoints were not implemented.
- Resume replays the same selected URI, but does not detect replaced content.
  The selected source must remain unchanged.

### P2/P3 foundations in progress — 2026-12-19
- Added Android document selection and asynchronous video-track metadata
  reading. Added a standalone streaming decoder and resume tracker; at that
  stage decoder integration and camera capture were not implemented.
- Added a permission-status manifest schema, annotation guidance and
  standard-library dataset validation/splitting tooling, with synthetic tests.
  No authorized labeled dataset has yet been supplied or audited.

### P1 in progress — 2026-12-18
- Added a Persian RTL Compose demo with nine navigation destinations, sample
  officer review controls, and disabled real export; no recognition is implied.
- Added system/light/dark/scheduled theme settings, explicitly chosen schedule
  times, local persistence, Vazirmatn fonts and bundled OFL notice.
- Added JVM theme tests and Android navigation/persistence tests. Android tests
  require a device or emulator and have not yet been executed.

### Reference review — 2026-12-18
- Documented observed legacy-system capabilities and conflicts with the existing
  specification; platform, integration, and workflow decisions remain pending.
- Added the review to the agent handoff and development guide; no product feature
  or revised scope is claimed as implemented.
- Added v1.2 scope overrides and updated the roadmap for live phone capture and
  officer-reviewed batch violations; the batch export contract remains open.

### P0 — 2026-12-18
- Spec basis recorded: **v1.0 + v1.1 overrides** (v1.1 wins on conflicts).
- Added folder tree per spec, doc stubs, `docs/SPEC_v1.1.md`, `ROADMAP.md`, `TASKS.md`.
- Version proposal approved. AGP changed to 9.3.1 because official Kotlin 2.4.21 compatibility ends at AGP 9.3.1; other approved versions are unchanged.
- Added ADRs for build versions, replaceable module boundaries/runtime, and proposed retention/encryption policy.
- Added Gradle Kotlin DSL/version catalog, empty Compose + Navigation app, lint and JUnit infrastructure, and GitHub Actions workflow.
- Added Android package tree using temporary `com.example.iranplatereader`.
- P0 step 0.4 resolved Compose 1.13.1's minimum compile API 37.1 with AGP's API 37 minor-1 compile setting; targetSdk and approved tool/dependency versions remain unchanged. Debug APK build and lint pass; unit-test task passes with NO-SOURCE. See `TEST_REPORT.md`.
