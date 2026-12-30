# Current engineering status — 2026-12-30

**Scope:** offline, model-blocked Android V1 engineering candidate, not a production release or verified real recognizer. This page supersedes older status assertions, while preserving historical revisions.

## Verified code and artifacts

| Evidence | Result |
|---|---|
| Combined tested source | `4be31339e68895a9d26b02e9431b0a1d2808dd81` |
| Integration merge | `74da8da087225e3f0b97459ab9e261c1d113e8a0` (PRs [#1](https://github.com/EbiThr30/iran-plate-reader/pull/1) and [#2](https://github.com/EbiThr30/iran-plate-reader/pull/2), identical Git tree `eee7f71a878c814df0e873edd05cff33c17906c0`) |
| [Exact combined Android CI 52756884558](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558) | All four jobs green; 272 unit tests (0 skips/errors/failures), 51 Python tests, 44 actual synthetic emulator tests, 24 actual screenshot captures, build/schema/Lint passed. |
| [Emulator-verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18243164303) | Raw APK SHA-256 `651b2b4b62e657859a96b179904824513eeb2604090a741ca02e037c372cba10`; matching host and emulator logs. |
| [24 actual screenshot ZIP](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18244950823) | Captured by CI; all 24 PNG hashes and 320×640 dimensions verified against manifest and visuals independently reviewed. Compact screens require scrolling. |
| [Exact merge host CI 52759336262](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52759336262) | 272 unit and 51 Python passed; emulator skipped at merge SHA. Independently rebuilt artifact is NOT the previously emulator-verified binary; use the artifact above. |
| [Gate CI 52756884579](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884579) and [52759336171](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52759336171) | Reported BLOCKED; actual model execution SKIPPED. Not model-smoke or accuracy success. |

Decoder-only synthetic blank-clip timing: 6000 delivered frames (300 replayed, 5700 resumed), 15,259.189404 ms total, 2.543198234 ms/media frame, sampled application PSS peak 79,449 KiB (62 samples). These figures are from an emulator and do not measure inference, physical phone memory or actual process-death recovery.

## Current scope and limits

- Local explicit file selection and preview, disabled unavailable-model states, local manual review and existing user-selected output safeguards.
- UI work is additive presentation and error/cancellation feedback. No model activation, recognition improvement, network sources, GPS collection, background collection, automatic enforcement or external sending.
- The [model/data decision](LICENSE_DECISION.md) is **PENDING**, enforced in picker/staging/runtime. Actual recognition accuracy, inference speed and physical-phone acceptance are **NOT MEASURED**.
- The [phone-test checklist](PHONE_TEST.md) is the owner acceptance procedure for the restricted debug candidate, using only controlled synthetic input.
- Historical Kilo and old branches were reviewed, not merged wholesale. [Integration record](COMBINED_UI_INTEGRATION.md), [next actions](NEXT_ACTION.md), [historical branch task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/KILO_TASK_DISPOSITION.md), [maintainability architecture](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md).

## Promotion — COMPLETE

[PR #3](https://github.com/EbiThr30/iran-plate-reader/pull/3) merged the tested application tree into main at `1b2be71188eebddfacacb3caca9169879c4e9f88` (zero file differences from the combined tested source). [PR #4](https://github.com/EbiThr30/iran-plate-reader/pull/4) added six Markdown-only changes at `ddd6442b9e4465d718b2d6af1d5d2649a44e3edd`. [Main code host CI 52761581333](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581333) and [main documentation-merge host CI 52761669276](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761669276) both passed 272 unit tests (zero skips/errors/failures), 51 Python tests, build/schema/Lint; emulator skipped on both main runs. [Main gate validation 52761581056](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581056) and [runtime 52761581059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581059) reported BLOCKED, actual validation/execution SKIPPED. Later host rebuild APKs differ in hash from the independently emulator-tested artifact above. This final two-document handoff update does not change the application tree or claim a fresh build.

**Handoff:** Do not redo the closed merge. Start future bounded engineering work from current main and verify the exact source SHA. Owner physical-phone acceptance and model/data decision remain outstanding; no production approval or actual recognition claim.
