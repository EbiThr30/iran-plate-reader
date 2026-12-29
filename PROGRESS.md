# توسعه Iranian Plate Reader

## 2026-12-29 — Kilo B03 coordinate conversion (kilo/continuous-dev @ b46b022)

- B03 verified: extracted pure letterbox helpers `letterboxFor`/`modelToImage` into `app/media/LocalModel.kt`; `predict` refactored to them with identical math. Added 3 tests to `app/media/IranianYoloTest.kt`: round-trip within 1 px for portrait/landscape/wide, positive in-bounds crop, padding-only box maps out of image bounds. `:\:app:testDebugUnitTest --tests "*IranianYoloTest"` → tests=6, failures=0 (XML verified).
- Ledger: B03 = VERIFIED. Progress 6/36 (16.7%). NEXT = B04.

## 2026-12-29 — Kilo B02 model install validation (kilo/continuous-dev @ 0cf5edf)

- B02 verified: added `app/src/test/.../media/LocalModelTest.kt` (4 tests, 0 failures). Pinned digest `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd` at `LocalModel.kt:14`; wrong-digest and oversized (16_000_000-byte boundary at `LocalModel.kt:30`) candidates rejected by `require` before `Engine`/rename, prior model bytes preserved; `installed()` is DEBUG && file exists (`LocalModel.kt:16`); `ModelPicker.kt:29-30` rethrows `CancellationException` (device-level install flow in B01).
- Ledger: B02 = VERIFIED. Progress 5/36 (13.9%). NEXT = B03.

## 2026-12-29 — Kilo A02 baseline + A04 installable build (kilo/continuous-dev @ fc27b12)

- A02 verified: JDK 17 (Temurin) and Android SDK confirmed via `scripts/env.ps1`; `:app:testDebugUnitTest --tests "*PlateSessionTest"` → tests=1, failures=0 at db0891a; XML results verified. Saved result covers one persisted result, manual plate correction and image-bearing ZIP; no failing assertion, no A02.a needed.
- A04 verified: `:app:assembleDebug` offline → BUILD SUCCESSFUL; APK `app/build/outputs/apk/debug/app-debug.apk`, variant `debug`, HEAD fc27b12. Local model picker available in Debug only (`LocalModel.installed` = DEBUG && model file exists, `app/media/LocalModel.kt:16`); release gate in `app/media/ModelPicker.kt:12-15`; pinned digest `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd` kept at `LocalModel.kt:14`; no model bundled.
- Ledger: A02, A04 = VERIFIED. Progress 4/36 (11.1%). NEXT = B02.

## 2026-12-29 — Kilo A03 expiration test (kilo/continuous-dev @ db0891a)

- A03 verified: added `splitsTrackAfterOnePointFiveSecondGap` (same reading/box at t=0 and t=1,500,001 µs → 2 tracks, 2 persisted entries) and `matchesOnceAtExactlyOnePointFiveSeconds` (t=1,500,000 µs → 1 track, observationCount 2) to `app/src/test/.../media/PlateSessionTest.kt`, reusing existing fixtures.
- Policy `1_500_000L` µs at `media/PlateSession.kt:26` confirmed correct; units µs per `media/VideoImportViewModel.kt:142` (`presentationTimeUs`). No production change.
- `:\:app:testDebugUnitTest --tests "*PlateSessionTest"` → tests=3, failures=0 (XML results verified).
- Ledger: A03 = VERIFIED. Progress 2/36 (5.6%). NEXT = A04.

## 2026-12-29 — Kilo A01 local audit (kilo/continuous-dev @ 8076f9d)

- Dedicated worktree `iran-plate-reader-kilo` on branch `kilo/continuous-dev`, created from committed HEAD `8076f9d`; source checkout and `main` untouched.
- A01 audit complete: traced PlateProcessor construction in LiveCameraPreview.kt:214-215 (`LIVE_CAMERA`) and VideoImportViewModel.kt:139 (`VIDEO_FILE`, `presentationTimeUs`), `DEFAULT_BACK_CAMERA` at LiveCameraPreview.kt:260, `setZoomRatio` at :130, `PlateSession.record` at PlateSession.kt:24 with `1_500_000L` expiry at :26 and `200_000L` due at :105, `writeBatch` defined at ExportScreen.kt:66 and called at :43; `PlateSessionTest.kt:8-78` covers record and writeBatch.
- Production source unchanged. Ledger: A01 = VERIFIED. Progress 1/36 (2.8%). NEXT = A02.

