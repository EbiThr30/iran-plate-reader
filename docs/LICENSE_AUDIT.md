# License audit

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights. Real accuracy,
> latency and RAM are NOT MEASURED. This audit preserves the pre-activation
> candidate screening; see `LICENSE_DECISION.md` and `MODEL_GATE_DECISION.md`.

Status: partial. Font provenance is recorded below. P4.1 must still audit code,
model weights, datasets and transitive dependencies separately. A candidate
model without commercial-use rights for its weights is not a cleared input for
a wider scope.

| Item | Kind (code/weights/dataset/font) | License | Commercial use | Provenance | Verdict |
|---|---|---|---|---|---|
| AndroidX CameraX camera-camera2, camera-lifecycle, camera-view 1.6.2 | Code | Apache License 2.0 | Permitted subject to license conditions | Each resolved Google Maven POM declares Apache 2.0; e.g. [camera-camera2 POM](https://dl.google.com/dl/android/maven2/androidx/camera/camera-camera2/1.6.2/camera-camera2-1.6.2.pom) | Direct artifact metadata checked; transitive dependencies and release notices still require P4/P12 audit |
| Vazirmatn Regular and Bold | Font | SIL OFL 1.1 | Bundling with software permitted; font must not be sold alone | [Upstream](https://github.com/rastikerdar/vazirmatn), commit `6e553e33489a8f9dfaccc76860a2e3f3c1e66de7`; local copies matched that revision by SHA-256 | Bundled unmodified with copyright and full license in app assets; available in About |

## Track D candidate audit — checked 2026-12-19

This is a screening record, not legal advice or a release approval. **not verified for rights**
means do not download, bundle, train on, or deploy the item until rights,
provenance and compatibility are resolved; public availability and no monetary
charge do not establish commercial, privacy, redistribution or dataset rights.
Code, weights, data and runtime are independent. Linked source revisions below
pin the inspected material; no candidate weights or data were downloaded.
Licenses may permit commercial use subject to obligations even when copyleft
would be incompatible with a planned distribution. Transitive dependency,
notice, export and privacy reviews remain open.

### Candidate code and implementations

| Candidate | Code evidence and screening | Distinct runtime/dependency status |
|---|---|---|
| IranPlate-Vision | [MIT LICENSE](https://github.com/saeed205/IranPlate-Vision/blob/6820dcff748d57e987181e23876f06798a41dedc/LICENSE), revision `6820dcff748d57e987181e23876f06798a41dedc`: code license permits commercial use with notice; not clearance for models. | [Requirements](https://github.com/saeed205/IranPlate-Vision/blob/6820dcff748d57e987181e23876f06798a41dedc/requirements.txt) include Ultralytics and OpenCV; versions and full dependency/Android portability review unresolved. |
| PelakX | [MIT LICENSE](https://github.com/ParsaVictor/pelakx-license-plate-detection/blob/cb0dd95530d2906b544bce2c5f58866821c66570/LICENSE), revision `cb0dd95530d2906b544bce2c5f58866821c66570`: code license permits commercial use with notice; not model clearance. | [Requirements](https://github.com/ParsaVictor/pelakx-license-plate-detection/blob/cb0dd95530d2906b544bce2c5f58866821c66570/requirements.txt): Ultralytics, PyTorch, ONNX Runtime, OpenCV, OCR packages; resolve exact distributions and dependencies separately. |
| IR-LPR | [GPL-3.0 LICENSE](https://github.com/mut-deep/IR-LPR/blob/82b8d0e2a0c568fb35567855086f20ca2b549bc5/LICENSE), revision `82b8d0e2a0c568fb35567855086f20ca2b549bc5`: repository license is not automatically a grant for separately distributed image sets; compatibility undecided. The repository primarily describes a dataset, not a vetted deployable model. | No runtime selected or verified; not verified for rights. |
| CityPlateAI | [GPL license](https://github.com/DanielNoohi/cityplateai/blob/98ea073b85dd493076daf3b4be6a4dad48c7981d/LICENSE) and [package declaration](https://github.com/DanielNoohi/cityplateai/blob/98ea073b85dd493076daf3b4be6a4dad48c7981d/pyproject.toml) say GPL-3.0-or-later, revision `98ea073b85dd493076daf3b4be6a4dad48c7981d`, version 0.4.1. Commercial use is conditional; distribution compatibility unresolved. | Python ML extras include Ultralytics, Torch, EasyOCR and OpenCV; exact versions, their model downloads and Android suitability unresolved. |
| ByteTrack | [MIT LICENSE](https://github.com/ifzhang/ByteTrack/blob/d1bf0191adff59bc8fcfeaa0b33d3d1642552a99/LICENSE), revision `d1bf0191adff59bc8fcfeaa0b33d3d1642552a99`: code permits commercial use with notice; tracker, not plate OCR. | [Requirements](https://github.com/ifzhang/ByteTrack/blob/d1bf0191adff59bc8fcfeaa0b33d3d1642552a99/requirements.txt), YOLOX and deployment backends require independent review; Android viability unknown. |
| BoT-SORT | [MIT LICENSE](https://github.com/NirAharon/BoT-SORT/blob/251985436d6712aaf682aaaf5f71edb4987224bd/LICENSE), revision `251985436d6712aaf682aaaf5f71edb4987224bd`: tracker code permits commercial use with notice. | Includes separately licensed [FastReID](https://github.com/NirAharon/BoT-SORT/blob/251985436d6712aaf682aaaf5f71edb4987224bd/fast_reid/LICENSE) and [YOLOv7](https://github.com/NirAharon/BoT-SORT/blob/251985436d6712aaf682aaaf5f71edb4987224bd/yolov7/LICENSE.md); inspect all runtime and dependencies per selected path. |
| OpenCV | [Apache-2.0 LICENSE](https://github.com/opencv/opencv/blob/7c255ac05dcf30a2ede420326bf67a0710614802/LICENSE), revision `7c255ac05dcf30a2ede420326bf67a0710614802`: code generally allows commercial use with notices/conditions. It is a vision runtime, not a trained plate model. | Built binaries may include separately licensed codecs and third-party components; exact Android artifact, build flags, notices and versions not audited. |
| Hezar OCR runtime | [Apache-2.0 LICENSE](https://github.com/hezarai/hezar/blob/0bc6eab6ec36ee5738dfb1e967b01e9f98d63f70/LICENSE), revision `0bc6eab6ec36ee5738dfb1e967b01e9f98d63f70`: code permits commercial use with conditions. | Python/Torch inference and its exact versions, conversion and Android runtime are not vetted. Separate weight/data rights below. |

[Ultralytics' own license guidance](https://www.ultralytics.com/license) describes
its free AGPL-3.0 option and a paid enterprise option. This project will not
purchase access. AGPL has source/network obligations; whether a concrete use
and distribution can comply requires review. It is **not** a blanket ban on
commercial use, nor does an MIT wrapper remove AGPL obligations.

### Weights: no clearance inferred from wrapper licenses

Every listed weight or family is **unknown / not verified for rights** unless specifically
cleared in a later audit. No binary has been fetched or inspected.

| Candidate or artifact | Evidence, provenance and unresolved rights |
|---|---|
| IranPlate-Vision `best.pt` | [Repository README](https://github.com/saeed205/IranPlate-Vision/blob/6820dcff748d57e987181e23876f06798a41dedc/README.md) identifies bundled YOLO detector and says weights retain their own licenses. Training dataset, weight license and commercial rights not established; repository MIT does not establish them. Persian OCR is the Hezar artifact below. |
| PelakX vehicle YOLO26n/s/x, optional community YOLOv8 plate checkpoint, default open-image-models YOLOv9-t ONNX plate detector, fast-plate-ocr CCT global OCR | [Model guide](https://github.com/ParsaVictor/pelakx-license-plate-detection/blob/cb0dd95530d2906b544bce2c5f58866821c66570/docs/MODELS.md) names these options, not a single pinned, audited set. For each chosen checkpoint independently establish publisher, exact revision/hash, license, source data and conversion terms; all presently unknown / not verified for rights. Persian OCR uses Hezar below. [Ultralytics guidance](https://www.ultralytics.com/blog/is-yolo-free-for-commercial-use) asserts AGPL for its trained weights; do not assume MIT. |
| Hezar `crnn-fa-license-plate-recognition-v2` `model.pt` | [Pinned model card](https://huggingface.co/hezarai/crnn-fa-license-plate-recognition-v2/blob/8f629aec2b5fb091e034317cb472dadd29640289/README.md), revision `8f629aec2b5fb091e034317cb472dadd29640289`, declares training set and base model but **no weight license**. Base [model metadata](https://huggingface.co/api/models/hezarai/crnn-fa-printed-96-long) redirects to `crnn-base-fa-v2`, revision `543881fc1d4eb8e409f7351466eecb0370af3fd0`, declaring Apache-2.0; this does not establish the fine-tuned model's license or dataset rights. |
| CityPlateAI | [Configuration](https://github.com/DanielNoohi/cityplateai/blob/98ea073b85dd493076daf3b4be6a4dad48c7981d/configs/default.yaml) and [package manifest](https://github.com/DanielNoohi/cityplateai/blob/98ea073b85dd493076daf3b4be6a4dad48c7981d/pyproject.toml) define configurable backends, including Ultralytics/EasyOCR. No vetted checkpoint, weight-specific license or training provenance identified. Mock/heuristic modes are not a trained model. |
| IR-LPR | [Repository](https://github.com/mut-deep/IR-LPR/tree/82b8d0e2a0c568fb35567855086f20ca2b549bc5) does not identify a deployable checkpoint in the inspected tree. Weight availability and rights unknown / not verified for rights. |
| ByteTrack | [Model zoo/training instructions](https://github.com/ifzhang/ByteTrack/blob/d1bf0191adff59bc8fcfeaa0b33d3d1642552a99/README.md) list ablation, MOT17 standard/light, MOT20, and COCO-pretrained YOLOX checkpoints; distinct files and training mixes require individual licenses and provenance. All unknown / not verified for rights. |
| BoT-SORT | [Model zoo](https://github.com/NirAharon/BoT-SORT/blob/251985436d6712aaf682aaaf5f71edb4987224bd/README.md) references ByteTrack YOLOX checkpoints, MOT17-SBS-S50 and MOT20-SBS-S50 ReID weights, and optional COCO YOLOX/YOLOv7 weights. Per-file weight and data terms unknown / not verified for rights. |
| OpenCV | No particular checkpoint selected; runtime license does not license external DNN weights. Any selected model needs its own audit. |

### Training and evaluation data

* [Hezar Persian license plate v1 dataset card](https://huggingface.co/datasets/hezarai/persian-license-plate-v1/blob/3ca8609f245f0aab2c4f1d93986ecebc6b923081/README.md), revision `3ca8609f245f0aab2c4f1d93986ecebc6b923081`, attributes an [Amirkabir source](https://ceit.aut.ac.ir/~keyvanrad/download/ML971/project/) and relabeling but states no dataset license or capture permissions. Commercial use, redistribution and personal-data authority **unknown / not verified for rights**.
* [IR-LPR data description](https://github.com/mut-deep/IR-LPR/blob/82b8d0e2a0c568fb35567855086f20ca2b549bc5/README.md) provides image-set links and authorship claims but no explicit separate dataset usage, capture consent or commercial grant in the inspected description. GPL repository metadata is not proof of rights in images. **Unknown / not verified for rights.**
* ByteTrack identifies MOT17, MOT20, CrowdHuman, Cityperson and ETHZ training mixes in its pinned README; BoT-SORT also references MOT-derived ReID. Specific versions, upstream dataset permissions and rights inherited by each checkpoint have not been verified. **Unknown / not verified for rights**; no dataset has been downloaded.
* Training data for IranPlate-Vision `best.pt`, CityPlateAI selected backends and PelakX's optional checkpoint families remains unverified. **Unknown / not verified for rights.**
* Real evaluation: **blocked** pending a permissioned local sample; synthetic fixture is invented and tests only metric arithmetic. Do not send private samples to hosted services.
