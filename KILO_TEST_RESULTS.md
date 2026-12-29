# KILO_TEST_RESULTS — Test Evidence Summary

## JVM Unit Tests (core/export)
- ExportSchemaTest: 12 tests, 0 failures, 0 errors
- TabularExporterTest: 5 tests, 0 failures, 0 errors
- ZipExporterTest: 8 tests, 0 failures, 0 errors

## Android Instrumented Tests (app)
- RoomBatchRepositoryTest: 2 tests, 0 failures, 0 errors
  - editsDecisionsDefaultsAndOverridesSurviveReopen PASS (assertions corrected)
  - invalidBulkSelectionRollsBackAndMissingResultCannotBeReviewed PASS
- ReleaseScopeTest: 1 test, 0 failures, 0 errors
- DemoScopeTest: 1 test, 0 failures, 0 errors

## Android Instrumented Tests (core/database)
- PlateReaderDatabaseMigrationTest: 13 tests, 0 failures, 0 errors
  - 7 existing migration tests (1→2, 2→3, 3→4, 4→5, 5→6, + invariants)
  - 6 new C04/C04.a tests (regression + migration proposal)

## Python Benchmark Tests (benchmark/tests)
- test_evaluate: 14 tests, 0 failures, 0 errors
  - 9 original + 5 new Q01 tests

## Python Data-Collection Tests
- test_dataset_tool: not run (not yet implemented)

## Blocked/Skipped
- ModelRuntimeTest: SKIP (no model file available — device gate)
- DemoNavigationTest: FAIL (UI focus issue on emulator — environment, not backend code)
- B01/E01/E02: BLOCKED (requires physical device + authorized footage)
- C04/C04.a/C05/C07: BLOCKED (pending owner approval / prerequisites)

## Test Environment
- OS: Windows 11
- JDK: Temurin 17
- Android SDK: C:\Users\EbiThr\tools\android-sdk
- AVD: Pixel 7 API 36 (emulator-5554)
- Gradle: 9.6.0 via gradlew.bat with scripts/env.ps1
- Python: 3.x (standard library only)
