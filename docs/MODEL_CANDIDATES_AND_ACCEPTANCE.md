# Candidate review — mobile plate accuracy is not detector mAP

User-supplied candidate names for review. Only public licensing/release metadata
and text documentation were examined; no media or weights were downloaded.
The owner risk acceptance covers personal, non-commercial use only; accuracy
and upstream rights remain NOT VERIFIED.

**Owner risk decision:** The project owner (Ebrahim Taheri) has signed a
personal, non-commercial risk acceptance for the candidate
`iran_lpr_yolov8_640` (SHA-256
`548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`).
Per `docs/LICENSE_DECISION.md`:
- Debug opt-in inference: YES (owner's own device only)
- Release inference: YES (owner's own device only, under the same signed risk acceptance)
- Commercial use, redistribution, fine-tuning: NO
- Upstream weight/data rights: NOT VERIFIED
This is an owner risk acceptance, NOT a license and NOT legal clearance.

| Candidate | Verified metadata and limitation |
|---|---|
| [Iranis](https://github.com/alitourani/Iranis-dataset), [paper](https://arxiv.org/abs/2101.00295) | Repository GPL-3.0; 83,844 character crops described. Character-level classification is not full-plate or video-pass accuracy. Data-specific rights still need verification. |
| [IR-LPR](https://github.com/mut-deep/IR-LPR) | Repository GPL-3.0; release/annotation metadata is not proof of permission to process and redistribute identifying footage. |
| [IranianCarsNumberPlate_plain](https://huggingface.co/api/datasets/Fatemehmohamadi99/IranianCarsNumberPlate_plain) | CC-BY-4.0 card at a67c46e85684bbeb47e2c297ca66193403abfed4; attribution terms do not establish original media provenance or an independent evaluation split. |
| [Pinned ONNX](https://huggingface.co/api/models/shahriarhd/iranian-car-plate-recognition-yolov8/tree/c9b650edd82507cc7ca2984971858ff1666b9dcc) | Published digest matches app contract; publisher MIT metadata is not proof of upstream training/weight rights. Existing default APK is weight-free. **Owner has signed personal-use risk acceptance; Debug and Release enabled for the owner's own devices; accuracy NOT MEASURED.** |
| [YOLOv8m ONNX](https://huggingface.co/api/models/shalchianmh/Iran_license_plate_detection_YOLOv8m_onnx/tree/8f4165b3e3069cac8da4872446faac7529420a56) | AGPL-3.0 metadata; detector only, published size 103,472,498 bytes, incompatible with existing 16 MB input limit, digest and class map. Not a drop-in replacement. |
| [Persian-ALPR results](https://github.com/sepehrsardar/Persian-ALPR/blob/main/RESULTS.md) | No declared repo license. Author reports mAP50 98.36% but whole-plate exact match 4,160/4,848 = 85.81% (14.19% error among eligible test plates). No verified independent mobile-video test. |
| [PLPR](https://github.com/truthofmatthew/persian-license-plate-recognition/blob/main/README.md) | GPL-3 source distribution constraints; architecture reference only, no code, watchlist, weights or external stream imported. |
| [Android NCNN prototype](https://github.com/Amir-chi/Iranian-Plate-Recognition-Model/blob/main/README.md) | Offline mobile two-stage prototype demonstrates a different runtime; not proof of accuracy, permission or compatibility for this app. |

License citations: [CC-BY 4.0](https://creativecommons.org/licenses/by/4.0/),
[Ultralytics license terms](https://www.ultralytics.com/license).
Repository and metadata licenses are different from verified usable model/data
rights. No legal clearance determination is made here.

## What success means for controlled moving-source tests

The target use case described is recorded phone video with moving vehicles
around 20–30 km/h. Speed alone cannot establish that every passage was visible
or readable. An independent, permissioned test must count every in-scope
passage, including missed cases. Report strict single-card/full-match rate,
missing passages, duplicate and unmatched cards, incorrect or uncertain results
separately; never use only frame-level mAP as acceptance. Use opaque manual
outcomes and no identifying text in the evaluation report. Distinguish
controlled conditions and real-device results; record unvalidated cases
honestly. The synthetic evaluator does not perform recognition or association,
and the synthetic video fixture contains no real plates. Do not claim a
numerical recognition accuracy before the separately authorized validation.
