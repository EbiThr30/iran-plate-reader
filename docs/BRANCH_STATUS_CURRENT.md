# Repository branch status — 2026-12-30 12:33 UTC

**Status snapshot, not an instruction to resume old agents.** The current code candidate is `team/android-product@874e5b2c8af43deab9a6271a8c8d779bf6f0fa42`, [PR #1](https://github.com/EbiThr30/iran-plate-reader/pull/1). This audit records each exact source revision; the documentation-only commit does not change application sources, run a new build, or imply release readiness.

| Branch | Source SHA at review | Branch-only / product-only commits | Exact source CI run(s) | Disposition |
|---|---|---:|---|---|
| `b0-fixes` | `5757c9ca603b368affb101d4411f345d2c3cd306` | 0 / 171 | [52168748831](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52168748831) FAILURE | Historical ancestor; Android SDK setup failed; superseded by current product. |
| `claude/complete` | `721afe328ec4f6064798299af68abab7e578bd3f` | 0 / 16 | [52741341729](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52741341729) SUCCESS; [52731282141](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52731282141) SUCCESS | Integration base; host checks green, emulator skipped at this exact revision. PR #1 targets this branch. |
| `claude/finish` | `8076f9d4f9f169703fe576af414a27fb6498f196` | 0 / 78 | [52480241960](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52480241960) SUCCESS | Historical ancestor; host checks green, no emulator job in exact run. |
| `cloud/complete` | `d0fcbfdbdfeade3327bdea278039c0b4e879a763` | 0 / 103 | [52270461093](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52270461093) FAILURE | Historical ancestor; Android SDK setup failed; superseded by current product. |
| `codex/plate-integration` | `61caf0e2cdcd814ef9d4a6d77ffcc8451d871d08` | 0 / 98 | [52243160794](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52243160794) SUCCESS | Historical ancestor; host checks green, no emulator job in exact run. |
| `dot/clear-glass-ui-20261230` | `07626ab766f5417dcdb01246821b95c0dbc328ee` | 7 / 20 | [52740831387](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52740831387) SUCCESS | Divergent historical UI experiment; its own emulator run succeeded, but safety and product changes diverged. Safe presentation ideas already selectively reviewed. |
| `dot/ui-integration-20261230` | `aa5072f3e9b22fcff691c8fce9ebad2a5b0d124d` | 8 / 16 | [52744725819](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52744725819) FAILURE; [52744725818](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52744725818) SUCCESS | Divergent UI experiment; Android host CI initially failed due to Maven HTTP 429; emulator skipped. Failed-job retry requested, not yet verified. Separate runtime gate workflow must not be interpreted as recognition success. |
| `kilo/continuous-dev` | `f44da252d12a6db8ecea9a8e51b613fc3228435d` | 22 / 55 | [52619209407](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52619209407) SUCCESS | Divergent historical worktree. Host run green; actual emulator was not run by this CI. Useful generic storage-test ideas already reviewed in product. Do not merge this old tree as a whole. |
| `lpi/all-in-one-cards` | `17828b12a0912b882ae550d9ed747441b779b2b7` | 0 / 53 | [52622437487](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52622437487) SUCCESS; [52622429797](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52622429797) FAILURE | Historical ancestor; one exact-SHA host run failed and one succeeded. No emulator job in either run. |
| `main` | `ea18ef079f33995ed594468f61a9e6971357deb1` | 0 / 43 | [52636154166](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52636154166) SUCCESS; [52633841677](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52633841677) SUCCESS | Historical ancestor; left unchanged for owner-led integration. Previous exact-SHA emulator run succeeded; other exact-SHA run skipped emulator. |
| `team/android-product` | `874e5b2c8af43deab9a6271a8c8d779bf6f0fa42` | 0 / 0 | [52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621) SUCCESS | Current product code candidate, exact four-job green CI; PR #1 ready for code integration only. Model and physical-phone gates remain open. |

## Kilo closure decision

- `f44da252d12a6db8ecea9a8e51b613fc3228435d` has 22 commits not in the product graph and is 55 commits behind the product snapshot. The common base is `e200205b2afcf56a1ac9539ecfbb68a4d99d5f6e`.
- Its host CI ran the dataset and local-agent tests, built the debug APK, checked the Room schema, ran unit tests, compiled device tests and ran Lint. It did **not** execute an emulator job. Historical Kilo test reports are not proof of a current physical-phone, inference, or full application test.
- Generic mapping, selected local export safety, cancellation and synthetic persistence work was compared in the [product branch audit at its exact revision](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/BRANCH_INTEGRATION_AUDIT.md). The disk-reopen failure regression was adapted into the newer candidate. Old experimental model and pipeline work is not promoted.
- Kilo's old stage records and plans are archival. Their VERIFIED labels, progress percentages and NEXT commands are not current instructions or current acceptance evidence. The active product release requirements are the current audited V1 scope and model/data gate. Keep the existing branch history for reference.
- **Review completed; source branch not merge-ready.** No branch deletion, force-push, mass cherry-pick or update to main. Do not merge the Kilo tree wholesale.

## Current verified product result

[CI 52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621) at product SHA above: 266 unit tests, 43 actual emulator tests, 51 Python tests, schema checks, Lint, debug APK build and 20 screenshots succeeded. Debug APK is intentionally model-blocked. The decoder-only emulator measurement on the blank 10-minute clip is 6000 delivered frames, 18,091.90413 ms, 3.01531735 ms/frame; sampled PSS peak 75,973 KiB. No inference measurement or physical-phone result is implied.

## Remaining acceptance and merge boundaries

- [QA evidence and limitations](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/ANDROID_PRODUCT_QA.md), [phone test](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/PHONE_TEST.md) and [model/data decision](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md).
- Model/data decision: PENDING. Real accuracy, inference performance, physical-device memory, and actual recognition recovery: NOT MEASURED. No data, model activation, real identifiers or automatic collection introduced by this audit.
- Product PR may be reviewed for code only against claude/complete. The owner chooses when to merge; validate the combined candidate before any main change. A successful old test run does not approve any untested combination.
- The UI-integration retry is a separate check. Its new result, if any, must be recorded with the exact source SHA and run attempt, and cannot replace the verified product evidence.

