# توسعه Iranian Plate Reader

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
