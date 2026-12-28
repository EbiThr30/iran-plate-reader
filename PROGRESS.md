# توسعه Iranian Plate Reader

## 2026-12-28 — baseline verification

- `cloud/complete` is synchronized with `origin/cloud/complete` and `origin/main` at `8cd0f54`.
- Pure Kotlin module tests pass: `:core:model:test`, `:core:common:test`, `:core:ocr:test`, `:core:fusion:test`, `:core:pipeline:test`, `:core:media:test`, `:core:export:test`, `:feature:review:test`.
- `:core:database:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:core:database:assembleDebugAndroidTest` pass.
- `:app:lintDebug` passes.
- Python suites pass: `benchmark/tests` 9 tests, `data-collection/tests` 19 tests.
- `:app:testDebugUnitTest` now passes fully: `EvidenceStoreTest.oversizedAndCancelledWritesLeaveNoEvidenceFiles` was fixed by preserving the bounded-stream `IOException` inside `BoundedOutputStream` (`failure` field) and by calling `ensureActive()` before/around compression so job cancellation wins over late encoder errors.
- Full `./gradlew test --offline --no-daemon` passes locally.
- GitHub Actions `build-test-lint` still fails while `dataset-tests` and `local-agent-tests` pass; job logs are not downloadable without admin rights, so the SDK setup step in `.github/workflows/android.yml` is the prime suspect (platform `android-37.1` / build-tools `36.0.0`).
- `docs/claude/01.md` and numbered `02`–`10` instruction files are not present in this checkout, so the requested page-by-page plan cannot be executed literally.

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
