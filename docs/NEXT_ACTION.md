# NEXT_ACTION — frozen V1

Observed main `21436426c7e5d3e34cca7021b0e060a3e9d55e31` already contains
V4/V5, metadata audit, PR #15 UI/accessibility polish and PR #16 Gitlink
cleanup. [Exact main CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258)
passed 273 JVM, 58 Python, 45 actual synthetic Emulator tests, 24 screenshots,
build/schema/Lint. See [current engineering status](CURRENT_ENGINEERING_STATUS.md).
Do not repeat archived PR merges or infer model/phone acceptance from these tests.

## Remaining gates

1. Install the [exact #155 emulator-verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258/artifacts/18290810177) only on an authorized disposable phone using [controlled synthetic acceptance](PHONE_TEST.md). Record real device/OS, APK hash, each step, cancellation/recovery and local document provider behavior.
2. Owner risk acceptance is SIGNED for personal/non-commercial use only, documented in [LICENSE_DECISION](LICENSE_DECISION.md). Upstream weight and data rights remain NOT VERIFIED; the technical gate is BLOCKED. Do not treat signing, source metadata, or test success as clearance.
3. Actual recognition, inference latency, device RAM, full physical device behavior and real process-death recovery remain NOT MEASURED. Decoder-only timing is not inference timing.

## Deferred / out of scope

Network cameras, tracking/matching, public-road collection, GPS/background
collection, automatic enforcement, server sending, model acquisition/activation,
and expanded bulk collection/export. No production readiness claim.
