# Kilo model integration audit

## Current model path
- Expected artifact: iran_lpr_yolov8_640.onnx, SHA-256 548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd (LocalModel.kt DIGEST).
- Storage: Context.noBackupFilesDir/iran-640.onnx (user-selected, never bundled).
- Gate: `MODEL_RIGHTS_REVIEWED = true` (LocalModel.kt:26) => `activationAllowed = true` (owner risk acceptance, personal on-device use only). `requireActivationAllowed()` no longer blocks install/open.
- Status inspection: `inspectLocalArtifact()` reports `ABSENT` / `LOCAL_HASH_MATCH` / `LOCAL_INVALID` / `BUNDLED_UNVERIFIED`; digest-only, never opens ORT while inspecting.
- Size limit: `MAX_MODEL_STREAM_BYTES = 16_000_000` in `writePinnedModel`/`verifyModelDigest`.

## Implemented vs documented
- Implemented: SHA-pinned write/verify, size guard, tensor contract validation, ONNX session creation, letterbox preprocessing, blank-frame probe on install.
- Activated: `activationAllowed = true` under owner authorization; install/open proceed for a user-provided, SHA-256-verified model file.
- Release: no release-specific block in code; Release inference claim remains NOT MEASURED / not cleared for release.

## Relevant files
- app/.../media/LocalModel.kt (gate, digest, install/open)
- app/.../media/ModelSnapshot.kt, ModelTensorContract.kt
- app/.../media/ModelPicker.kt (UI status)
- app/.../media/IranianYolo.kt (decode)
- tests: LocalModelTest.kt, ModelDigestTest.kt, ModelSnapshotTest.kt, ModelTensorContractTest.kt

## Guards inventory (all intact)
- SHA-256 check on user-provided model file: LocalModel.kt DIGEST + verifyModelDigest (LocalModel.kt:19, 116).
- Blank-frame probe before accepting a model: LocalModel.kt materialize (probe = true).
- No .onnx/.pt/.pth weights or datasets added to repo or APK.
- Private no-backup storage: Context.noBackupFilesDir (LocalModel.kt:33).
- 0600 manifest privacy protections: internal no-backup storage, MODE_PRIVATE preferences, allowBackup=false.
- Manual review / explicit output selection flow preserved.
- No auto violation, no location tracking, no network camera, no auto record approval.

## BLOCKED / NOT MEASURED
- Release inference: NO-GO (MODEL_GATE_DECISION.md); no release accuracy claim.
- Upstream weight/data rights: NOT VERIFIED (owner risk acceptance, not a license).
- Accuracy/latency/RAM: NOT MEASURED.

## Owner decision and gate inventory (single truthful section)
- Owner risk acceptance: personal on-device use; upstream publisher license NOT asserted (docs/LICENSE_DECISION.md).
- `MODEL_RIGHTS_REVIEWED`: LocalModel.kt:26 `false -> true`.
- `activationAllowed`: LocalModel.kt:27-28 returns `MODEL_RIGHTS_REVIEWED` (DEBUG condition removed).
- `inspectLocalArtifact` pending block: LocalModel.kt:42 removed (replaced with digest-only ABSENT / LOCAL_HASH_MATCH / LOCAL_INVALID).
- ModelPicker debug block: ModelPicker.kt:16-19 gating removed (activationAllowed is owner-enabled).
- Merge path: protected PR, no force-push to main, no direct push to main.
