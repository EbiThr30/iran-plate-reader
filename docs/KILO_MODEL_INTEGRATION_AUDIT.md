# Kilo model integration audit

## Current model path
- Expected artifact: iran_lpr_yolov8_640.onnx, SHA-256 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd (LocalModel.kt DIGEST).
- Storage: Context.noBackupFilesDir/iran-640.onnx (user-selected, never bundled).
- Gate: MODEL_RIGHTS_REVIEWED = false => activationAllowed = DEBUG && false = false always. requireActivationAllowed() blocks install/open.
- Status inspection: inspectLocalArtifact() reports LICENSE_PENDING_* without reading/hashing bytes while pending.
- Size limit: MAX_MODEL_STREAM_BYTES = 16_000_000 in writePinnedModel/verifyModelDigest.

## Implemented vs documented
- Implemented: SHA-pinned write/verify, size guard, tensor contract validation, ONNX session creation, letterbox preprocessing, blank-frame probe on install.
- Not activated: activationAllowed false; install/open throw; inspect is presence-only.
- Release: RELEASE_BLOCKED in release builds.

## Relevant files
- app/.../media/LocalModel.kt (gate, digest, install/open)
- app/.../media/ModelSnapshot.kt, ModelTensorContract.kt
- app/.../media/ModelPicker.kt (UI status)
- app/.../media/IranianYolo.kt (decode)
- tests: LocalModelTest.kt, ModelDigestTest.kt, ModelSnapshotTest.kt, ModelTensorContractTest.kt

## BLOCKED
- Release inference: NO-GO (MODEL_GATE_DECISION.md).
- Debug opt-in: not executed in code (MODEL_RIGHTS_REVIEWED false).
- Upstream weight/data rights: NOT VERIFIED.
- Accuracy/latency/RAM: NOT MEASURED.
