# Development guide

## Start here

Before changing code, read these sources in order:

1. [SPEC_v1.1.md](SPEC_v1.1.md) and its later [v1.2 overrides](SPEC_v1.2.md) — product requirements and engineering constraints.
2. [PROJECT_STATUS.md](../PROJECT_STATUS.md) and [TASKS.md](../TASKS.md) — current phase and unfinished work.
3. [ROADMAP.md](../ROADMAP.md) — phase order and approval gates.
4. The relevant ADRs in [adr/](adr/) — approved decisions and unresolved proposals.
5. [ARCHITECTURE.md](ARCHITECTURE.md) and [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) — module boundaries and repository layout.
6. [TEST_REPORT.md](../TEST_REPORT.md) — last verified build, test, and lint results.
7. [LEGACY_REFERENCE_REVIEW.md](LEGACY_REFERENCE_REVIEW.md) — newer reference
   material, observed scope conflicts, and decisions pending with the user.

If these documents disagree, `SPEC_v1.2.md` overrides `SPEC_v1.1.md` where stated;
`PROJECT_STATUS.md` is the latest status snapshot. Update related status and test
documents whenever implementation changes make them stale.

## Current starting point

- P0 (repository structure, documentation, and build skeleton) is complete.
- P1 (Persian RTL UI with demo data) is implemented but awaits device tests.
  Initial P2 media and P3 dataset foundations exist; neither phase is complete.
- The Android app has a demo UI, theme preferences, video metadata reader,
  initial frame-counting/preview controls and opt-in camera preview that have
  not run on Android. Foundation modules now provide domain/common contracts,
  Room schema/DAOs/migration, incremental media interfaces, an offline
  synthetic-tested evaluation harness and export contracts. There is still no
  usable plate reader: detection, OCR, production persistence/review and export
  writers are not implemented.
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
- Follow the current user-requested phase plan described in `ROADMAP.md`, with
  explicit approval between phases. Older task and spec documents are historical
  where they conflict with the current request; do not bypass technical gates or
  unresolved decisions.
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
