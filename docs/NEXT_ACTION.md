# NEXT_ACTION — owner-enabled personal V1

See [current engineering status](CURRENT_ENGINEERING_STATUS.md) for the exact source, CI, artifacts and limits. The owner risk acceptance is SIGNED for personal, non-commercial use, and the app is enabled with a user-installed, SHA-256-pinned model. The historical PR #15 debug artifact predates owner activation; use it only for synthetic/decoder-only checks, not as a model-enabled build.

## Remaining gates

1. Owner-device acceptance: build/install the current owner-enabled app with the owner's own `iran_lpr_yolov8_640.onnx` (SHA-256 `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`) and run [PHONE_TEST.md](PHONE_TEST.md). Record device/OS, APK hash, model status, manual review, export and recovery. Real inference, accuracy and physical-device behavior remain NOT MEASURED until independently validated.
2. Owner risk acceptance: SIGNED (personal, non-commercial, documentary; NOT a publisher license). Upstream weight/data rights NOT VERIFIED. Release inference on the owner's own devices is enabled under the same acceptance; commercial use, redistribution and public APK distribution remain NO. All technical guards intact.
3. PR #15 is merged; PR #22 is open and mergeable at `591b19ff2e9e6872f81ac177ba87b2cf06e9d428` with all CI jobs green; PR #13 is closed as superseded by the current owner-enabled docs. Do not merge old branches or replay historical artifacts; merge PR #22 only on explicit owner decision.
4. Actual recognition accuracy, inference latency, physical-phone RAM, document-provider behavior and process-death recovery remain NOT MEASURED. A release or accuracy claim requires separate acceptance evidence.

## Deferred / out of scope

Network cameras, live GPS collection, background collection, automatic enforcement, server sending, tracking or model activation without approval. Historical branch work was reconciled and archived; do not replay old ledgers or merge obsolete trees. See [integration](COMBINED_UI_INTEGRATION.md).
