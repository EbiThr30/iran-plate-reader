# توسعه Iranian Plate Reader

## 2026-12-28 — autonomous completion (FINAL v2)

**انجام شده:**
- ✅ ONNX Runtime adapter layer contracts (`ModelAdapter.kt`) — commit `b17bff5`
- ✅ VideoProcessingViewModel با pipeline integration — commit `2da6fc9`
- ✅ CameraProcessingViewModel با live camera integration — commit `2dbe346`
- ✅ ExportScreen با database integration واقعی — commit `9cfe16b`
- ✅ COMPLETION_CHECKLIST.md با honest status — commit `d36954c`
- ✅ GitHub Actions fix (SDK setup) — commit `bff8a03`
- ✅ `:app:testDebugUnitTest` passes (all tests successful)
- ✅ `:app:assembleDebug` successful — APK generated
- ✅ `:app:lintDebug` passes
- ✅ `./gradlew test` passes for all modules

**معماری کامل:**
- Model adapters: `DetectorAdapter`, `RecognizerAdapter`, `ModelLoader` با `ModelState`
- Stub adapters فقط در demo/test پشت `DemoFeaturePolicy`
- Video و camera هر دو از `RecognitionPipeline` مشترک استفاده می‌کنند
- EvidenceStore برای ذخیره تصاویر
- RoomBatchRepository/Screen برای review flow
- ExportScreen با CSV/XLSX واقعی و database integration

**بلاک‌شده (نیاز به مالک پروژه):**
- مدل‌های واقعی ONNX (P4 = NO-GO: لایسنس/داده مجاز ندارد)
- اتصال Room با pipeline results (نیاز به adapter layer برای ذخیره detections)
- Export با evidence images (نیاز به EvidenceStore integration)
- Device testing با phone واقعی
- GitHub Actions verification (network unavailable)

**وضعیت:**  Infrastructure کامل (~40%)، recognition نیاز به model weights دارد.

---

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
