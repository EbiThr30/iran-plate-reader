# Current engineering status — 2026-12-31

**Scope:** offline Android V1 engineering candidate with owner-authorized on-device model inference enabled for personal, non-commercial use on owner's own devices. Not a production release or verified real recognizer. This page supersedes older status assertions, while preserving historical revisions.

## Checking this activation build

The offline picker verifies the pinned file and probes the engine before replacing any prior installation. Open **بیشتر → مدیریت مدل** to run the check again. A matching hash is insufficient. The status **اجرای مدل تأیید شد** requires a real blank-frame inference on this device.

An incomplete single-plate frame can trigger at most one rescaled retry. The decoder requires a measured plate box, a complete supported glyph sequence from one pass and successful grammar validation to promote a retry. It never joins characters across frames. Manual review still applies. Synthetic checks do not establish field accuracy.

Android CI checks APK native libraries, runs JVM tests and can run the weight-free JNI smoke on an emulator. The contract jobs do not execute the owner's weights. See [phone checks](PHONE_TEST.md) for the separate physical-device step.

## Historical code and artifacts

| Evidence | Result |
|---|---|
| Combined tested source | `4be31339e68895a9d26b02e9431b0a1d2808dd81` |
| Integration merge | `74da8da087225e3f0b97459ab9e261c1d113e8a0` (PRs [#1](https://github.com/EbiThr30/iran-plate-reader/pull/1) and [#2](https://github.com/EbiThr30/iran-plate-reader/pull/2), identical Git tree `eee7f71a878c814df0e873edd05cff33c17906c0`) |
| [Exact combined Android CI 52756884558](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558) | All four jobs green; 272 unit tests (0 skips/errors/failures), 51 Python tests, 44 actual synthetic emulator tests, 24 actual screenshot captures, build/schema/Lint passed. |
| [Emulator-verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18243164303) | Raw APK SHA-256 `651b2b4b62e657859a96b179904824513eeb2604090a741ca02e037c372cba10`; matching host and emulator logs. |
| [24 actual screenshot ZIP](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18244950823) | Captured by CI; all 24 PNG hashes and 320×640 dimensions verified against manifest and visuals independently reviewed. Compact screens require scrolling. |
| [Exact merge host CI 52759336262](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52759336262) | 272 unit and 51 Python passed; emulator skipped at merge SHA. Independently rebuilt artifact is NOT the previously emulator-verified binary; use the artifact above. |
| [Gate CI 52756884579](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884579) and [52759336171](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52759336171) | Historical gate CI predating owner activation; reported BLOCKED and actual model execution SKIPPED. Not model-smoke or accuracy success. |

Decoder-only synthetic blank-clip timing: 6000 delivered frames (300 replayed, 5700 resumed), 15,259.189404 ms total, 2.543198234 ms/media frame, sampled application PSS peak 79,449 KiB (62 samples). These figures are from an emulator and do not measure inference, physical phone memory or actual process-death recovery.

## Current scope and limits

- Local explicit file selection and preview, disabled unavailable-model states, local manual review and existing user-selected output safeguards.
- Owner-authorized on-device model inference enabled via `MODEL_RIGHTS_REVIEWED=true` (LocalModel.kt:26) for personal, non-commercial use on owner's own devices. Weights user-installed to `noBackupFilesDir/iran-640.onnx`, SHA-256 pinned, all guards intact.
- UI work is additive presentation and error/cancellation feedback. No new recognition model, network sources, GPS collection, background collection, automatic enforcement or external sending.
- The [model/data decision](LICENSE_DECISION.md) is **SIGNED** (owner risk acceptance, personal only, documentary; upstream publisher license NOT asserted). Actual recognition accuracy, inference speed and physical-phone acceptance are **NOT MEASURED**.
- The [phone-test checklist](PHONE_TEST.md) is the owner acceptance procedure for personal devices with a user-installed model; it separates controlled nonidentifying decode-only checks from the separate real-model acceptance plan, and real inference remains NOT MEASURED until independently validated.
- Historical Kilo and old branches were reviewed, not merged wholesale. [Integration record](COMBINED_UI_INTEGRATION.md), [next actions](NEXT_ACTION.md), [historical branch task disposition](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/KILO_TASK_DISPOSITION.md), [maintainability architecture](https://github.com/EbiThr30/iran-plate-reader/blob/86878436d725339647fcfa231120b137da765763/docs/MAINTAINER_ARCHITECTURE.md).

## Promotion — COMPLETE

[PR #3](https://github.com/EbiThr30/iran-plate-reader/pull/3) merged the tested application tree into main at `1b2be71188eebddfacacb3caca9169879c4e9f88` (zero file differences from the combined tested source). [PR #4](https://github.com/EbiThr30/iran-plate-reader/pull/4) added six Markdown-only changes at `ddd6442b9e4465d718b2d6af1d5d2649a44e3edd`. [Main code host CI 52761581333](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581333) and [main documentation-merge host CI 52761669276](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761669276) both passed 272 unit tests (zero skips/errors/failures), 51 Python tests, build/schema/Lint; emulator skipped on both main runs. [Main gate validation 52761581056](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581056) and [runtime 52761581059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52761581059) reported BLOCKED, actual validation/execution SKIPPED. Later host rebuild APKs differ in hash from the independently emulator-tested artifact above. This final two-document handoff update does not change the application tree or claim a fresh build.

**Handoff:** Do not redo the closed merge. Start future bounded engineering work from current main and verify the exact source SHA. Owner physical-phone acceptance and independent accuracy validation remain outstanding; the owner risk acceptance is signed for personal, non-commercial use, but there is no production approval or actual recognition claim.


## 2026-12-31 engineering handoff — PR #15

The phone-feedback engineering candidate `d8ce125542a403d61be6a59c94abaf8fffdba54b` passed all four jobs in [52841204760](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760): 273 JVM tests (0 skipped/errors/failures), 58 Python tooling tests, 45 actual emulator tests and 24 actual screenshots. [Verified debug artifact](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760/artifacts/18278872567), raw APK SHA-256 `bdf4975b75f00c24e63b952b1591c83201980f4c376068133b6287cb3a2b5702`; [screenshots](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760/artifacts/18277688725). Independently checked downloaded APK hash and archive CRC, and reviewed all 24 captures. This artifact belongs to the old exact tested candidate, not any subsequent SHA.

At reconciliation, main `d8919d8043efc1239ffcb1fc2ff0817c65f0d343` had six documentation-only changes since the previous base. [Main CI 52850576042](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52850576042) passed host jobs, emulator SKIPPED. PR #15 incorporates PR #14; do not merge #14 separately. See [engineering plan](ENGINEERING_FACTORY_PLAN.md) and [PR #15](https://github.com/EbiThr30/iran-plate-reader/pull/15) for the reconciled candidate and its exact-source final CI evidence; a fresh complete run is required. PR #13 is a separate historical documentation draft; consolidate only unique truthful evidence, not duplicate old instructions.

Owner risk acceptance is documented as SIGNED for personal use only, not a publisher license or clearance. Upstream weight/data rights NOT VERIFIED. Model inference is enabled under owner risk acceptance, including Release inference on the owner's own devices under the same acceptance. Physical Samsung S21 acceptance, actual process death recovery, physical device RAM and recognition accuracy remain NOT MEASURED. The corrected [phone checklist](PHONE_TEST.md) specifies nonidentifying decode-only testing and a separate real-model plan. No production readiness claim.

## 2026-12-31 owner activation handoff — PR #22

Owner-enabled branch `kilo/owner-activation-final` ends at `e3d4b83` (documentation-only verification commit; code final commit `591b19ff2e9e6872f81ac177ba87b2cf06e9d428`, handoff commit `3e06353`). [PR #22](https://github.com/EbiThr30/iran-plate-reader/pull/22) is open, mergeable, based on `3fdd286f24535310fb379e7c9e52571ffd432fca`. Final CI runs `52894483249` (Android CI), `52893910899` (runtime smoke) and `52893910928` (model contract) are green; `52893910990` and duplicate `52893906221` also green. `build-test-lint` reports 282 tests, 0 skipped, 0 failures, 0 errors, with every required class non-empty; `dataset-tests` and `local-agent-tests` pass; the synthetic emulator is skipped, not a real failure. No weights, model assets, dataset archives or fabricated license are committed. Real inference, accuracy, latency, RAM, document-provider behavior and process-death recovery remain NOT MEASURED. See [KILO_PHASE4_HANDOFF.md](KILO_PHASE4_HANDOFF.md) and the [integration log](KILO_MODEL_INTEGRATION_LOG.md).
