# Feature and evidence audit — current combined V1

For exact immutable source, CI counts, artifacts and decoder-only measurements, see [current engineering status](CURRENT_ENGINEERING_STATUS.md). Older detailed phase records are retained in the Git history at [the previous reviewed revision](https://github.com/EbiThr30/iran-plate-reader/blob/74da8da087225e3f0b97459ab9e261c1d113e8a0/docs/FEATURE_AUDIT.md); these are historical engineering observations and not current release instructions.

| Area | Status | Evidence / remaining limit |
|---|---|---|
| Build, schema, Lint and host tests | PASS | Exact combined CI 52756884558; 272 unit tests and 51 Python tests. |
| UI and navigation, Persian RTL, theme, accessible controls | PASS — synthetic emulator | 44 emulator tests; 24 actual captures. Physical device and full assistive-technology acceptance unmeasured. |
| Local input/error/cancellation and preview | PASS — synthetic | Existing explicit source selection and decoder tests; preview/decoder before model activation, with the current owner-enabled user-installed path. |
| Manual local review and persistence | PASS — synthetic | Existing integrity, migration and invalid-state regression coverage. Actual process death and phone persistence unmeasured. |
| Existing local selected output | PASS — synthetic | Existing selected-only safeguards and destination cancel/error tests. Actual phone document providers unmeasured. |
| Model/data gate | ENABLED (owner risk acceptance) | `MODEL_RIGHTS_REVIEWED=true` (LocalModel.kt:26); weights user-installed, SHA-256 pinned, all guards intact; upstream publisher license NOT asserted. |
| Actual plate recognition and inference | NOT MEASURED | No real model/dataset/phone results. Decoder metrics are separate. |
| Runtime network collection, GPS, external sending, automatic enforcement | OUT OF V1 | Not part of the frozen scope. |
| Release/on-phone acceptance | NOT MEASURED | [Controlled checklist](PHONE_TEST.md) remains open. |

The current merge `74da8da087225e3f0b97459ab9e261c1d113e8a0` is tree-identical to the tested combined source; the later exact host-only build does not imply its artifact passed emulator validation. [Integration record](COMBINED_UI_INTEGRATION.md), [next actions](NEXT_ACTION.md), [owner risk decision](LICENSE_DECISION.md).
