# P4 Model Gate Decision

VERDICT: NO-GO

## Public candidate research — 2026-12-20

Only public documentation and file-listing metadata were inspected. No model
weights, datasets, images or fonts were downloaded or integrated. The results
below are not measurements of this application.

| Candidate | Evidence | Unresolved gate items |
|---|---|---|
| [Iranian YOLOv8 plate/character detector](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8) | The card describes plate and character detection; its [listing](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/tree/main) reports an ONNX file of 12.3 MB and NCNN archives. | Exact weight license and custom training-data rights were not established; Android compatibility, end-to-end accuracy, memory and latency are unmeasured. Published box metrics are not this app's plate accuracy. |
| [Hezar CRNN Persian plate OCR v2](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2) | The card says OCR requires an already cropped plate; the [file listing](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2/tree/main) lists a 37.2 MB PyTorch model. | Exact fine-tuned weight and dataset rights are not established; mobile conversion and measurements are unverified. A runtime code license does not clear weights. |
| [Tesseract fast Persian OCR](https://github.com/tesseract-ocr/tessdata_fast/blob/main/README.md) | The project licenses its model data Apache-2.0 and describes fast models as a speed/accuracy compromise; its [Persian file](https://github.com/tesseract-ocr/tessdata_fast/blob/main/fas.traineddata) is listed as 421 KB. | General Persian OCR is not a plate detector or proven plate reader. Dataset provenance, Android integration and accuracy on permitted Iranian plates remain to be verified. |

[ONNX Runtime Mobile](https://onnxruntime.ai/docs/get-started/with-mobile.html)
supports Android generally, but this is not evidence that a specific model
converts or performs acceptably. A possible fallback is a separately cleared
detector plus general Persian OCR and mandatory human review, evaluated on a
permissioned held-out dataset. No candidate is approved until the full gate
below is met.

## Decision

The synthetic benchmark and synthetic dataset tooling do not establish real
recognition accuracy. No authorized Iranian-plate evaluation dataset, validated
model weights, license-cleared weight artifact or mobile benchmark is present.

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

## NO-GO conditions

No candidate may be downloaded, bundled or used for Android inference until:

1. The exact weight source and commit are identified.
2. The weight license is documented.
3. The training/evaluation dataset permission is documented.
4. Permissioned split-by-video evaluation data is available.
5. ONNX/TFLite conversion and two-device mobile measurements are completed.
6. Accuracy and privacy thresholds are measured rather than claimed.

The synthetic benchmark must not be presented as real recognition accuracy.
