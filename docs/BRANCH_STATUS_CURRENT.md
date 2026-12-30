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


## Individual Kilo document reconciliation

Independent review of the historical files found the following distinctions. No old instructions are resumed.

| Document | Current interpretation |
|---|---|
| KILO_AUTOCOMMIT_V2.md | Historical stage ledger, not the current release checklist; prior VERIFIED counters and NEXT commands are not current. |
| KILO_BACKEND_STATUS.md | Historical partial/reviewed stages; current product supersedes the generic mapper, storage and selected export work. No missing safe production storage fix was established. |
| KILO_E03_ASSESSMENT.md | Historical assessment, not measured current phone or model acceptance. |
| KILO_Q04_AUDIT.md | Historical privacy review. It does not prove that the older model gate is fail-closed or guarantee no leakage. The current product license decision governs. |
| KILO_TEST_CHECKLISTS.md | Historical checklist; current synthetic arithmetic/data-tool checks are not real recognition results. Physical-device and model/data rights gates remain open. |
| KILO_TEST_RESULTS.md | Historical test evidence includes differing ZIP test counts and a demo-navigation failure. The later exact Kilo host run is the only current source-CI claim for this tree: 187 unit tests, zero skips/errors/failures, 19 Python dataset tests, no emulator job. Product exact CI separately succeeded with 266 unit, 43 emulator and 51 Python tests. |
| docs/NEXT_ACTION.md, PROGRESS.md, README.md, TEST_REPORT.md | Older revisions, artifact references and historical phase reports are not the current release state. Follow the exact product acceptance and CI links above. |

The Kilo unique private write-failure reopen test is narrower than actual process-death recovery or a database transaction rollback. Its generic test idea has a newer synthetic regression in product. No real recovery outcome was measured.

The old archive does not contain the newer enforced PENDING model/data decision. Do not execute historical acquisition or model workflows and do not replace the current product gate with the older branch. The current product's offline, blocked-model debug build is the only verified product candidate in this review.

## Documentation-only updates after the source snapshot

Branch-specific status files were committed separately on the six historical branches b0-fixes (`b8bd91517d30e8f28af89c314e2666b968a25285`), claude/finish (`8b8134471dd3913d1c2ffeaecd2f2f86e0e5035c`), cloud/complete (`2c94e3c690a395defe3ab643b7d7716ee4bdcec7`), codex/plate-integration (`7cc7328dca439840aae53949e940e7064dfcf290`), dot/clear-glass-ui-20261230 (`27c47da824eacc7bd846c4c05c8bc2a945ab240f`), and lpi/all-in-one-cards (`94e4dc22cfdea120b3c3aafc03a93b6e886f7e31`). Every commit was verified to modify only its new status note. These notes intentionally do not kick off new builds. Former ancestor relationships in the table are comparisons of the original source revisions, not claims that the new documentation commits are ancestors. No branch code was merged or duplicated.

The exact tested product head, integration base and main remain untouched to preserve their test/PR identities. The current PR description records the exact final product result; older QA text within the tested snapshot should be read as historical.

## Concurrent UI branch update

After the snapshot, `dot/ui-integration-20261230` moved independently from `aa5072f3e9b22fcff691c8fce9ebad2a5b0d124d` to `14d0001c448ed36b4f25fbed39344517b8dba1ee`. The previous retry [52744725819](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52744725819) was started for the older revision; it cannot certify the new one. The new exact-source [Android run 52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059) was in progress at review. Separate gate workflow [52750857120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857120) was successful, which does not establish model execution or recognition. Retain the active UI branch unchanged while its owner and CI are working. No merge-ready declaration for this branch until its actual current source and integration are verified.

## Final independent UI CI check

The active UI branch remained at `14d0001c448ed36b4f25fbed39344517b8dba1ee` when checked. Exact [Android CI 52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059) completed **SUCCESS**, all four jobs green. Host job 163267157875: 267 unit tests, zero skipped/failures/errors; debug build, schema, Lint and device-test compilation passed. Dataset job 163267158157: 19 + 32 = 51 Python tests. Emulator job 163270366487: 42 of 42 actual instrumented tests passed, 24 actual screenshot files reported. Screenshots artifact [18241606573](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059/artifacts/18241606573) (not visually inspected in this check). Raw APK SHA-256 `a2850996b1e16f879e1b3a51b7f3d59e85e890f46709b8aafc975ce944c4cdb6` independently matched host and emulator logs; [debug APK artifact 18241801195](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059/artifacts/18241801195).

The previous revision `aa5072f3e9b22fcff691c8fce9ebad2a5b0d124d` retry [52744725819](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52744725819) overcame the Maven error but failed three of 42 emulator tests, and produced zero actual screenshots. It is superseded, not green. The new exact source has separate passing evidence.

[Gate run 52750857120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857120) reported BLOCKED while model execution was SKIPPED. Inference and real physical-phone acceptance remain NOT MEASURED.

Product PR #1 was rechecked: open, mergeable, head `874e5b2c8af43deab9a6271a8c8d779bf6f0fa42`, base `721afe328ec4f6064798299af68abab7e578bd3f`. Its independent exact CI was green. The two passing UI/product source trees are divergent; passing independently does not prove a combined tree, which must receive fresh testing before the owner merges into main. No app, source, model or branch merge changes were made by this documentation-only check. Main was unchanged at `ea18ef079f33995ed594468f61a9e6971357deb1`.

**All-branch audit and documentation closeout: complete. Code review/merge of the tested product PR is ready for owner action. Combined integration, rights and device acceptance are not a completed release.**
