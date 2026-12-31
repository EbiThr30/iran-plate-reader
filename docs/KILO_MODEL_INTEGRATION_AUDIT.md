# Kilo model integration audit

> Current status: owner-enabled personal/non-commercial inference with a
> user-installed, SHA-256-pinned model. No weights are bundled. Real inference,
> accuracy, latency and RAM are NOT MEASURED. See `MODEL_GATE_DECISION.md`.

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
- inspectLocalArtifact pending branch: removed in the owner-enabled path; it now returns ABSENT when activation is not allowed
- ModelPicker disabled/pending block: removed; the picker is available under the owner authorization
- Release block enum: removed in the owner-enabled path (historical inventory item; no longer present)
- Owner risk acceptance: personal on-device use; upstream publisher license NOT asserted.
- Real on-device inference: NOT MEASURED in CI; deferred to local owner verification.

## Owner activation verification (2026-12-31)

Branch `kilo/owner-activation-final` final verification commit `e3d4b83` (code final `591b19ff2e9e6872f81ac177ba87b2cf06e9d428`, handoff commit `3e06353`); [PR #22](https://github.com/EbiThr30/iran-plate-reader/pull/22) open/mergeable. CI runs `52894483249`, `52893910899` and `52893910928` succeeded; `52893910990` and duplicate `52893906221` also green; 282 tests with 0 skipped/failures/errors and all required classes non-empty; synthetic emulator skipped. See [KILO_PHASE4_HANDOFF.md](KILO_PHASE4_HANDOFF.md) and [KILO_MODEL_INTEGRATION_LOG.md](KILO_MODEL_INTEGRATION_LOG.md).