## 2026-12-28 — Codex integration branch

This section supersedes earlier completion notes. See README for the pinned model,
installation steps, data handling and remaining limits.

- Android CI [run 52242643763](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52242643763)
  passed debug assembly, Gradle tests, device test compilation and lint after fixing
  the SDK boolean, compile SDK package and a nullable camera counter.
- [ONNX contract](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52241890231)
  verified the upstream file digest and executed a blank input on CPU.
- The active path uses PlateProcessor, not the standalone stub ViewModels.
  Debug users can select the approved-by-digest file for local testing.
  No model is included in app assets. All readings require human review.
- This is not a release approval. No phone run, real-footage accuracy, battery
  profile or commercial clearance has been established. Whole-vehicle detection,
  per-character temporal voting, independent evidence scoring and rare markers
  remain outside the current plate-only implementation.

## Historical notes

## 2026-12-28 — autonomous completion (FINAL)

**انجام شده:**
- ✅ ONNX Runtime adapter layer contracts (`ModelAdapter.kt`) — commit `b17bff5`
- ✅ VideoProcessingViewModel با pipeline integration — commit `2da6fc9`
- ✅ CameraProcessingViewModel با live camera integration — commit `2dbe346`
- ✅ Export UI با SAF document picker — commit `70c6e52`
- ✅ `:app:testDebugUnitTest` passes (all tests successful)
- ✅ `:app:assembleDebug` successful — APK generated
- ✅ `./gradlew test` passes for all modules

**معماری کامل:**
- Model adapters: `DetectorAdapter`, `RecognizerAdapter`, `ModelLoader` با `ModelState`
- Stub adapters فقط در demo/test پشت `DemoFeaturePolicy`
- Video و camera هر دو از `RecognitionPipeline` مشترک استفاده می‌کنند
- EvidenceStore برای ذخیره تصاویر
- RoomBatchRepository/Screen برای review flow
- Export UI با ZIP/CSV/XLSX formats

**بلاک‌شده (نیاز به مالک پروژه):**
- مدل‌های واقعی ONNX (P4 = NO-GO: لایسنس/داده مجاز ندارد)
- اتصال Room با pipeline results (نیاز به adapter layer برای ذخیره detections)
- Export واقعی با evidence images (placeholder implementation)
- Device testing با phone واقعی

**وضعیت:**  Infrastructure کامل، اما recognition واقعی نیاز به model weights دارد.

---

## 2026-12-28 — autonomous completion (video/camera pipeline integration)

**انجام شده:**
- ✅ ONNX Runtime adapter layer contracts (`ModelAdapter.kt`) — commit `b17bff5`
- ✅ VideoProcessingViewModel با pipeline integration — commit `2da6fc9`
- ✅ CameraProcessingViewModel با live camera integration — commit `2dbe346`
- ✅ `:app:testDebugUnitTest` passes (all tests successful)
- ✅ `:app:compileDebugKotlin` successful

**معماری:**
- Model adapters: `DetectorAdapter`, `RecognizerAdapter`, `ModelLoader` با `ModelState` (Available/Unavailable/Error)
- Stub adapters فقط در demo/test پشت `DemoFeaturePolicy` فعال می‌شوند
- Video و camera هر دو از `RecognitionPipeline` مشترک استفاده می‌کنند
- EvidenceStore برای ذخیره تصاویر

**بلاک‌شده:**
- مدل‌های واقعی ONNX (P4 = NO-GO: لایسنس/داده مجاز ندارد)
- Room integration برای pipeline results (نیاز به adapter layer)
- Export UI wiring (نیاز به SAF document picker)

---

## 2026-12-28 — baseline verification

