# Development guide

## Start here

Before changing code, read these sources in order:

1. [PROGRESS.md](PROGRESS.md), [MASTER_PLAN.md](MASTER_PLAN.md) and
   [SPEC_v1.1.md](SPEC_v1.1.md) — current demo scope, progress and plan.
2. [TRACEABILITY.md](TRACEABILITY.md) and [SCOPE_REGISTER.md](SCOPE_REGISTER.md)
   — gaps and later-scope features that still need to be parked.
3. [AGENT_PROTOCOL.md](AGENT_PROTOCOL.md) — worktree and integration rules.
4. The relevant ADRs in [adr/](adr/) — approved decisions and unresolved proposals.
5. [ARCHITECTURE.md](ARCHITECTURE.md) and [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) — module boundaries and repository layout.
6. [TEST_REPORT.md](../TEST_REPORT.md) — last verified build, test, and lint results.
7. [LEGACY_REFERENCE_REVIEW.md](LEGACY_REFERENCE_REVIEW.md) — newer reference
   material, observed scope conflicts, and decisions pending with the user.

The current master request selects v1.1 for demo work. The later
`SPEC_v1.2.md` additions remain in the repository but are not the current
demo scope. Update related status and test documents as implementation changes.

## Current starting point

- P0 (repository structure, documentation, and build skeleton) is complete.
- P1 provides partial Persian RTL mock screens, not a complete or accepted demo.
  Initial P2 media and P3 dataset foundations exist; neither phase is complete.
- The Android app has a demo UI, theme preferences, video metadata reader,
  initial frame-counting/preview controls. A camera preview exists but is
  default-off in the current demo scope. Foundation modules provide contracts,
  Room schema/DAOs/migration, incremental media interfaces, an offline
  synthetic-tested evaluation harness, export writers, draft parser and fusion.
  There is still no usable plate reader: real detection/OCR and the connected
  persistence, review and export workflow are not implemented.
- Previous emulator results conflict with a locally saved XML report; neither
  establishes acceptance of the current revision. See [TEST_REPORT.md](../TEST_REPORT.md).
- `minSdk = 29` and `applicationId = com.example.iranplatereader` are provisional.
  Target devices, final privacy/encryption decision, and model quality/performance
  targets are unresolved. See [PROJECT_STATUS.md](../PROJECT_STATUS.md) and the ADRs.

## Local build and verification

Prerequisites: Windows, JDK 17, and Android SDK packages `platforms/android-37.1`
and `build-tools/36.0.0`. Set `JAVA_HOME` and `ANDROID_HOME` to the installations
on the current machine; do not copy another contributor's absolute paths or commit
`local.properties`.

From the repository root in PowerShell:

```powershell
. .\scripts\env.ps1
.\gradlew.bat assembleDebug
.\gradlew.bat lint
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat :core:database:assembleDebugAndroidTest
.\gradlew.bat :core:model:test :core:common:test :core:media:test :core:export:test
```

The script affects only the current PowerShell process. It defaults to the
existing tool locations under the user's `tools` directory; pass `-JavaHome` and
`-AndroidHome` for other installations. It validates both paths before changing
either environment variable.

The Gradle wrapper pins Gradle 9.6.0; the version catalog pins Android Gradle
Plugin 9.3.1 and Kotlin 2.4.21. Do not upgrade pinned versions as incidental
cleanup. The JVM tests cover domain invariants, redaction, media timestamp order,
export contracts, database mappers, checkpoint logic, metadata validation and
theme logic. To execute navigation, actual metadata reading, decoder,
import-control and Android theme-persistence tests, connect a device
or start an emulator, then run `.\gradlew.bat :app:connectedDebugAndroidTest`.
Building the Android-test APK does not execute those tests.
Dataset-tool tests are documented in [data-collection/README.md](../data-collection/README.md).
Record exact commands, outcomes, warnings, and limitations in `TEST_REPORT.md`.

## Working agreement for agents

- Check `git status` and inspect the target files before editing. Preserve existing
  staged, unstaged, and untracked work; do not reset, clean, or overwrite it.
- Follow `MASTER_PLAN.md` and the current user's request to continue without
  routine approval pauses. Older phase and scope documents are historical where
  they conflict; do not present incomplete or unvalidated work as complete.
- Keep modules replaceable behind interfaces. UI calls use cases; do not put
  inference or processing logic in Activities or Composables.
- Preserve raw model output and source-video PTS. Keep ambiguous or low-confidence
  readings reviewable; never fabricate a plate or merge Tracks based only on OCR.
- Never log plate text, image data, or private URIs. Audit code, model weights,
  datasets, and font licenses separately.
- Add focused tests for new behavior and run the narrowest applicable Gradle tasks.
  Report tests that were not run; do not describe `NO-SOURCE` as tested behavior.
- At phase end, update `PROJECT_STATUS.md`, `TASKS.md`, `TEST_REPORT.md`,
  `CHANGELOG.md`, and `AGENT_HANDOFF.md` as applicable. List files changed, checks
  actually run, known issues, and the next gated action.

## What "complete" means

P0 completion means only that the repository/build foundation is in place. The
product is not complete until P12 acceptance criteria in `SPEC_v1.1.md` are met:
working end-to-end video-to-reviewed-results-to-export flow, validated and
appropriately licensed models/data, tested retention behavior, QA on at least two
real devices, release/privacy/license documentation, and a release candidate.
The P4 model GO/NO-GO gate and unresolved user decisions remain mandatory.
