# Feature and evidence audit — current combined V1

See [current engineering status](CURRENT_ENGINEERING_STATUS.md). [Historical audit](https://github.com/EbiThr30/iran-plate-reader/blob/21436426c7e5d3e34cca7021b0e060a3e9d55e31/docs/FEATURE_AUDIT.md) is preserved separately.

| Area | Verified status | Evidence / remaining limit |
|---|---|---|
| Build, schema, Lint and host tests | PASS | Exact main #155, 273 JVM unit and 58 Python tests. |
| UI/navigation, Persian RTL, theme and accessibility | PASS — synthetic emulator | #155 45 tests and 24 captures; PR15 preview-only/accessibility polish integrated. Full phone and assistive-technology acceptance unmeasured. |
| Local explicit input, errors, cancellation and preview | PASS — synthetic | Existing decoder-only and preview tests; no model execution. |
| Manual review/persistence and bounded existing local output | PASS — synthetic | Existing safeguards, migration, invalid-state and destination cancellation tests. Actual process death, phone persistence and document providers unmeasured. |
| Repository worktrees | PASS — tree metadata | PR16 removed 22 gitlinks; current main `git ls-tree` has zero. No local deletion. |
| License metadata | PASS — declarations only | Seven public declarations, six synthetic audit tests; upstream weight and data rights NOT VERIFIED. |
| Model/data gate | BLOCKED | Owner risk acceptance SIGNED documentary only; technical gate remains blocked. |
| Actual recognition and inference | NOT MEASURED | No actual model or independent authorized validation. Decoder metrics separate. |
| Network/GPS/background collection, tracking, external sending, enforcement | OUT OF V1 | Not in bounded engineering scope. |
| Physical phone or release acceptance | NOT MEASURED | [Controlled checklist](PHONE_TEST.md) remains open. |

Exact tested main `21436426c7e5d3e34cca7021b0e060a3e9d55e31`;
[CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258).
