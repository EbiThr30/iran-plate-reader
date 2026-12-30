# Kilo task disposition — reconciled engineering evidence

This page reconciles the 36 historical parent IDs and the C04.a proposal in the Kilo ledger. The old cursor's 15/36 conflicts with its own verified list and separate entries; do not derive a new percentage from it. The historical ledger is frozen. Current evidence is exact-source CI and the product scope, not an instruction to re-open older work.

**Legend:** VERIFIED SYNTHETIC = the current product has engineering-level synthetic evidence only; HISTORICAL = the old evidence has not been reproduced as a current runtime result; SUPERSEDED = the active candidate covers this work or it is no longer needed; BLOCKED = required evidence unavailable; DEFERRED/OUT OF SCOPE = not part of the frozen V1.

| ID | Disposition | Evidence or limitation |
|---|---|---|
| A01 | SUPERSEDED | Current branch and architecture audit is the source of truth. |
| A02 | VERIFIED SYNTHETIC | Product CI exact 266 unit, 43 emulator, 51 Python. |
| A03 | HISTORICAL | Prior synthetic checks do not constitute real-world acceptance. |
| A04 | VERIFIED ENGINEERING | Exact model-blocked debug APK constructed and hash matched host/emulator. Not release. |
| B01 | BLOCKED | Physical-phone and authorized rights evidence absent. |
| B02 | BLOCKED ACTIVATION; GATE VERIFIED | Current PENDING model/data decision enforced. |
| B03 | HISTORICAL | Existing synthetic checks are not device/model evidence. |
| B04 | HISTORICAL | Old synthetic evidence not actual model performance; no further expansion. |
| B05 | HISTORICAL | Real output accuracy not measured; manual review remains explicit. |
| B06 | VERIFIED DECODER ONLY | Existing synthetic import/error/cancellation checks; blank-clip decoder performance, not inference. |
| C01 | HISTORICAL | Prior generic regressions do not establish real-world results. |
| C02 | VERIFIED SYNTHETIC | Current manual review and persisted decisions tested. |
| C03 | HISTORICAL / SYNTHETIC | Existing abstract tests do not establish actual recognition quality. |
| C04 and C04.a | DEFERRED | Historic alternate proposal is not current production schema authority. |
| C05 | DEFERRED | Historical proposal not part of current model-blocked candidate. |
| C06 | VERIFIED SYNTHETIC; PARTIAL | Current private-file failure/reopen coverage; actual process-death recovery remains unmeasured. |
| C07 | BLOCKED | No real model/phone acceptance. |
| D01 | VERIFIED SYNTHETIC | Current production database migration regression; no destructive conversion. |
| D02 | VERIFIED SYNTHETIC | Existing local manual group metadata tests; no inferred location. |
| D03 | VERIFIED SYNTHETIC | Existing manual correction/approval/reject and transactional tests. |
| D04 | VERIFIED SYNTHETIC | Existing actual emulator review/menu flow; phone unmeasured. |
| D05 | VERIFIED SYNTHETIC | Current user-mediated local document output tests. |
| D06 | VERIFIED SYNTHETIC | Current selected-only output safeguards; physical provider not measured. |
| D07 | VERIFIED SYNTHETIC; LIMITS REMAIN | Existing cancellation/error cases; never claim arbitrary provider or power-loss cleanup. |
| E01 | BLOCKED | Physical phone preview acceptance unmeasured. |
| E02 | BLOCKED | Actual phone rotation/zoom acceptance not established. |
| E03 | OUT OF SCOPE | Historical external camera proposal. |
| E04 | OUT OF SCOPE | Historical device-source integration proposal. |
| E05 | OUT OF SCOPE | Historical network integration proposal. |
| E06 | OUT OF SCOPE | Historical external source acceptance. |
| Q01 | VERIFIED SYNTHETIC | Independent invented arithmetic tests only; not actual recognition. |
| Q02 | SYNTHETIC CHECKS COVERED; REAL BLOCKED | Actual accuracy is NOT MEASURED. |
| Q03 | SYNTHETIC CHECKS COVERED; PHONE BLOCKED | Data-tool checks and decoder-only timing are not model or physical-device performance. |
| Q04 | VERIFIED BOUNDED SYNTHETIC | Existing private storage, explicit output, model gate, no-backup/permission review; not a general privacy certification. |
| R01 | BLOCKED | Physical-device acceptance remains open. |
| R02 | BLOCKED | Owner integration, combined CI, rights, and release acceptance pending. |

## Evidence links

- [Kilo exact host CI 52619209407](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52619209407), source `f44da25`.
- [Product exact CI 52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621), source `874e5b2`; [PR #1](https://github.com/EbiThr30/iran-plate-reader/pull/1).
- [Independent UI exact CI 52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059), source `14d0001`.
- [Branch closeout](BRANCH_STATUS_CURRENT.md), [maintainer architecture](MAINTAINER_ARCHITECTURE.md), [next actions](NEXT_ACTION.md).
- [Model/data decision PENDING](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md), [phone tests NOT MEASURED](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/PHONE_TEST.md).

The review of all ledger IDs is complete; the statuses deliberately distinguish scope from actual acceptance. No real data, model activation, inference claims or new collection behavior was added.
