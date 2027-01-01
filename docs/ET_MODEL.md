# E-T model compatibility and recognition status

Baseline: `d27cca7`; scope: personal, non-commercial, offline Android engineering under the signed owner risk acceptance in [LICENSE_DECISION](LICENSE_DECISION.md). This is not a publisher license or commercial clearance. No new model, data, activation decision, weight bundling, or model transfer was made by this workstream.

## Expected Android model interface (PARTIAL)

| Field | Existing implementation / evidence |
|---|---|
| Candidate | `iran_lpr_yolov8_640.onnx` (owner-supplied Iranian plate + glyph detector; not a whole-vehicle detector) |
| Provenance | Candidate documented in [MODEL_GATE_DECISION](MODEL_GATE_DECISION.md); publisher metadata now confirms the identical SHA-256 (see [model research](MODEL_CANDIDATES_RESEARCH.md)); upstream weight and dataset rights not verified |
| Exact pin | `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd` |
| File cap | 16,000,000 bytes. Actual graph metadata, operator compatibility and host inference belong to the separate principal integration report; no weight file opened by this specialist. |
| Android | Android 10+ (minSdk 29), ONNX Runtime Android dependency 1.22.0, CPU (two intra-op threads); no GPU execution provider selected |
| Input | one float32 tensor, `[1,3,640,640]`; RGB channels normalized 0–1, letterbox with 114 gray padding |
| Output | one float32 tensor, `[1,45,8400]`. Decoder expects four coordinates and 41 class scores; this is an interface contract, not proof of the actual graph or correct class order. |
| Inference | `Engine` checks native session tensor metadata, runs on CPU, maps box coordinates back to source image, filters padding candidates; bounded scale retry for selected failed reads. |
| Local integrity | User selects a file via the existing picker. Bounded stream, digest check, no-backup private temporary file, empty-frame execution probe and atomic move. Session initialization verifies the exact byte snapshot passed to ONNX. |
| Memory | Input working arrays alone are 6,553,600 bytes (one int32 pixel buffer and three float32 channel planes); 640² ARGB bitmap adds nominal 1,638,400 pixel bytes. Model snapshot, ORT arena, tensor outputs, decoder and platform overhead are additional; actual peak RAM and latency on Android NOT MEASURED. |
| Offline | No remote execution, no INTERNET/location permission. The owner supplies the file locally; no weight in the ordinary APK. |
| Native compatibility | Existing `OnnxNativeSmokeTest` executes a tiny mathematical graph through Android JNI. It does not prove candidate-specific Android execution, CPU performance, low-light recognition, or recognition accuracy. |
| Alternatives | No replacement is approved. Separate review is required for any additional model/dataset; candidates and licensing limits are in [MODEL_GATE_DECISION](MODEL_GATE_DECISION.md). No alternative added. |

## Recognition and identity

- Detector emits plate regions, glyph candidates and detector scores. Parser accepts supported passenger grammar, keeps the raw reading, and leaves unvalidated normalized text null. Competing glyphs cannot silently become a valid read. A fixed score threshold is not a calibrated accuracy measurement.
- Camera and video attempt to retain actual detected but unreadable plate boxes for manual review. No text or vehicle box is invented.
- A frame matches all detections against prior geometry before modifying any group. Require a geometrically unique match **in both directions**, and when both OCR readings are valid require their text to agree exactly. Same-frame competing candidates or disagreeing complete readings start separate manual-review groups. This favors false splits over silent merges. The existing 1.5-second time window remains.
- This is still **plate-region association**, not independent vehicle detection, vehicle identity tracking, or validated vehicle-to-plate linkage. A single unique overlapping region could belong to a different vehicle, particularly when unreadable. A separate approved vehicle detector and real labeled evaluation would be needed before making vehicle-identity claims.
- Room preserves observation text, timestamps, counts, the selected observation and selected full-frame/crop pair. Best-frame selection ranks informativeness and, when text is the same, measured crop quality rather than recency. Confirmed decisions remain protected from automatic evidence replacement. Each newly recorded observation also owns a separate app-private, checksummed pair manifest bound to its observation ID, track ID and source timestamp. Superseding a selected result leaves both its prior manifest and JPEGs intact; the review detail can open that observation's retained pair. Missing, mismatched or damaged manifests fail closed without borrowing another observation's images. Older observations recorded before this archive existed may not have recoverable pairs. If a selected incumbent's exact historical archive is unavailable or mismatched, automatic replacement preserves the existing selected reference and archives the new observation independently instead of guessing its predecessor's association. Frames that did not become observations are not retained. The capture journal only recovers proven orphan publications; the bounded volume-aware storage policy rejects new writes rather than evicting committed evidence.

## Verification

Added targeted Room/Robolectric tests in `PlateSessionTest`: same-frame competition, exact disagreement split, and geometrically ambiguous observation despite matching OCR. Existing parser, tensor, score, letterbox, evidence and JNI regression tests remain unchanged. The workspace has no Android SDK or cached Gradle 9.6.0; wrapper distribution network access fails. Local Android test execution therefore **BLOCKED**; no pass is claimed. Run `./gradlew :app:testDebugUnitTest --tests '*PlateSessionTest' :app:lintDebug` in configured CI and run the emulator suite before accepting.

No ground-truth labeled real-world dataset was available to this specialist. Character Error Rate, character accuracy, Exact Plate Accuracy, localization precision/recall, false positives and real angled/partially visible/low-light/blurred plate performance are **NOT MEASURED**. Synthetic fixtures validate contracts and association rules only. Device S21 model install/probe, actual end-to-end inference, memory/time, camera/video, airplane-mode and lifecycle verification remain **BLOCKED** without hardware.

## Manual owner verification

Install a weight-free verified build on the owner's device, select the existing locally provided candidate from the app's model management page, and confirm digest + blank-frame status; this is not accuracy. Restart the camera or choose a new approved video; use a permissioned labeled test set and compare detections, the original text, normalized text and manual evidence to ground truth. Record device/OS, APK digest, model digest, sample count, errors, timing and peak RAM. Keep test material local. Do not publish/redistribute or claim production readiness without all applicable rights and measurement gates.
