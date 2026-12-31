# Kilo constraints and gates

## Rights gate: PASS (owner-reviewed, personal/non-commercial scope)
- Upstream weight/data rights: NOT VERIFIED.
- Owner risk acceptance: SIGNED, personal only, documentary (docs/LICENSE_DECISION.md). Not a publisher license.
- MODEL_RIGHTS_REVIEWED=true (LocalModel.kt:26) — opens Debug and Release activation for a user-provided model.
- Owner basis: "Owner risk acceptance and authorization; upstream publisher license is not asserted by this record."

## Technical gate: PASS
- Evidence: app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt (DIGEST, writePinnedModel, verifyModelDigest, requireActivationAllowed, inspectLocalArtifact).
- Model file absence: handled (ABSENT / LOCAL_INVALID); no model asset is bundled.
- SHA check: implemented (verifyModelDigest); invalid digest rejected before replacing existing file.
- Blank-frame probe: executed on install; failure rejects install and preserves existing file.
- Runtime compatibility: ONNX Runtime session + tensor contract (ModelTensorContract.kt).
- Memory: MAX_MODEL_STREAM_BYTES 16MB; size guard.
- Resource release: Engine.close() closes session and recycles bitmap.
- activationAllowed = MODEL_RIGHTS_REVIEWED (no BuildConfig.DEBUG condition) — same guard path in Debug and Release.

## Accuracy gate: NOT MEASURED
- No independent evaluation performed yet. Required: day/night, vehicle-level split, exact-full-plate metric, 95% CI, false positives, duplicates.
- Real-device accuracy = NOT MEASURED until the owner runs end-to-end verification.

## Operational gate: PASS (guards intact)
- Manifest: CAMERA only; allowBackup=false; no location/internet permissions.
- Source: no location tracking, no RTSP/RTMP/ONVIF network camera.
- Review decision: requires explicit human approval (decideInternal with approved flag; plate + violation + address required).
- No auto-decide in VideoProcessingViewModel, CameraProcessingViewModel, PipelineFrameProcessor.
- Manual review UI present (ثبت دستی / تأیید دستی).
