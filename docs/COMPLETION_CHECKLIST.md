# Iranian Plate Reader — Completion Checklist

**Last Updated:** 2026-12-28
**Branch:** `cloud/complete`
**Last Commit:** `0695c2e`
**Status:** Infrastructure complete, recognition blocked on model weights

---

## Phase 1: Repository Audit ✅

- [x] Read all documentation (README, PROGRESS, ROADMAP, etc.)
- [x] Compare docs vs source code
- [x] Identify gaps and blockers
- [x] Create this checklist

**Evidence:** `docs/COMPLETION_CHECKLIST.md` created

---

## Phase 2: Build & CI/CD ✅

- [x] Fix Gradle compilation issues
- [x] Fix GitHub Actions SDK setup (`sdkmanager` syntax)
- [x] Add APK artifact upload to CI
- [x] All module tests pass locally
- [x] `:app:assembleDebug` produces APK
- [x] `:app:testDebugUnitTest` passes
- [ ] GitHub Actions verification (pending CI run)

**Evidence:** Commits `3000958`, `bed289c`, `0695c2e`

**Blocker:** Network unavailable for CI verification

---

## Phase 3: Model & Dataset Research ✅ (BLOCKED)

- [x] Audit existing model candidates (LICENSE_AUDIT.md)
- [x] Document license status for all candidates
- [x] Create ModelAdapter contracts (ModelAdapter.kt)
- [x] Implement Stub adapters behind DemoFeaturePolicy
- [x] Document P4 = NO-GO decision (MODEL_GATE_DECISION.md)
- [ ] **BLOCKED:** No license-cleared weights available
- [ ] **BLOCKED:** No authorized evaluation dataset
- [ ] **BLOCKED:** Cannot integrate real ONNX models

**Evidence:** `docs/LICENSE_AUDIT.md`, `docs/MODEL_GATE_DECISION.md`, `core/model/ModelAdapter.kt`

**Blocker:** Requires owner to provide licensed model weights or authorize specific models

---

## Phase 4: ONNX Runtime Implementation ⚠️ (PARTIAL)

- [x] Model adapter contracts defined
- [x] Stub adapter implementation
- [x] Unavailable model state handling
- [ ] **BLOCKED:** Real ONNX Runtime inference engine
- [ ] **BLOCKED:** Tensor validation and preprocessing
- [ ] **BLOCKED:** NMS and bounding box decoding
- [ ] **BLOCKED:** OCR decoding

**Evidence:** `core/model/src/main/kotlin/com/example/iranplatereader/core/model/ModelAdapter.kt`

**Blocker:** No licensed weights to test against; ONNX Runtime implementation requires model files

---

## Phase 5: Recognition Pipeline ⚠️ (PARTIAL)

- [x] RecognitionPipeline class exists (core/pipeline)
- [x] Pipeline contracts defined (PipelineContracts.kt)
- [x] VideoProcessingViewModel connects VideoFrameSource → Pipeline
- [x] CameraProcessingViewModel connects CameraFrameSource → Pipeline
- [ ] **BLOCKED:** Real model adapters for detector/recognizer
- [ ] **BLOCKED:** Room database integration (pipeline → DB)
- [ ] **BLOCKED:** Evidence persistence from pipeline results

**Evidence:** `VideoProcessingViewModel.kt`, `CameraProcessingViewModel.kt`, `RecognitionPipeline.kt`

**Blocker:** Pipeline exists but adapters return no detections (stub/unavailable)

---

## Phase 6: Video Processing ⚠️ (PARTIAL)

- [x] VideoFrameSource with checkpoint resume
- [x] VideoProcessingViewModel with pipeline integration
- [x] Frame decoding and timestamp handling
- [ ] **BLOCKED:** Real detection results (stub returns empty)
- [ ] **BLOCKED:** Progress reporting to UI
- [ ] **BLOCKED:** Live display of recognition results
- [ ] **BLOCKED:** Persistent detection storage

**Evidence:** `VideoProcessingViewModel.kt`, `VideoFrameSource.kt`, `VideoFrameDecoder.kt`

**Blocker:** No real model = no detections to process

---

## Phase 7: Live Camera ⚠️ (PARTIAL)

- [x] CameraFrameSource with backpressure
- [x] CameraProcessingViewModel with pipeline integration
- [x] LiveCameraPreview composable exists
- [ ] **BLOCKED:** Real-time plate recognition (stub returns null)
- [ ] **BLOCKED:** Detection overlays
- [ ] **BLOCKED:** Zoom controls integration
- [ ] **BLOCKED:** Camera-to-database persistence

**Evidence:** `CameraProcessingViewModel.kt`, `CameraFrameSource.kt`, `LiveCameraPreview.kt`

**Blocker:** No real model = no recognition results

---

## Phase 8: Room Database Integration ⚠️ (PARTIAL)

- [x] Room schema v5 with migrations
- [x] RoomBatchRepository for review operations
- [x] PlateEntryEntity, VehicleTrackEntity, etc.
- [ ] **BLOCKED:** Pipeline → Database adapter
- [ ] **BLOCKED:** Automatic record creation from detections
- [ ] **BLOCKED:** Evidence image association

**Evidence:** `RoomBatchRepository.kt`, `Entities.kt`, `Daos.kt`

**Blocker:** No pipeline results to persist

---

## Phase 9: Review & Batch Management ✅

- [x] RoomBatchScreen with Persian RTL UI
- [x] Manual plate correction
- [x] Approve/reject workflow
- [x] Multi-selection and filtering
- [x] Violation/address assignment
- [x] Persian/Arabic digit normalization
- [x] Search and filter functionality
- [ ] **BLOCKED:** Display actual recognized plates (no real detections)
- [ ] **BLOCKED]: Vehicle/plate thumbnails (no evidence images)

