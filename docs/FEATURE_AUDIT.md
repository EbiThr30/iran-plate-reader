# Feature and evidence audit — current combined V1

See [current engineering status](CURRENT_ENGINEERING_STATUS.md) for immutable
source, APK hashes, CI counts and limitations. Older detailed records are
[preserved in Git history](https://github.com/EbiThr30/iran-plate-reader/blob/8eac0923e60a2d6bd9f2ff4384e94dacf74a9bae/docs/FEATURE_AUDIT.md).

| Area | Status | Evidence / remaining limit |
|---|---|---|
| Build, schema, Lint, host tests | PASS | #120 and exact main #122: 273 unit, 58 Python including 6 metadata audit tests. |
| UI/navigation, Persian RTL, theme and accessibility | PASS — synthetic emulator | #120: 44 tests and 24 actual screenshots; V4 synthetic save/IME checks and V5 truthful dashboard. Physical device and full assistive-technology acceptance unmeasured. |
| Local explicit input/error/cancellation and preview | PASS — synthetic | Existing preview/decoder tests, no model execution. |
| Manual review and persistence | PASS — synthetic | Existing safeguards, migrations and invalid-state tests; actual process death and phone persistence not measured. |
| Existing local selected output | PASS — synthetic | Explicit-selection and destination cancellation/error safeguards; real phone document providers unmeasured. |
| License metadata evidence | PASS — metadata only | 7 public declarations scanned, 6 synthetic tests; no weight or training-data permission established. |
| Model/data gate | PENDING — blocked | Main artifact/runtime jobs explicitly SKIPPED because rights remain unresolved. |
| Actual recognition and inference | NOT MEASURED | No real model, authorized validation data or phone measurements. Decoder results are separate. |
| Network/GPS collection, tracking, external sending, enforcement | OUT OF V1 | Not part of this bounded candidate. |
| Release/on-phone acceptance | NOT MEASURED | [Controlled checklist](PHONE_TEST.md) open. |

#120 source `e42d27a12f5a905c6d5b3705a02e07d490078fcb` and observed main
`849af969f6c66008f594411b79144cd635fbfb11` have identical Git tree. Exact main
#122 ran host checks only; use the actual [emulator-verified APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18272706476),
not a different rebuilt binary.
