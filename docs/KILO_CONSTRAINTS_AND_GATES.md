# Kilo constraints and gates

## Rights gate: BLOCKED
- Upstream weight/data rights: NOT VERIFIED.
- Owner risk acceptance: SIGNED, personal only, documentary (docs/LICENSE_DECISION.md). Not a publisher license.
- Human sign-off needed: independent rights review of weights/data; explicit clearance before any Release inference.

## Technical gate: PARTIAL
- Evidence: app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt (DIGEST, writePinnedModel, verifyModelDigest, requireActivationAllowed, inspectLocalArtifact).
- Model file absence: handled (LICENSE_PENDING_ABSENT / ABSENT).
- SHA check: implemented (verifyModelDigest).
- Runtime compatibility: ONNX Runtime session + tensor contract (ModelTensorContract.kt).
- Memory: MAX_MODEL_STREAM_BYTES 16MB; size guard.
- Resource release: Engine.close() closes session and recycles bitmap.
- Blocked by: MODEL_RIGHTS_REVIEWED=false; activationAllowed=false.

## Accuracy gate: BLOCKED
- No independent evaluation. Required: day/night, vehicle-level split, exact-full-plate metric, 95% CI, false positives, duplicates.

## Operational gate: BLOCKED
- Real recognition not measured; Release inference NO-GO (MODEL_GATE_DECISION.md).
