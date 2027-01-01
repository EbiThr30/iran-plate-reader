# KILO_UI_HANDOFF — Backend-to-UI Handoff

## 1. Backend contracts available to UI

### EvidenceStore (app/media/EvidenceStore.kt)
- `save(bitmap: Bitmap): EvidenceImageId` — stores JPEG privately, returns opaque ID
- `openImage(id: EvidenceImageId): ExportEvidenceImage?` — opens stored image
- `delete(id: EvidenceImageId): Boolean` — deletes stored image
- Evidence IDs are UUID-based opaque strings; callers must persist them alongside records

### PlateSession (app/media/PlateSession.kt)
- `record(db, store, bitmap, timestampUs, reading)` — persists one observation with frame+crop pair
- Manual corrections survive stronger observations (C02 verified)
- Track expiry: 1.5s gap (1_500_000 µs) creates new track
- `count` property for session track count

### RoomBatchRepository (feature/review)
- `load(batchId)` — loads batch with all plate entries
- ReviewRecord.plate prefers manualPlateText over VehicleResult.plateText
- Batch violation assignment and individual overrides (D02/D03 pending)

### Export (core/export)
- ZIP with Excel workbook + evidence images
- Selected-only vs all export (D06 pending)
- Caps: 2 MiB per image, 8 MiB total (D07 pending)

## 2. Changed APIs

### C06 changes (verified)
- `EvidenceStore.failOnSave(n: Int)` — test seam, internal visibility
- EvidenceStore.save() now throws IOException on injected failure
- Partial writes leave no dangling files (temp file cleanup)

### C03 changes (verified)
- `plateSharpness(luminance, width, height, sample)` in core/fusion/SharpnessScorer.kt
- Pure function, returns [0,1], no wiring yet (C04/C05 pending)

## 3. Required UI integration

- Shared files requiring coordination: ViewModels, camera/video controllers
- Backend changes are backward-compatible; no UI changes needed for C06
- C04 (evidence-to-observation link) blocked pending schema migration approval
- C05 (wiring sharpness into PlateSession) blocked behind C04

## 4. Known conflicts

- UI agent owns: MainActivity.kt, LiveCameraPreview.kt, ModelPicker.kt, RoomBatchScreen.kt, ExportScreen.kt, Compose screens, Theme files, UI components, Navigation UI
- Backend must not modify these files
- If backend change requires UI adaptation, document in this file

## 5. Remaining UI-dependent work

- D04: RTL review screen validation (device)
- E01/E02: Camera zoom/rotation (device)
- R01: Full device acceptance (device)
- All DEVICE tickets require physical phone + authorized footage

## 6. Required integration tests

- ReviewExportIntegrationTest.kt (existing)
- Synthetic 3-record export test (D05 pending)
- Evidence consistency validation (D07 pending)