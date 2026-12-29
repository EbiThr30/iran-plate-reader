# Test Checklists — Iran Plate Reader

## Q02: Additional Benchmark/Metric Tests
### Required Tests (not yet implemented)
1. **One-to-one matching with vehicle class** — multiple vehicle GT boxes matched to predictions with IoU ≥ threshold
   - Expected: TP=number of matches, FP=remaining predictions, FN=remaining truth
   - Inputs: synthetic JSON with 3+ vehicle GT boxes and 3+ predictions with varying IoU
2. **Missed plate OCR denominator** — missed plate (FN) contributes deletions to edit distance
   - Expected: character_accuracy = 1 - edits/chars where edits includes missed plate text
   - Inputs: 1 GT plate with text, 0 predictions
3. **Unmatched FP plate text excluded** — FP plate text NOT counted in OCR denominators
   - Expected: reference_characters=0, edit_distance=0, character_accuracy=null, exact_plate_accuracy=null
   - Inputs: 0 GT plates, 1+ FP plate predictions
4. **Zero denominator → N/A** — empty ground truth for a class yields null precision/recall
   - Expected: precision=null, recall=null for that class
   - Inputs: 0 GT boxes for vehicle class
5. **Review counts** — TP/FP/FN aggregated across multiple samples
   - Expected: correct aggregate counts across 3+ samples
   - Inputs: 3 samples with varying TP/FP/FN

### Status: 5/5 implemented (Q01 completed)

## Q03: Additional Data-Collection Validation Tests
### Required Tests (not yet implemented)
1. **Dataset tool validation** — test dataset_tool.py with synthetic data
   - Expected: valid dataset manifest, correct schema
   - Inputs: synthetic CSV manifest
2. **Consent and license verification** — verify consent_and_license/ directory
   - Expected: proper consent forms, license documentation
   - Inputs: data-collection/consent_and_license/.gitkeep

### Status: NOT STARTED (eligible)

## B01: OCR Accuracy on Authorized Footage
### Required Inputs
- Authorized test footage (phone camera or external camera)
- Ground-truth plate text annotations
- Device with camera access

### Expected Measurements
1. OCR accuracy per plate (exact match %)
2. Character accuracy (1 - edit_distance/total_chars)
3. Detection precision/recall (vehicle and plate classes)
4. Latency per frame (p50, p95)
5. Memory peak (RSS/PSS)

### Status: BLOCKED — requires physical device + authorized footage

## E01: Live Camera Preview
### Required Inputs
- Physical Android phone with camera
- Camera permission granted
- Model file installed (optional, for recognition)

### Expected Measurements
1. Camera preview starts within 2 seconds
2. Frames captured at ≥15 FPS
3. No crash on second start (frames-once test)
4. Permission denial handled gracefully
5. Frame processing latency < 100ms

### Status: BLOCKED — requires physical phone

## E02: Zoom/Rotation Crop Alignment
### Required Inputs
- Physical Android phone with camera
- Test at 0°, 90°, 180°, 270° rotations
- Test at 1x, 2x, 4x zoom levels

### Expected Measurements
1. Crop region aligns with displayed preview at all rotations
2. Zoom level affects crop region correctly
3. No distortion or misalignment
4. Processing pipeline produces valid crops at all orientations

### Status: BLOCKED — requires physical phone (behind E01)

## R01: Recognition Accuracy on Authorized Data
### Required Inputs
- Licensed model weights (currently NO-GO)
- Authorized test dataset with ground truth
- Physical device for inference

### Expected Measurements
1. Vehicle detection mAP@0.5
2. Plate detection mAP@0.5
3. OCR character accuracy
4. OCR exact plate accuracy
5. End-to-end latency (p50, p95)
6. Memory peak (RSS/PSS)
7. False positive rate

### Status: NO-GO — requires rights, physical device and owner approval
