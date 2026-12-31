# Kilo constraints and gates

## Rights gate: owner risk acceptance (personal only)
- Upstream weight/data rights: NOT VERIFIED.
- Owner risk acceptance: SIGNED, personal only, documentary (docs/LICENSE_DECISION.md). Not a publisher license.
- Human sign-off needed: independent rights review of weights/data; explicit clearance before any Release inference.

## Technical gate: owner-authorized, guards intact
- Evidence: app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt (DIGEST, writePinnedModel, verifyModelDigest, requireActivationAllowed, inspectLocalArtifact).
- Model file absence: handled (ABSENT / LOCAL_INVALID).
- SHA check: implemented (verifyModelDigest) on user-provided model file.
- Blank-frame probe: implemented on install before acceptance.
- Runtime compatibility: ONNX Runtime session + tensor contract (ModelTensorContract.kt).
- Memory: MAX_MODEL_STREAM_BYTES 16MB; size guard.
- Resource release: Engine.close() closes session and recycles bitmap.
- State: `MODEL_RIGHTS_REVIEWED = true`; `activationAllowed = true` (LocalModel.kt:26-28). Owner-authorized for personal on-device use; Release inference not claimed.

## Accuracy gate: NOT MEASURED
- No independent evaluation. Required: day/night, vehicle-level split, exact-full-plate metric, 95% CI, false positives, duplicates.

## Operational gate: NOT MEASURED / not cleared for Release
- Real recognition not measured; Release inference not claimed (MODEL_GATE_DECISION.md).
