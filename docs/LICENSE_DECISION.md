# Owner Risk Decision — Personal, Non-Commercial Model Use

## What this document is
This is the project owner's recorded decision to accept the risk of using a
candidate model whose upstream weight, training-data and evaluation-data
rights are NOT VERIFIED. It is NOT legal clearance and NOT proof of publisher
or data rights. It is a personal-use risk acceptance for the owner's own
devices only.

## What this document is NOT
- NOT a license.
- NOT proof that the publisher granted upstream rights.
- NOT proof of training-data or evaluation-data rights.
- NOT valid for redistribution, resale, or commercial use.
- NOT a substitute for independent validation.
- NOT a technical gate bypass (refers to legal/rights clearance, not the code gate).
- NOT an activation of recognition in the app by itself; the code change is separate.

## Decision
Status: SIGNED (owner risk acceptance — personal, non-commercial only)
Decision date: 2026-12-30
Decided by (owner): Ebrahim Taheri
Scope: personal, non-commercial, owner's own devices only

## Candidate under decision
- Candidate id: iran_lpr_yolov8_640
- Source URL: https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8
- Artifact file: iran_lpr_yolov8_640.onnx
- Artifact byte SHA-256: 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
- Upstream weight rights: NOT VERIFIED
- Training-data / evaluation-data rights: NOT VERIFIED

## Scope granted by owner (documentary only)
- Commercial use: NO
- Offline app use: YES (personal)
- User-installed weights (not bundled in APK): YES
- Debug opt-in intent: YES (personal device only) — code change under this acceptance, guards preserved
- Release inference: NOT MEASURED / no claim (owner authorization is personal on-device use only; accuracy not measured)
- Fine-tuning / modification: NO
- Local download to gitignored models/ for testing: YES
- Redistribution of weights: NO
- Public APK distribution: NO

## What this decision does NOT do
This document records the owner's risk acceptance only. It does NOT:
- clear upstream weight or data rights,
- enable Release inference,
- substitute for independent validation,
- authorize redistribution or commercial use.

The code change that flips `MODEL_RIGHTS_REVIEWED` to `true`
(`app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt:26`,
branch `kilo/model-enable-owner`) is a separate reviewed change under this
owner authorization. All non-negotiable guards are preserved: SHA-256 check on
the user-provided model file, blank-frame probe before acceptance, private
no-backup storage, manual review / explicit output selection, no auto-violation,
no location tracking, no network camera, no auto record approval.

## Signature
Signed by: Ebrahim Taheri
Date: 2026-12-30
