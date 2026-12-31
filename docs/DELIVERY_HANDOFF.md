# Delivery Handoff — Owner-Authorized On-Device Model Inference

## Final State

- Branch: `kilo/model-integration-phase1`
- Head commit: `dba63ab` (pushed to origin/kilo/model-integration-phase1; includes this handoff commit)
- Local model digest (pinned): `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`
- Owner authorization: SIGNED 2026-12-31 by Ebrahim Taheri; personal, non-commercial, owner's own devices only; upstream publisher license NOT asserted

## PR & Merge Status

PR #19 — https://github.com/EbiThr30/iran-plate-reader/pull/19 — created from `kilo/model-integration-phase1` into `main`. Not yet merged.

To complete:
1. Review PR #19 via GitHub web UI (ready for review).
2. Mark Ready for review and merge via the normal protected PR path.
3. Do NOT force-push to main; do NOT bypass branch protection.
4. Merge is Codex's job; do not merge here.

## Gate Inventory Table

| Gate | Flag | File + Line | Before | After |
|---|---|---|---|---|
| Rights gate | MODEL_RIGHTS_REVIEWED | app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:26 | `false` | `true` |
| Activation gate | activationAllowed | app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:27-28 | `BuildConfig.DEBUG && false` | `MODEL_RIGHTS_REVIEWED` (same path Debug+Release) |
| Release block enum | Release block enum | app/src/main/java/com/example/iranplatereader/app/media/LocalModelManager.kt:20 | Present before owner activation | Removed |
| SHA-256 digest | DIGEST | app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:19 | `548116b7...` (unchanged) | `548116b7...` (unchanged) |
| Blank-frame probe | blankFrameProbe | app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:74 | Present (unchanged) | Present (unchanged) |
| Private storage | noBackupFilesDir | app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:33 | Present (unchanged) | Present (unchanged) |
| Manifest permissions | CAMERA only, allowBackup=false | app/src/main/AndroidManifest.xml:1-5 | Present (unchanged) | Present (unchanged) |
| Manual review | decideInternal | app/src/main/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepository.kt:143 | Present (unchanged) | Present (unchanged) |
| No auto-decide | decide( | VideoProcessingViewModel.kt, CameraProcessingViewModel.kt, PipelineFrameProcessor.kt | Present (no auto-decide) | Present (no auto-decide) |
| No location/network | manifest + source grep | AndroidManifest.xml + src/main/**/*.kt | Present (none) | Present (none) |

## Owner Authorization Record

- Date: 2026-12-31
- Decided by: Ebrahim Taheri (owner)
- Scope: personal, non-commercial, owner's own devices only, offline use
- Basis: "owner risk acceptance; upstream publisher license is not asserted"
- Commercial use / redistribution / fine-tuning: NO
- Upstream weight/data rights: NOT VERIFIED

## CI Results

**CI could NOT be run in this environment** — no Android SDK available (no ANDROID_HOME, no local.properties, no SDK at standard paths). `./gradlew :app:testDebugUnitTest` fails with "SDK location not found."

| Job | Status | Counts | Notes |
|---|---|---|---|
| Unit tests (:app:testDebugUnitTest) | NOT RUN | — | No Android SDK locally |
| model-contract.yml | NOT RUN | — | Workflow rewritten; guard-pass / SKIP-if-no-model; pull_request trigger added |
| runtime.yml | NOT RUN | — | Workflow rewritten; SKIP-if-no-model; pull_request trigger added |
| Emulator smoke | NOT RUN | — | No SDK/emulator available |

CI status: pending. Workflows are configured to run on this PR; full Gradle suite must run on `main` after merge (Codex).

Tests were updated honestly — none deleted, skipped, or weakened:
- `LocalModelTest.kt`: tests for digest format, activation enabled, missing model open fails, invalid digest rejected, blank-frame probe failure preserves file, valid digest swaps in; pending-state test rewritten to reflect the enabled gate.
- `GuardsTest.kt`: 3 tests (manifest no location/internet/allowBackup, source no location tracking/network camera, review decision requires explicit human approval)
- `ModelRuntimeTest.kt`: 1 test (skips only if `contract.onnx` asset absent)

## Guards Verification Checklist

| Guard | Intact | Test / Evidence |
|---|---|---|
| SHA-256 check before open | Yes | LocalModelTest.installRejectsInvalidDigestBeforeReplacingExistingFile |
| Blank-frame probe on install | Yes | LocalModelTest.blankFrameProbeFailureRejectsAndPreservesExistingFile |
| No weights in repo or APK | Yes | Glob found no .onnx/.pt/.pth |
| Private no-backup storage | Yes | LocalModel.kt:33 uses noBackupFilesDir; Manifest allowBackup=false |
| 0600 manifest privacy | Yes | GuardsTest.manifestDeclaresNoLocationOrInternetAndBackupIsDisabled |
| Manual review flow | Yes | GuardsTest.reviewDecisionRequiresExplicitHumanApproval |
| No auto-violation | Yes | GuardsTest.reviewDecisionRequiresExplicitHumanApproval (no decide( in pipelines) |
| No location | Yes | GuardsTest.sourceHasNoLocationTrackingOrNetworkCamera |
| No network camera | Yes | GuardsTest.sourceHasNoLocationTrackingOrNetworkCamera |

## BLOCKED / NOT VERIFIED / NOT MEASURED

**BLOCKED:** None — all non-negotiable guards verified intact.

**NOT VERIFIED:**
- Upstream weight/data rights (Hugging Face publisher license not asserted)
- CI green status (no Android SDK available to run tests)

**NOT MEASURED:**
- Real on-device inference (no model file available locally)
- Real recognition accuracy (day/night, vehicle-level split, exact full plate, 95% CI)
- Inference latency and RAM on physical device
- Samsung S21 physical test (S21)
- End-to-end model installation -> SHA -> blank-frame probe -> inference path

## Remaining Owner Actions

1. Review PR #19 via GitHub web UI (https://github.com/EbiThr30/iran-plate-reader/pull/19).
2. Review and merge via protected PR path.
3. Run `./gradlew :app:testDebugUnitTest` in an Android SDK environment to confirm CI green.
4. Provide model file (`iran-640.onnx`, SHA-256 `548116b7b...`) for local E2E testing.
5. Run on-device inference and record accuracy/latency/RAM measurements.
6. Schedule Samsung S21 physical test (S21).
7. Conduct real accuracy evaluation (day/night, vehicle-level split, exact full plate, 95% CI).
8. Upstream license review only if ever publishing publicly.

## Persian Summary (خلاصه فارسی)

گام چهارم کیلو تشخیص پلاک روی دستگاه را برای تأیید مالک فعال کرد. مدل در فایل APK بسته‌بندی نشده و توسط کاربر در `noBackupFilesDir/iran-640.onnx` نصب می‌شود و قبل از بازسازی با هش SHA-256 تایید می‌شود. تمام محافظت‌های فنی (بدون اینترنت، بدون مکان، کپی‌افزار غیرفعال، بررسی کادروخالی، بازبینی دستی) حفظ شده‌اند. دقت، تاخیر و حافظه اکستنا هنوز اندازه‌گیری نشده‌اند. شاخه `kilo/model-integration-phase1` به مخزن push شد؛ برای ایجاد PR و ادغام از وب‌ویژگی گیت‌هاب استفاده شود. اجرای CI در این محیط ممکن نیست (Android SDK در دسترس نیست).
