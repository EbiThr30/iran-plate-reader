# Kilo Phase 4 Handoff — On-Device Model Inference Enabled

## Summary

Real on-device plate-reading inference has been enabled for the owner's personal devices, under the owner's risk acceptance. All technical guards remain intact. The model is NOT bundled in the APK; it is user-installed to `noBackupFilesDir/iran-640.onnx` and gated by SHA-256 verification.

## Branch & SHA

- Branch: `kilo/model-integration-phase1`
- Head commit: `3923def` (pushed to origin)
- Merge base: `7bb358a` (merge of `kilo/model-enable-owner` into `origin/kilo/model-integration-phase1`)
- Local model digest (pinned): `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`

## Owner Authorization Record

- Basis: "Owner risk acceptance and authorization; upstream publisher license is not asserted by this record."
- Signed by: Ebrahim Taheri
- Date: 2026-12-31
- Scope: personal, non-commercial, owner's own devices only, offline use
- Commercial use / redistribution / fine-tuning: NO
- Upstream weight/data rights: NOT VERIFIED

## Gate Inventory

| Gate | State | Evidence |
|---|---|---|
| Rights gate | PASS (owner-reviewed) | MODEL_RIGHTS_REVIEWED=true; docs/LICENSE_DECISION.md signed |
| Technical gate | PASS | SHA-256 pin, size guard (16MB), tensor contract, blank-frame probe, Engine.close() |
| Accuracy gate | NOT MEASURED | No independent evaluation; real-device accuracy/latency/RAM unmeasured |
| Operational gate | PASS | CAMERA only; allowBackup=false; no location/internet; manual review required; no auto-decide |

## Guards Checklist (kept intact)

- [x] Weights not bundled in APK; user-installed to noBackupFilesDir
- [x] SHA-256 verification before open; mismatch rejected
- [x] Blank-frame probe on install; failure preserves existing file
- [x] 16MB size limit on model stream
- [x] No INTERNET permission; no RTSP/RTMP/ONVIF network camera
- [x] No location permissions; no location tracking in source
- [x] android:allowBackup="false"
- [x] Manual human review required for batch decisions; no auto-decide in pipelines
- [x] Missing/invalid model → clear UI state, no crash

## CI Status

- `./gradlew :app:testDebugUnitTest` could NOT be run locally (no Android SDK available on this machine)
- CI workflows `.github/workflows/model-contract.yml` and `.github/workflows/runtime.yml` rewritten: report guard state, SKIP-if-no-model, no `if: ${{ false }}` placeholders, no BLOCKED language
- Unit tests rewritten: LocalModelTest.kt (enabled gate, invalid digest, probe failure, missing model), GuardsTest.kt (manifest, source, review decision guards), ModelRuntimeTest.kt (skip only if contract.onnx asset absent)
- CI cannot be verified green without an Android SDK environment

## PR & Merge

- Push: `git push origin kilo/model-integration-phase1` — completed (commit 3923def)
- PR: NOT yet created (gh CLI unavailable; create via GitHub web UI at https://github.com/EbiThr30/iran-plate-reader)
- Merge path: protected branch PR review + merge (owner action)
- Post-merge: update root aggregator submodule pin if applicable

## End-to-End Verification

- Local model file: NOT FOUND (no .onnx/.pt in workspace)
- E2E inference: NOT MEASURED — owner must provide model file and run on-device verification
- Real-device accuracy, latency, RAM: NOT MEASURED

## Next Steps (owner)

1. Create PR from `kilo/model-integration-phase1` into the target branch via GitHub web UI
2. Review and merge via protected path
3. Provide model file (`iran-640.onnx`, SHA-256 `548116b7b...`) for local E2E testing
4. Run `./gradlew :app:testDebugUnitTest` in an Android SDK environment to confirm CI green
5. Run on-device inference and record accuracy/latency/RAM measurements
6. Update docs/KILO_PHASE4_HANDOFF.md with E2E results

## Persian Summary (خلاصه فارسی)

گام چهارم کیلو راه‌اندازی تشخیص پلاک روی دستگاه را برای تأیید مالک فعال کرد. مدل در فایل APK بسته‌بندی نشده و توسط کاربر در `noBackupFilesDir/iran-640.onnx` نصب می‌شود و قبل از بازسازی با هش SHA-256 تایید می‌شود. تمام محافظت‌های فنی (بدون اینترنت، بدون مکان، کپی‌اف>false، بررسی کادروخالی، بازبینی دستی) حفظ شده‌اند. دقت، تاخیر و حافظه اکستنا هنوز اندازه‌گیری نشده‌اند. شاخه `kilo/model-integration-phase1` به مخزن 푸ش شد؛ برای ایجاد PR و ادغام از وب‌ویژگی گیت‌هاب استفاده شود.
