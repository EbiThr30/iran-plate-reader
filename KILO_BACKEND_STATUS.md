# KILO_BACKEND_STATUS — وضعیت Backend

## شاخه و HEAD
- شاخه: kilo/continuous-dev
- HEAD: 5dfced3 (+ uncommitted fixes)
- BASE: 30a839e

## تیکت‌های تأییدشده (VERIFIED)
A01, A02, A03, A04, B02, B03, B04, B05, B06, C01, C02, C03, C06
(13/36 = 36.1%)

## تیکت‌های پیاده‌سازی‌شده اما تأییدنشده
- C06: tests now executed and PASS (5/5 EvidenceStoreTest, 0 failures)

## تیکت‌های مسدود (BLOCKED)
- B01: DEVICE (phone + authorized footage)
- E01: DEVICE (phone camera)
- E02: DEVICE (zoom/rotation)
- C04: BLOCKED pending evidence-provenance design — selected_observation_id alone cannot track both OCR-text source and frame/crop-image source when they differ

## نتایج تست
- PlateSessionTest: 8 tests, 0 failures, 0 errors
- EvidenceStoreTest: 5 tests, 0 failures, 0 errors
- IranianYoloTest: 9 tests, 0 failures, 0 errors
- PlateParserTest: 15 tests, 0 failures, 0 errors
- SharpnessScorerTest: 5 tests, 0 failures, 0 errors
- LocalModelTest: 4 tests, 0 failures, 0 errors
- PlateReaderDatabaseMigrationTest: 11 tests (7 existing + 4 new C04/C04.a), all PASS on emulator
- RoomBatchRepositoryTest: editsDecisionsDefaultsAndOverridesSurviveReopen FAILS at line 49 — decide() updates PlateEntryEntity.reviewStatus but test checks VehicleResultEntity.status (pre-existing test/code mismatch); invalidBulkSelectionRollsBackAndMissingResultCannotBeReviewed PASS

## وضعیت Build
- Debug build: previously verified (A04)
- Environment: JDK 17 Temurin + Android SDK (scripts/env.ps1)
- Android SDK: C:\Users\EbiThr\tools\android-sdk
- AVD: Pixel 7 API 36

## ریسک‌های باقی‌مانده
- C04 schema migration needs owner approval (C04.a proposed, not applied)
- C05 wiring blocked behind C04
- D02/D03: RoomBatchRepositoryTest exists but editsDecisionsDefaultsAndOverridesSurviveReopen fails (pre-existing test/code mismatch — decide() updates entry.reviewStatus, test checks result.status)
- D04-D07: not yet tested
- Q01-Q04, R01-R02 pending

## دسترسی مدل
- Pinned digest: 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
- Release recognition gated (LocalModel.installed = DEBUG && file exists)
- No model bundled in APK

## مسدودکننده‌های انتشار Recognition
- P4 model gate: NO-GO (no licensed weights)
- Device testing requires physical phone
- External camera: not implemented

## اقدام بعدی
- C07 (depends on B01, C05, C06) — blocked
- D02/D03 — RoomBatchRepositoryTest exists, one test fails (pre-existing mismatch), investigate before marking verified
- D04-D07 — eligible, not started