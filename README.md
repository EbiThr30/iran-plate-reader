# iran-plate-reader — Kilo historical branch

**Branch disposition: reviewed and superseded; not a release or wholesale merge candidate.**

The current tested code candidate is [team/android-product at 874e5b2](https://github.com/EbiThr30/iran-plate-reader/tree/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42), under [PR #1](https://github.com/EbiThr30/iran-plate-reader/pull/1). The model is intentionally blocked pending model/data rights; this is an offline Android product and manual-review candidate, not a verified recognizer.

## Maintainer entry points

- [Exact branch and CI status](docs/BRANCH_STATUS_CURRENT.md) — all eleven reviewed sources, test results and merge boundaries.
- [Kilo task-by-task disposition](docs/KILO_TASK_DISPOSITION.md) — all 36 historical parent IDs and C04.a.
- [Current Kilo next actions](docs/NEXT_ACTION.md) — open, superseded and verified categories.
- [Senior engineering architecture and maintenance guide](docs/MAINTAINER_ARCHITECTURE.md).
- Current tested product [QA](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/ANDROID_PRODUCT_QA.md), [phone acceptance](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/PHONE_TEST.md) and [PENDING model/data decision](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md).

## Evidence and boundaries

The Kilo source snapshot `f44da252d12a6db8ecea9a8e51b613fc3228435d` passed [host CI 52619209407](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52619209407): 187 unit tests, 19 Python tests, build/schema/Lint; no emulator execution. Subsequent Kilo commits record documentation, not a new build. Historical plans and reports are preserved in Git and are not live instructions.

The product's exact [CI 52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621) passed 266 unit, 43 actual emulator, 51 Python tests, build/Lint/schema; model inference and physical-device acceptance remain NOT MEASURED.

The independent UI source `14d0001c448ed36b4f25fbed39344517b8dba1ee` has [green CI 52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059), but the combined source must be retested. No obsolete runtime/model workflow should be invoked from this archive. The owner controls final integration; no direct main update.