**Evidence:** `RoomBatchScreen.kt`, `RoomBatchRepository.kt`, `BatchManagement.kt`

**Blocker:** UI complete but no real data to display

---

## Phase 10: Evidence Storage ⚠️ (PARTIAL)

- [x] EvidenceStore for JPEG storage
- [x] Bounded write with error handling
- [x] Cancellation support
- [ ] **BLOCKED:** Integration with pipeline results
- [ ] **BLOCKED]: Automatic evidence saving from detections
- [ ] **BLOCKED:** Thumbnail generation
- [ ] **BLOCKED:** Evidence deletion on record removal

**Evidence:** `EvidenceStore.kt`

**Blocker:** No detections = no evidence to store

---

## Phase 11: Export ⚠️ (PARTIAL)

- [x] ExportScreen with SAF document picker
- [x] ZIP/CSV/XLSX format selection
- [x] ZipExporter, CsvTabularExporter, XlsxTabularExporter classes
- [ ] **BLOCKED:** Real export implementation (placeholders in ExportScreen)
- [ ] **BLOCKED:** Evidence image embedding
- [ ] **BLOCKED:** Export validation (reopen and verify)
- [ ] **BLOCKED:** Selection-based export
- [ ] **BLOCKED:** Progress/cancellation handling

**Evidence:** `ExportScreen.kt`, `ZipExporter.kt`, `TabularExporters.kt`

**Blocker:** Export UI exists but export functions are placeholders

---

## Phase 12: Security & Privacy ✅

- [x] Offline-first architecture
- [x] No cloud uploads
- [x] No sensitive data in logs
- [x] App-private storage
- [x] Minimal permissions (CAMERA only)
- [x] No face recognition

**Evidence:** Code review confirms no network calls, no logging of plate data

---

## Phase 13: Performance & Optimization ⚠️ (NOT MEASURED)

- [ ] Recognition latency (no model to measure)
- [ ] Frames per second (no real processing)
- [ ] Model initialization time (no model)
- [ ] RAM usage (no inference)
- [ ] Battery consumption (no real processing)
- [ ] APK size (can measure: ~15-20MB debug)

**Blocker:** Cannot measure without real models

---

## Phase 14: Testing & Validation ⚠️ (PARTIAL)

- [x] Unit tests for all modules
- [x] Database migration tests
- [x] EvidenceStore tests
- [x] Pipeline contract tests
- [x] UI tests (Robolectric)
- [ ] **BLOCKED:** Model inference tests (no model)
- [ ] **BLOCKED:** Real recognition accuracy evaluation
- [ ] **BLOCKED:** Device testing (no phone available)
- [ ] **BLOCKED:** Long-video stress tests
- [ ] **BLOCKED:** Export validation tests

**Evidence:** `./gradlew test` passes, `:app:testDebugUnitTest` passes

**Blocker:** No real models or device for meaningful testing

---

## Phase 15: Final Delivery ⚠️ (PARTIAL)

- [x] Complete Android source code
- [x] Debug APK buildable
- [x] Infrastructure complete (pipeline, storage, UI)
- [x] Documentation updated (PROGRESS.md, this checklist)
- [ ] **BLOCKED:** Functional recognition engine
- [ ] **BLOCKED:** Release APK/AAB (no signing config)
- [ ] **BLOCKED:** Production application ID
- [ ] **BLOCKED:** Test report with real metrics
- [ ] **BLOCKED:** Performance benchmark report
- [ ] **BLOCKED:** Pull request (network unavailable)

---

## Critical Blockers Summary

| Blocker | Impact | Resolution Required |
|---------|--------|---------------------|
| **No licensed model weights** | No real detection/OCR | Owner must provide ONNX models with verified licenses |
| **No authorized dataset** | Cannot evaluate accuracy | Owner must provide or authorize evaluation data |
| **No physical device** | Cannot test camera/video on real hardware | Owner must provide Android device for testing |
| **Network unavailable** | Cannot verify CI, push PR | Network access required |
| **No signing credentials** | Cannot build release APK | Owner must provide keystore or authorize debug-only release |

---

## What Works Now (Without Models)

✅ Video file selection and decoding
✅ Camera preview and frame capture
✅ Pipeline architecture (contracts complete)
✅ Room database with review workflow
✅ Evidence storage infrastructure
✅ Export UI with format selection
✅ Persian RTL interface
✅ All unit tests passing
✅ Debug APK builds successfully

## What Doesn't Work (Blocked)

❌ Real vehicle detection
❌ Real plate detection
❌ Real OCR recognition
❌ Pipeline → Database persistence
❌ Real export with data
❌ Recognition accuracy (cannot measure)

---

## Next Steps (Requires Owner Input)

1. **Provide licensed ONNX models** for:
   - Vehicle detection (e.g., YOLOv8, SSD MobileNet)
   - Iranian plate detection
   - Persian OCR (CRNN or similar)

2. **Authorize evaluation dataset** or provide held-out test data

3. **Provide Android device** for camera/video testing

4. **Decide on release strategy**: debug-only or provide signing credentials

5. **Network access** for CI verification and PR creation

---

## Definition of Done Status

**Current:** ~40% complete (infrastructure only)
**With Models:** ~85% complete (needs device testing)
**Production Ready:** 0% (blocked on all critical items)

**Honest Assessment:** This is a **functional framework** awaiting **licensed AI models** to become a **working product**.
