# Kilo model integration audit

## Current model path
- Expected artifact: iran_lpr_yolov8_640.onnx, SHA-256 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd (LocalModel.kt DIGEST).
- Storage: Context.noBackupFilesDir/iran-640.onnx (user-selected, never bundled in APK).
- Gate: MODEL_RIGHTS_REVIEWED = true => activationAllowed = true in Debug and Release. requireActivationAllowed() passes.
- Status inspection: inspectLocalArtifact() reports LOCAL_HASH_MATCH / LOCAL_INVALID / ABSENT / BUNDLED_UNVERIFIED without opening ORT while invalid.
- Size limit: MAX_MODEL_STREAM_BYTES = 16_000_000 in writePinnedModel/verifyModelDigest.

## Implemented vs documented
- Implemented: SHA-pinned write/verify, size guard, tensor contract validation, ONNX session creation, letterbox preprocessing, blank-frame probe on install.
- Activated: activationAllowed true in all builds; install/open permitted when model file present with valid digest.
- Release: permitted under owner risk acceptance; guards intact (no bundling, no internet, no location, manual review required).
- Debug opt-in: same code path as Release; no separate DEBUG condition.

## Relevant files
- app/.../media/LocalModel.kt (gate, digest, install/open)
- app/.../media/ModelSnapshot.kt, ModelTensorContract.kt
- app/.../media/ModelPicker.kt (UI status)
- app/.../media/IranianYolo.kt (decode)
- tests: LocalModelTest.kt, ModelDigestTest.kt, ModelSnapshotTest.kt, ModelTensorContractTest.kt, LocalModelStatusPresentationTest.kt, GuardsTest.kt

## Owner decision and gate inventory
- MODEL_RIGHTS_REVIEWED: LocalModel.kt:26 false -> true (owner risk acceptance, 2026-12-31)
- activationAllowed: LocalModel.kt:27-28 removed DEBUG condition; now equals MODEL_RIGHTS_REVIEWED
- inspectLocalArtifact release block: LocalModel.kt:42 removed (no longer returns LICENSE_PENDING_* when gate enabled)
- ModelPicker debug block: ModelPicker.kt:18-21 removed
- RELEASE_BLOCKED enum: LocalModelManager.kt removed; presentation test updated
- Owner risk acceptance: personal on-device use; upstream publisher license NOT asserted.
- Real on-device inference: NOT MEASURED in CI; deferred to local owner verification.
