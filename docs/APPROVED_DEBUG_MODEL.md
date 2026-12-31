# Model/debug artifact status — owner-enabled, accuracy not measured

> **Superseded status:** this historical entry point previously described a
> blocked/pre-activation candidate. Owner risk acceptance was signed 2026-12-31
> for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights. Real accuracy,
> latency and physical-device performance are NOT MEASURED. See
> [LICENSE_DECISION.md](LICENSE_DECISION.md) and
> [CURRENT_ENGINEERING_STATUS.md](CURRENT_ENGINEERING_STATUS.md).

- The current debug artifact is a historical pre-activation build with no active model. Current branch behavior enables owner personal/non-commercial inference when a user-installed model matches the pinned SHA-256; the model is not bundled.
- Pre-activation [Gate CI](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884579) reported BLOCKED and skipped actual model execution; that run is not an inference success and does not describe current branch behavior.
- Real recognition accuracy, latency and physical-device performance are not measured.
- The [current engineering evidence](CURRENT_ENGINEERING_STATUS.md) and [controlled synthetic phone test](PHONE_TEST.md) cover the restricted candidate and the separate real-model plan.

Historical instructions are not current authorization. The owner risk acceptance
is the current basis for the personal/non-commercial scope; upstream publisher
license is not asserted. No model acquisition or activation instructions belong
in this file.
