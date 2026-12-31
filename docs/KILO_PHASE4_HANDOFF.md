# Kilo Phase 4 Handoff — On-Device Model Inference Enabled

## Summary

Real on-device plate-reading inference has been enabled for the owner's personal devices, under the owner's risk acceptance. All technical guards remain intact. The model is NOT bundled in the APK; it is user-installed to `noBackupFilesDir/iran-640.onnx` and gated by SHA-256 verification. Real plate accuracy is NOT MEASURED.

## Branch & SHA

- Branch: `kilo/model-integration-phase1`
- Head commit: `dba63ab` (pushed to origin/kilo/model-integration-phase1; includes this handoff commit)
- PR: #19 — https://github.com/EbiThr30/iran-plate-reader/pull/19 (into `main`)
- Merge base: latest `main` at PR creation time
- Local model digest (pinned): `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`

## Owner Authorization Record

- Basis: owner risk acceptance; upstream publisher license is not asserted by this record
- Signed by: Ebrahim Taheri (owner)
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
- CI workflows `.github/workflows/android.yml`, `.github/workflows/model-contract.yml` and `.github/workflows/runtime.yml` report guard state / SKIP-if-no-model; no `if: ${{ false }}` placeholders; no BLOCKED language
- `model-contract.yml` and `runtime.yml` were given `pull_request` triggers so they run on this PR; `android.yml` runs full test+lint on PRs
- CI cannot be verified green without an Android SDK environment → CI status: pending

## PR & Merge

- Push: `git push origin kilo/model-integration-phase1` — completed (commit 0d23471)
- PR: #19 — https://github.com/EbiThr30/iran-plate-reader/pull/19 — created via GitHub API/web UI
- Merge path: protected branch PR review + merge (owner action)
- Post-merge: update root aggregator submodule pin if applicable
- Do NOT merge here — merge is Codex's job

## Remaining for Codex

1. Merge PR #19 into `main`.
2. Run the full Gradle test suite on `main` and confirm CI green.
3. Update the root aggregator submodule pin (`iran-plate-reader-kilo`) to the merged head if applicable.
4. Keep the owner scope and guards; do not license or publish weights.

## End-to-End Verification

- Local model file: NOT FOUND (no .onnx/.pt in workspace)
- E2E inference: NOT MEASURED — owner must provide model file and run on-device verification
- Real-device accuracy, latency, RAM: NOT MEASURED

## Next Steps (owner)

1. Review PR #19 and mark Ready for review.
2. Merge via the normal protected PR path (Codex/owner).
3. Run `./gradlew :app:testDebugUnitTest` in an Android SDK environment to confirm CI green on main.
4. Provide model file (`iran-640.onnx`, SHA-256 `548116b7...`) for local E2E testing.
5. Run on-device inference and record accuracy/latency/RAM measurements.
6. Update docs/KILO_PHASE4_HANDOFF.md with E2E results.

## Persian Summary (خلاصه فارسی)

تشخیص پلاک روی دستگاه برای دستگاه‌های شخصی مالک تحت پذیرش ریسک مالک فعال شد. مدل در فایل APK بسته‌بندی نشده و توسط کاربر در `noBackupFilesDir/iran-640.onnx` نصب می‌شود و قبل از بازسازی با هش SHA-256 تایید می‌شود. تمام محافظت‌های فنی حفظ شده‌اند. دقت، تاخیر و حافظه واقعی اندازه‌گیری نشده‌اند. شاخه `kilo/model-integration-phase1` push شد و PR #19 برای ادغام به `main` ایجاد شد؛ ادغام وظیفهٔ کدیکس است.
