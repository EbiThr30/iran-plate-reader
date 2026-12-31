# KILO_BACKEND_STATUS — وضعیت Backend

> **وضعیت فعلی / current status:** پذیرش ریسک مالک ۲۰۲۶-۱۲-۳۱ برای استفادهٔ شخصی و غیرتجاری امضا شد. اپ با مدل کاربر‌نصب‌شده و هش SHA-256 بررسی‌شده فعال است و وزنی در APK بسته‌بندی نشده. دقت، تأخیر و حافظه واقعی NOT MEASURED است. این سند پیش از فعال‌سازی را حفظ می‌کند. See `LICENSE_DECISION.md` and `CURRENT_ENGINEERING_STATUS.md`.

## شاخه و HEAD
- شاخه: kilo/continuous-dev
- HEAD: 4df3b1f
- BASE: 30a839e

## تیکت‌های تأییدشده (VERIFIED)
A01, A02, A03, A04, B02, B03, B04, B05, B06, C01, C02, C03, D01, D02, D03
(15/36 = 41.7%)

## تیکت‌های Partial (partial evidence — قبول نشده)
C06: EvidenceStoreTest=5 PASS but same-file reopen/retry evidence missing — REOPENED
D04: repository tests pass (D02/D03) but no active RTL review flow with corrected/rejected/pending records and reopen — eligible, not verified
D05: unit tests pass but no actual nested workbook/image linkage verification — eligible, not verified
D06: formula neutralization verified but no actual selection/rejected count/scope — eligible, not verified
D07: size boundaries/missing image/failed-write partially covered; cancellation and safe partial-file cleanup not implemented — eligible, not verified

## تیکت‌های مسدود (BLOCKED)
- B01: DEVICE (phone + authorized footage)
- E01: DEVICE (phone camera)
- E02: DEVICE (zoom/rotation)
- C04: BLOCKED pending evidence-provenance design — selected_observation_id alone cannot track both OCR-text source and frame/crop-image source when they differ
- C04.a: test-only proposal; no production DB v7 until owner approval
- C05: blocked behind C04
- C07: blocked behind B01, C05, C06

## نتایج تست
- PlateSessionTest: 8 tests, 0 failures, 0 errors
- EvidenceStoreTest: 5 tests, 0 failures, 0 errors
- IranianYoloTest: 9 tests, 0 failures, 0 errors
- PlateParserTest: 15 tests, 0 failures, 0 errors
- SharpnessScorerTest: 5 tests, 0 failures, 0 errors
- LocalModelTest: 4 tests, 0 failures, 0 errors
- PlateReaderDatabaseMigrationTest: 13 tests (7 existing + 6 new C04/C04.a), all PASS on emulator
  - C04 regression: c04SchemaCannotTrackOcrAndImageSourcesIndependently — proves schema gap (no selected_frame_observation_id column)
  - C04.a migration: c04aMigrationPreservesExistingDataAndAddsNullFrameSourceColumn, c04aMigrationTracksOcrSourceAndImageSourceIndependentlyAfterReopen, c04aMigrationEnforcesSameTrackForOcrAndImageObservations (trigger rejects cross-track), c04aMigrationRollbackRemovesColumnAndPreservesOriginalData (DROP INDEX + DROP COLUMN), c04aMigrationAtomicRollbackOnInjectedFailureStaysAtV6 (injected failure, data survives)
- RoomBatchRepositoryTest: editsDecisionsDefaultsAndOverridesSurviveReopen PASS (test assertions corrected: decide() writes PlateEntryEntity.reviewStatus, not VehicleResultEntity.status); invalidBulkSelectionRollsBackAndMissingResultCannotBeReviewed PASS
- ExportSchemaTest: 12 tests, 0 failures, 0 errors
- TabularExporterTest: 5 tests, 0 failures, 0 errors
- ZipExporterTest: 8 tests, 0 failures, 0 errors

## وضعیت Build
- Debug build: previously verified (A04)
- Environment: JDK 17 Temurin + Android SDK (scripts/env.ps1)
- Android SDK: C:\Users\EbiThr\tools\android-sdk
- AVD: Pixel 7 API 36

## ریسک‌های باقی‌مانده
- C04 schema migration needs owner approval (C04.a refined with same-track trigger + index; proposed migration class MIGRATION_6_7 and 6 tests in test file only, 7.json schema created for validation, NOT applied to PlateReaderDatabase.kt schema)
- C05 wiring blocked behind C04
- Q01-Q04, R01-R02 pending

## دسترسی مدل
- Pinned digest: 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
- Release recognition enabled under the 2026-12-31 owner risk acceptance for personal, non-commercial use on the owner's own devices; model is user-installed, SHA-pinned, not bundled.
- No model bundled in APK

## مسدودکننده‌های انتشار Recognition
- P4 activation: owner risk acceptance SIGNED 2026-12-31 for personal/non-commercial use; accuracy NOT MEASURED. Public/commercial release remains unauthorized.
- Device testing requires physical phone
- External camera: not implemented

## اقدام بعدی
- Q01: benchmark metric tests
- Q04: privacy audit
- E03: camera compatibility assessment
- Checklists for Q02/Q03/B01/E01/E02/R01
