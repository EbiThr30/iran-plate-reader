# Current engineering status — 2026-12-30

**Scope:** offline, model-blocked Android V1 engineering candidate for explicit local input/preview and manual local review. Not a production release or verified recognizer. Prior records are retained at [the historical main revision](https://github.com/EbiThr30/iran-plate-reader/blob/8eac0923e60a2d6bd9f2ff4384e94dacf74a9bae/docs/CURRENT_ENGINEERING_STATUS.md).

## Verified code and artifacts

| Evidence | Observed result |
|---|---|
| V4/V5 integration | `16c7c68f83656229e950b36cd9d5756d540f379e`, [PR #11](https://github.com/EbiThr30/iran-plate-reader/pull/11), [CI #112](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52821960144): 273 unit, 52 Python, 44 emulator, 24 screenshots. |
| Combined tested source including metadata audit | `e42d27a12f5a905c6d5b3705a02e07d490078fcb`, [CI #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723). All four jobs passed: 273 unit (0 skipped/failures/errors), 58 Python (20 dataset + 32 benchmark + 6 license audit), 44 synthetic emulator tests and 24 screenshots, build/schema/Lint. |
| Observed main | `849af969f6c66008f594411b79144cd635fbfb11`, [PR #12](https://github.com/EbiThr30/iran-plate-reader/pull/12). Local Git confirmed both this merge and the #120 tested source have tree `ac0798252178bba3a4f4f91d43545fee235d3e1d`; no file differences. |
| [Emulator-verified debug APK #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18272706476) | Raw APK SHA-256 `96087d54a11fe829898d2a41480323eeb04cbf0d7958afb9b0bb86829f2373e7`; matches host and emulator logs. Restricted synthetic test build only. |
| [24 screenshot artifacts #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18271388566) | CI logs explicitly record 24 genuine captures; this documentation update did not independently visually re-review these files. |
| [Main host CI #122](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52829330752) | 273 unit, 58 Python and host build/Lint passed; emulator explicitly SKIPPED. Its separate raw APK hash `aa5b604dd62a63a556dc2ef3823f650561baa26d49070ab452e6ecf183e6f6e3` differs; it is not the #120 emulator-tested binary. |
| [Runtime gate](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52829330815) / [artifact gate](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52829330966) | Reports explicitly BLOCKED; actual model execution/validation SKIPPED. |

## Measurements, not extrapolations

#120 measured decoding of the uniform 10-minute nonidentifying fixture: 6,000
frames (300 replayed, 5,700 resumed), 16,979.761738 ms elapsed,
2.829960289666667 ms/media frame, sampled PSS peak 78,635 KiB (62 samples).
These were emulator decoder-only observations, not model inference or
physical-phone measurements. Actual process-death recovery was NOT MEASURED.

## Remaining acceptance and constraints

- [PHONE_TEST.md](PHONE_TEST.md): controlled acceptance on an authorized disposable phone (S21 or equivalent), and separately an older supported Android 10 device where available. Record device/OS, exact APK hash, observed result for each step, process-death and document-provider behavior. No real footage or identifiers.
- [LICENSE_DECISION.md](LICENSE_DECISION.md): PENDING. [Metadata scan](LICENSE_SCAN.md) and its six synthetic tests verify declared-license reporting only. No acquisition, legal clearance, model inference, training/evaluation-data permission, accuracy or physical-phone inference/behavior has been verified.
- No model activation, new identity capture or matching, background or GPS collection, external/network cameras, automatic enforcement or server sending. Existing explicit local preview, manual review and bounded local output remain unchanged.
- No duplicate merger of archived branches: start any new bounded task from verified current main. This handoff is documentation-only, not a new binary or a release authorization.