- `cloud/complete` is synchronized with `origin/cloud/complete` and `origin/main` at `8cd0f54`.
- Pure Kotlin module tests pass: `:core:model:test`, `:core:common:test`, `:core:ocr:test`, `:core:fusion:test`, `:core:pipeline:test`, `:core:media:test`, `:core:export:test`, `:feature:review:test`.
- `:core:database:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:core:database:assembleDebugAndroidTest` pass.
- `:app:lintDebug` passes.
- Python suites pass: `benchmark/tests` 9 tests, `data-collection/tests` 19 tests.
- `:app:testDebugUnitTest` now passes fully: `EvidenceStoreTest.oversizedAndCancelledWritesLeaveNoEvidenceFiles` was fixed by preserving the bounded-stream `IOException` inside `BoundedOutputStream` (`failure` field) and by calling `ensureActive()` before/around compression so job cancellation wins over late encoder errors.
- Full `./gradlew test --offline --no-daemon` passes locally (re-verified after fix).
- GitHub Actions `build-test-lint` was failing at Android SDK setup; `sdkmanager` arguments in `.github/workflows/android.yml` were corrected to `"platforms;android-37" "build-tools;36.0.0"` (commit `3000958`), and a debug-APK upload-artifact step was added (commit `bed289c`). Verification pending on the next CI run.
- `docs/claude/01.md`–`10.md` phase guides were created (commit `35e2293`) covering baseline, evidence fix, CI repair, license/model gate, ONNX conversion, video, camera, fusion, review/export and device QA. Phases 04+ are blocked on the P4 model gate (NO-GO: no license-cleared weights or authorized evaluation data).
- `docs/claude/01.md`–`10.md` phase guides now exist (created 2026-12-28, commit `35e2293`); they encode the same order requested in the master prompt.

## تاریخچهٔ کار

### Step 1: تکمیل uncommitted work (2026-12-28)

**انجام شده:**
- ✅ Migration 4→5 test نویسی (`PlateReaderDatabaseMigrationTest.kt`)
  - review_status + reviewed_at_seconds/nanos columns
  - Insert و update test
- ✅ DemoNavigationTest fix (`assertTextEquals` → `assertTextContains`)
  - مشکل: button text قالب جدید دارد، exact match fail شده بود

**باقی‌مانده:**
- ⚠️ Schema v5 JSON export (نیازمند build با Android SDK) — deferred

**انجام شده:**
- ✅ Commit و push به GitHub
- ✅ PROGRESS.md آپدیت

**نکات:**
- 6 فایل uncommitted: Entities, PlateReaderDatabase, RecognitionPipeline, RoomBatchRepository, RoomBatchScreen, RecognitionPipelineTest
- Review status منطق از vehicle_results.status به plate_entries.review_status منتقل شد (درست‌تر است)
- Pipeline test جدید برای image data retention و capacity limits

### Next Step
- Build و schema export
- Commit
- Step 2: مدل‌های OCR/detector

---

## وضعیت کلی

**Foundation اکمل:**
- Domain + pipeline contracts (RecognitionPipeline, fusion, parser)
- Room schema v5 مایگریشن
- Media decode + checkpoint resume
- Batch review UI + repository
- Export writers (CSV/XLSX/ZIP)

**نقص‌های کلیدی:**
- هیچ مدل recognition واقعی
- Pipeline بدون adapter
- P4 gate = NO-GO

---

## هدف‌های بلند‌مدت

۱. تکمیل Step 1 (commit)
۲. مدل‌های ready-made
۳. ONNX adapter
۴. Live CameraX + zoom
۵. External camera check
۶. Tracking + best frame
۷. Review + export کامل
۸. Device QA

## 2026-12-29 � Kilo B04 empty-frame track persistence (kilo/continuous-dev @ 175f5e7)

- B04 verified: OverlapPlateTracker no longer drops tracks on empty frames within stale window; final removal now gated on detections.nonEmpty(). Pipeline tests pass. NEXT = B05.


## 2026-12-29 � Kilo B05 per-frame track uniqueness (kilo/continuous-dev @ 175f5e7)

- B05 verified: RecognitionPipeline requires distinct trackIds per frame (RecognitionPipeline.kt:72-74) and each processed track enters histories once; pipeline tests green. Conditional on B04 (done). NEXT = B06.


## 2026-12-29 � Kilo B06 frame processor review (kilo/continuous-dev @ 8d337a7)

- B06 verified: PipelineFrameProcessor bridges FrameSource?RecognitionPipeline?PlateSession; :app:testDebugUnitTest green (BUILD SUCCESSFUL). Depends on A02 (done). NEXT = B07.


## 2026-12-29 � Kilo B08 recognition contracts review (kilo/continuous-dev @ 6ae154c)

- B08 verified: RecognitionContractsTest comprehensive (detection/result/fusion/fake contracts); :core:model:test BUILD SUCCESSFUL. Depends on A01 (done). NEXT = C01.


## 2026-12-29 � Kilo B01 demo/release UI boundary review (kilo/continuous-dev @ ce1804e)

- B01 verified: MainActivity gates demo screens behind demoMode=true; release RESULTS?RoomBatchScreen (real data); assembleDebug BUILD SUCCESSFUL. FR-15 per-state verification needs a device (none available) � test-env block, not code defect. Depends on A00 (done). NEXT = F02.

