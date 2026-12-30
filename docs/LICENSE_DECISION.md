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
- NOT a technical gate bypass.

## Decision
Status: SIGNED (owner risk acceptance — personal, non-commercial only)
Decision date: 2026-12-30
Decided by (owner): Ebrahim Taheri
Scope: personal, non-commercial, owner's own devices only

## Candidate under decision
- Candidate id: iran_lpr_yolov8_640
- Source URL: https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8
- Artifact file: iran_lpr_yolov8_640.onnx
- Artifact byte SHA-256 (publisher-pinned): 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
- Publisher model-card tag: MIT (recorded as metadata; NOT a rights clearance)
- Upstream weight rights: NOT VERIFIED
- Training-data / evaluation-data rights: NOT VERIFIED
- Applicable Ultralytics code terms: NOT VERIFIED for this use
- See [candidate audit](MODEL_CANDIDATES_AND_ACCEPTANCE.md),
  [existing gate](MODEL_GATE_DECISION.md), and [metadata scan](LICENSE_SCAN.md).

## Scope granted by owner (explicit)
- Commercial use: NO
- Offline app use: YES (personal)
- User-installed weights (not bundled in APK): YES
- Debug opt-in inference: YES (personal device only)
- Release inference: NO (stays gated)
- Fine-tuning / modification: NO
- Local download to gitignored models/ for testing: YES
- Redistribution of weights: NO
- Public APK distribution: NO
- Public sharing of any exported plate data: NO

## Risk acceptance (explicit)
The owner acknowledges:
- The publisher model card shows an MIT tag, but upstream weight,
  training-data and evaluation-data rights are NOT VERIFIED.
- The publisher tag is not a legal determination.
- The owner accepts this risk for personal, offline, non-commercial use
  on the owner's own devices only.
- No redistribution, no resale, no public sharing of APK or weights.
- If the model's legal status is ever clarified, this decision is re-evaluated.

## Public metadata check (preserved from prior record)
Publisher file metadata, config and class metadata show:
- 12.3 MB artifact, exact pinned digest (above)
- 41 classes
- Declared 640-input / 45-by-8400 output interface
- Six additional class categories outside the existing decoder's mapping
  remain unsupported; shape agreement is not a verified recognition result.
- No ONNX bytes were opened to confirm embedded metadata, dtype, device
  behavior or accuracy.
- Real-device accuracy, latency and RAM: NOT MEASURED.

## Review record (filled — owner risk acceptance only)

| Required field | Evidence / decision |
|---|---|
| Exact candidate identifier, immutable revision and artifact source URL | iran_lpr_yolov8_640; SHA-256 above; source URL above |
| Artifact byte SHA-256 (independently verified under authorized scope) | Publisher-pinned digest recorded; independent re-hash on owner device = NOT MEASURED |
| Code license and separate weight license | Code: Ultralytics terms NOT VERIFIED for this use; Weight: publisher MIT tag recorded, upstream NOT VERIFIED |
| Commercial use / modification / redistribution | Commercial: NO; Modification: NO; Redistribution: NO |
| Training and evaluation data origin, permissions, privacy/consent | NOT VERIFIED |
| Authorized controlled validation scope, independent reviewer, acceptance criteria | Personal device only; no independent reviewer; acceptance criteria = owner manual review |
| Decision date, responsible reviewer, supporting evidence | 2026-12-30; Ebrahim Taheri; links above |

## Technical gate behavior (unchanged by this decision)
The signed decision does NOT remove the model gate. The technical gate
continues to enforce:
- No weights in APK or Git.
- Release inference stays gated (owner decision = NO).
- Debug opt-in inference requires the owner's explicit action and a
  SHA-256 match to the pinned digest above.
- A local or bundled file is not an approval record.
- No settings toggle, dispatch input, or self-attested notice can enable
  release inference.
- Preview and synthetic tests remain available.

Any change to gate behavior requires a separate, reviewed source/CI change.

## Conditions
- No weights, videos, plate images, or secrets committed to the repo.
- Weights never bundled in APK.
- Release inference remains gated.
- Any accuracy/perf number without measurement = NOT MEASURED.
- This file is the owner's decision record, not a license.
- If the app is ever shared publicly (even free) or used commercially,
  this decision must be re-evaluated and a proper license obtained first.

## Signature
Signed by: Ebrahim Taheri
Date: 2026-12-30
