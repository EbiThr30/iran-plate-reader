# NEXT_ACTION — frozen V1

The V4/V5 integration and metadata-only audit have already been merged by the
maintainer. Observed main: `849af969f6c66008f594411b79144cd635fbfb11`.
The tree is identical to [CI #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723)
source `e42d27a12f5a905c6d5b3705a02e07d490078fcb`: 273 unit, 58 Python,
44 synthetic emulator tests, 24 screenshots, build and lint passed. Exact
main [CI #122](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52829330752)
passed host checks only (emulator SKIPPED). See [current evidence](CURRENT_ENGINEERING_STATUS.md).
Do not redo historical merged PRs or present any skipped check as a pass.

## Remaining gates

1. Use [the exact emulator-verified APK #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18272706476) for [controlled synthetic phone acceptance](PHONE_TEST.md). Record the real device/OS, APK hash, app-visible errors, behavior of cancellation/recovery and locally selected document provider. No real identifier input.
2. [Model/data license decision](LICENSE_DECISION.md) remains PENDING; owner review plus independently documented rights and authorized controlled scope are required. The [metadata scan](LICENSE_SCAN.md) is not clearance. Keep the existing technical gate blocked.
3. Actual recognition, inference latency, physical-phone RAM, physical-device behavior and actual process-death recovery remain NOT MEASURED. Do not equate decoder-only emulator results with inference.

## Deferred / out of scope

Network cameras, background or GPS collection, automatic enforcement, server
sending, tracking and matching, public-road collection and model activation.
No external weights/data or self-attested approval on this task. Historical
integration documentation remains for reference: [integration](COMBINED_UI_INTEGRATION.md).
