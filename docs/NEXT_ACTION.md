# Kilo: current engineering handoff

**Status: archived source, current documented disposition.** This is the authoritative entry point for Kilo after the 2026-12-30 branch review. Old NEXT commands, task percentages and acceptance marks in the historical ledger are not current requirements. Do not resume them.

## Review results

| Workstream | Status | Current evidence |
|---|---|---|
| Historical Kilo build, unit, schema and Lint | VERIFIED AT OLD SOURCE | [52619209407](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52619209407), 187 unit + 19 Python tests; emulator not executed. |
| Product UI and manual review | VERIFIED SYNTHETIC | [52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621), 266 unit + 43 emulator + 51 Python, 20 screenshots. No real recognition. |
| Existing generic storage integrity and explicit local selected output | VERIFIED SYNTHETIC / LIMITS REMAIN | Current product has dedicated regression coverage; actual Android document-provider behavior and process-death recovery are not established. Do not backport old duplicate implementation. |
| Current independent UI candidate | VERIFIED AT ITS SOURCE | [52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059), 267 unit + 42 emulator + 51 Python, 24 screenshot files. Combined source not tested. |
| Real accuracy, model execution, physical-device acceptance | BLOCKED / NOT MEASURED | [Model/data license decision PENDING](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md) and [phone checklist](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/PHONE_TEST.md). |
| Old network cameras, GPS, automatic enforcement, server collection, expanded account/lock features | OUT OF FROZEN V1 | Historical requests are not silently converted into current acceptance requirements. |

See [branch evidence](BRANCH_STATUS_CURRENT.md) and [architecture](MAINTAINER_ARCHITECTURE.md). The current tested product SHA is `874e5b2c8af43deab9a6271a8c8d779bf6f0fa42`, and [PR #1](https://github.com/EbiThr30/iran-plate-reader/pull/1) targets `claude/complete`.

## Remaining steps, in order

1. Owner reviews the independently tested product PR and confirms the intended integration target.
2. Review the separately tested UI changes using isolated branches. Reconcile conflicts without losing fail-closed behavior; do not overwrite the product with an old tree.
3. Freshly validate the combined code, with the existing synthetic host and emulator suites. Record immutable commit, checks, APK digest, scope and failures separately.
4. Carry out the documented authorized physical-device acceptance for the model-blocked debug candidate. Never represent a decoder timing or synthetic fixture as a real model result.
5. Record any independent model/data decision and appropriate scope separately. Do not enable an unreviewed model or collect real footage from this archive.
6. Owner controls final main integration. Preserve older branch history.

**Closeout criterion:** mark a task VERIFIED only for the exact evidence and scope tested; use BLOCKED, DEFERRED, SUPERSEDED or NOT MEASURED elsewhere. The archived Kilo branch is not the place to redo product fixes or elevate historical checks into release acceptance.
