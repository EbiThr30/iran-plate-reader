# Iranian plate model provenance and alternative candidate review

Date: 2027-01-01. Public publisher metadata and reported evaluation only,
unless a local test is specifically described. No weight or dataset was
downloaded or added to Git by this review. A model card license is not by
itself proof of upstream training weight/data redistribution rights.

## Exact existing pin: identified

The current owner-provided candidate is byte-identical to the published
[Shahriarhd YOLOv8 Iranian plate model](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8).
The publisher's [file metadata API](https://huggingface.co/api/models/shahriarhd/iranian-car-plate-recognition-yolov8/tree/main)
lists `iran_lpr_yolov8_640.onnx`, size 12,297,320 bytes and LFS SHA-256
`548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`.
These match the app's independently verified local file exactly; the metadata,
not the binary, was retrieved for this review. The [publisher classes](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/blob/main/classes.json)
and [original YAML](https://github.com/shahriar-hd/farsiplaterecognition/blob/main/yolo_dataset/data.yaml)
agree with the 41-class manifest. The model card reports mAP50 0.928 and
mAP50–95 0.8245 for bounding-box detection, not complete plate reading. The
card is tagged MIT; its upstream YOLOv8/IR-LPR provenance means public weight
redistribution is still not established. The owner-personal activation
decision is unchanged.

## Alternatives and evaluation scope

| Candidate | Publisher evidence | Decision for this Android app |
|---|---|---|
| [EXAiStudio YOLO26s two-stage](https://huggingface.co/EXAiStudio/EX-AI-ANPR-IranPlate) | 267 held-out detector images, ONNX mAP50 .974; crop exact reading .9421 (clean .9845, blur .9657, noisy .919). Full-scene test had no text ground truth. Rare classes weak; ث had no training example. Explicit AGPL-3.0 code/weights; named training data CC BY 4.0 per card. | Promising candidate for a separate, local, properly licensed experiment. [Metadata](https://huggingface.co/api/models/EXAiStudio/EX-AI-ANPR-IranPlate/tree/main) gives detector 38,119,490 bytes + OCR 38,208,817 bytes, about 76.3 MB total, over 6x the existing model, different decoder/classes and two 640 stages. Not plug-compatible, no physical S21 measurements or established <3% end-to-end error. Do not alter the existing 16 MB pin to install it. |
| [Amir-chi v0.2.0](https://github.com/Amir-chi/Iranian-Plate-Recognition-Model/releases/tag/v0.2.0) | 865/995 exact cropped reads (86.93%), CER 2.80%; offline Android NCNN preview reported. | Useful benchmark reference, not compatible ONNX replacement or established weight/data redistribution rights. CER is not exact-plate error. |
| [Hezar CRNN v2](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2) | PyTorch weights about 37.2 MB; no comparable published numerical validation or explicit data/weight rights verified. | No activation or new runtime migration. |
| [Platrix](https://huggingface.co/Dibachain/Platrix/blob/main/README.md) | YOLOv8 detection + CRNN CTC reader, reader input 1×1×32×128, publisher claims 95.9–97.7% read rate on 220 photos. | Previous private comparison on 14 original crops yielded four grammar-valid strings, all different, none matched the pinned model's repeated candidate; no improvement established. Card MIT and detector upstream AGPL obligations unresolved; not adopted. |
| [DTRB license plate recognizer](https://github.com/matin-ghorbani/License-Plate-Recognizer) | Repository GPL-3.0, reports 80.559 validation accuracy; external weights. | No independently verified weight-specific rights; not a replacement. |

The primary [IR-LPR dataset project](https://github.com/mut-deep/IR-LPR)
describes 20,967 vehicles and 27,745 crops, whereas its
[IEEE paper abstract](https://ieeexplore.ieee.org/document/9960129) reports
19,937 vehicles. The repository has a GPL-3.0 license file; externally
hosted data and privacy redistribution rights require separate verification.
The [Iranis dataset](https://github.com/alitourani/Iranis-dataset) contains
83,844 isolated character samples across 28 categories; that is character
classification, not passage-level plate accuracy. No data copied.

Published [Persian CRNN+CTC research](https://arxiv.org/abs/2305.02292)
supports separating localization from sequence recognition; its
[project](https://github.com/SoheilaHatami/Persian-License-Plate-Recognition)
does not establish a reusable artifact license. The [DILP study](https://ieeexplore.ieee.org/abstract/document/10903526)
and [selective deblurring research](https://arxiv.org/abs/2509.06868)
are architecture/evaluation references, not verified weights for this app.

## What was actually adopted

Keep the exact current ONNX pin and complete its runtime/picker recovery,
independent plate-region retries from real source detail, ambiguity handling,
tracking, review-only OCR agreement, and exact evidence/export checks.
These are in the integration implementation and tests. The previous private
video comparison yielded more repeatable readings with detail retries, but
not independently validated complete OCR accuracy. Deskew/sharpening trials
had no consistent benefit on that limited source; do not blindly add them
or lower detector thresholds. New field gate uses separate opaque day/night
outcomes and checks strict error <3%; a pass requires adequate declared
samples and still does not establish statistical generalization.

A two-stage alternative needs independent authorized local ground-truth
testing with identical scenes/labels, per-plate separation, rare/special
letters, calibrated decision rules, exact end-to-end and character errors,
peak RAM, cold/warm latency, and thermal stability on S21 and second phone.
Do not select a model just because a detection mAP or crop CER is high.
No alternate has proven a better end-to-end result on the actual app.

## Rights boundary

The current public repository's ordinary debug/release/Pelak Test artifacts
stay weight-free. An existing locally supplied model may be installed by
the owner or packaged explicitly in an owner-local private variant. Public
distribution is a separate issue: [Ultralytics' licensing guidance](https://docs.ultralytics.com/guides/model-training-tips/)
explains its AGPL and enterprise licensing options; a third-party MIT card
does not by itself establish the rights to combine and redistribute trained
weights or underlying data. No license declaration changed in this review.
