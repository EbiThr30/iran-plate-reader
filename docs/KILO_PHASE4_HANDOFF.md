# Kilo Phase 4 handoff — owner activation (PR #22)

## Outcome

Owner-authorized, user-installed, SHA-256-pinned local model inference is enabled
for personal, non-commercial use on the owner's own devices. No model weights are
bundled. The app remains a validation/engineering candidate: real inference,
accuracy, latency, RAM and physical-phone acceptance are NOT MEASURED.

## Final branch and PR

- Branch: `kilo/owner-activation-final`
- PR: [#22](https://github.com/EbiThr30/iran-plate-reader/pull/22) — open, mergeable
- Base: `3fdd286f24535310fb379e7c9e52571ffd432fca`
- Final commit: `3e06353` (documentation handoff); code final commit `591b19ff2e9e6872f81ac177ba87b2cf06e9d428`
- Branch tip at final verification: `e3d4b83` (documentation-only; CI run `52894483249` success)
- Previous commits: `703af24f2919aaf9e88e60ce3e9bc5d145b88b3b`,
  `ff47fe67b8b8a18017e2c603f9bfa4cf79fd2cac`, `43d99e31e58584078b9942ed8227891ccb35b968`,
  `d4fdaa5`, `e8354a8`, `435bcd6`
- No force-push, reset, history rewrite, weakened guard, bundled weights, dataset
  archive, or fabricated license was used.

## Implementation summary

- `LocalModel.kt`: `MODEL_RIGHTS_REVIEWED = true`; `activationAllowed` equals the
  reviewed flag; SHA-256 pin `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`;
  validation-only install/open with a 16 MiB stream cap; blank-frame probe; no
  license-pending enum values.
- `app/build.gradle.kts`: `modelRightsReviewed = true`, validation-only model
  handling, explicit JUnit XML/HTML reporting, no debug asset staging or APK model
  bundling.
- `LocalModelManager.kt` / `ModelPicker.kt`: owner-enabled manual selection and
  ABSENT preview state; no release/license-pending gate and no auto-activation.
- `MainActivity.kt`: owner-enabled import text, metadata prompt, model page gating
  and Persian engineering/about string.
- `.github/workflows/model-contract.yml` / `runtime.yml`: Python heredoc guards,
  `actions/checkout@v4`, job-level `permissions: contents: read`.
- `.github/workflows/android.yml`: YAML-safe quoted guard name, JUnit 4 `GuardsTest`,
  `PipelineFrameProcessorTest` discovery, test totals guard.
- Stale UI expectations updated in `AdaptiveNavigationTest.kt`,
  `ResponsiveOperationalNavigationTest.kt` and `OperationalScreensAuditTest.kt`.

## CI evidence for final commit

Run `52893910990` (Android CI), `52893910899` (runtime smoke) and
`52893910928` (model contract) completed **success** for `3e06353`; duplicate Android CI run
`52893906221` also succeeded. The preceding code commit `591b19f` also passed
`52892154105`, `52892154114` and `52892154106`. Final docs-only commit `e3d4b83` passed
Android CI `52894483249` with the same green job set.

- `build-test-lint` job `163746526136`: success, `BUILD SUCCESSFUL`.
- Guard result: `{'tests': 282, 'skipped': 0, 'failures': 0, 'errors': 0}`.
- Required classes all non-empty: IranianYoloTest 10, PlateSessionTest 11,
  ModelTensorContractTest 4, PipelineFrameProcessorTest 1,
  FrameEvidenceSelectionTest 2, OpaquePassageRegressionTest 3,
  CameraPreviewStatusTest 4, DomainMappersTest 8, ZipExporterTest 16.
- `dataset-tests` and `local-agent-tests`: success.
- `synthetic-emulator`: skipped (not a real failure; no emulator marker/dispatch).
- Earlier `703af24` run failed only because `AdaptiveNavigationTest` still asserted
  the offline picker was absent from the import page; `591b19f` corrects that to
  `performScrollTo().assertIsDisplayed()`.

## Limits and non-claims

- No model weights, model assets, dataset archives or fabricated license are committed.
  `model-assets/` contains only `.gitkeep` and `manifest.json`.
- No real inference, accuracy, speed, RAM, document-provider behavior or process-death
  recovery was measured. `ModelRuntimeTest` skips without a model artifact/contract.
- The synthetic emulator job is SKIPPED on this branch; it is not evidence of device
  acceptance.
- No Android SDK/Gradle/Kotlin compiler/bash locally; all verification was CI-based.
- Upstream weight/data rights remain NOT VERIFIED. Owner risk acceptance is personal,
  non-commercial, documentary only; commercial use, redistribution and public APK
  distribution remain NO.

## Next tasks

1. Owner-device acceptance with the owner's own pinned model, following `PHONE_TEST.md`,
   and record device/OS, APK hash, model status, review/export and recovery.
2. Optional: merge PR #22 only after an explicit owner decision; the branch and PR are
   green and mergeable as of `3e06353` (code `591b19f`).
3. Independent accuracy/latency/physical-device validation remains outstanding.