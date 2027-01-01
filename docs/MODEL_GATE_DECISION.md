# P4 Model Gate Decision

The legacy installation gate is enabled for personal use in both debug and release builds. This decision covers only the candidate below. It does not approve a final release or clear the two [Platrix weights](BUNDLED_PLATRIX.md).

## Owner risk decision (signed 2026-12-31)

Ebrahim Taheri signed a personal, non-commercial risk acceptance for one
candidate only. This is an owner risk acceptance, NOT a license and NOT
legal clearance. It does not clear upstream weight or data rights.

- Candidate: `iran_lpr_yolov8_640`
- Source: https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8
- Artifact: `iran_lpr_yolov8_640.onnx`
- SHA-256: `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`
- Scope: personal, offline, non-commercial, owner's own devices only
- Debug inference: YES
- Release inference: YES (under owner risk acceptance; guards intact)
- Commercial use / redistribution / fine-tuning: NO
- Upstream weight/data rights: NOT VERIFIED

## Guards kept intact (Release and Debug)

1. Weights not bundled in APK; user-installed to `noBackupFilesDir/iran-640.onnx`.
2. SHA-256 verification of the installed file; mismatch rejected before open.
3. Blank-frame probe on install; failure preserves any existing file.
4. Size limit 16MB on model stream.
5. No `INTERNET` permission; no network camera (RTSP/RTMP/ONVIF).
6. No location permissions; no location tracking in source.
7. `allowBackup=false`.
8. Manual human review required for batch decisions; no auto-decide in processing pipelines.
9. Model file absence handled with clear UI state; no crash on missing/invalid model.

## Public candidate research — 2026-12-20

Only public documentation and file-listing metadata were inspected. No model
weights, datasets, images or fonts were downloaded or integrated. The results
below are not measurements of this application.

| Candidate | Evidence | Unresolved gate items |
|---|---|---|
| [Iranian YOLOv8 plate/character detector](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8) | The card describes plate and character detection; its [listing](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/tree/main) reports an ONNX file of 12.3 MB and NCNN archives. **Owner risk acceptance signed for this candidate only (Debug + Release, personal, non-commercial).** | Exact weight license and custom training-data rights were not established; Android compatibility, end-to-end accuracy, memory and latency are unmeasured. Published box metrics are not this app's plate accuracy. |
| [Hezar CRNN Persian plate OCR v2](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2) | The card says OCR requires an already cropped plate; the [file listing](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2/tree/main) lists a 37.2 MB PyTorch model. | Exact fine-tuned weight and dataset rights are not established; mobile conversion and measurements are unverified. A runtime code license does not clear weights. |
| [Tesseract fast Persian OCR](https://github.com/tesseract-ocr/tessdata_fast/blob/main/README.md) | The project licenses its model data Apache-2.0 and describes fast models as a speed/accuracy compromise; its [Persian file](https://github.com/tesseract-ocr/tessdata_fast/blob/main/fas.traineddata) is listed as 421 KB. | General Persian OCR is not a plate detector or proven plate reader. Dataset provenance, Android integration and accuracy on permitted Iranian plates remain to be verified. |

[ONNX Runtime Mobile](https://onnxruntime.ai/docs/get-started/with-mobile.html)
supports Android generally, but this is not evidence that a specific model
converts or performs acceptably. A possible fallback is a separately cleared
detector plus general Persian OCR and mandatory human review, evaluated on a
permissioned held-out dataset.

## Candidate evidence

See [LICENSE_AUDIT.md](LICENSE_AUDIT.md) for candidate source, code, weight,
dataset and runtime audit entries. The audit distinguishes code licenses from
model-weight licenses and dataset permissions.

- IranPlate-Vision: MIT wrapper is documented; trained weight and dataset
  provenance remain unresolved.
- PelakX: MIT code is documented; it ships no weights and requires upstream
  weight licensing review.
- IR-LPR: repository is GPL-3.0 and its dataset capture/commercial rights remain
  unresolved.
- CityPlateAI: GPL-3.0-or-later code; selected weights and data rights remain
  unresolved.
- Hezar CRNN OCR: runtime code and base metadata are distinct from fine-tuned
  weight rights and training data rights; both remain unresolved.
- ByteTrack: MIT tracker code documented; checkpoint and training provenance
  remain separate audit items.
- BoT-SORT: GPL tracker dependencies and third-party checkpoints require review.
- ONNX Runtime: MIT runtime; this does not clear model weights or data.
- OpenCV: Apache-2.0 in version 4.5+; transitive binaries and weights remain
  separate items.

## Measurement status

Real-device accuracy, latency, and RAM = NOT MEASURED. The synthetic
benchmark and synthetic dataset tooling do not establish real recognition
accuracy. End-to-end verification on the owner's device is required before
presenting results as real recognition accuracy.

