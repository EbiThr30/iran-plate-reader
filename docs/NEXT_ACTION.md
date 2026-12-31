# NEXT_ACTION — frozen V1

See [current engineering status](CURRENT_ENGINEERING_STATUS.md) for the exact source, APK, tests and limitations. The combined engineering source `4be31339e68895a9d26b02e9431b0a1d2808dd81` passed all four CI jobs; merge `74da8da087225e3f0b97459ab9e261c1d113e8a0` has the same tree, with separate host-only checks. Code promotion to main is COMPLETE: [PR #3](https://github.com/EbiThr30/iran-plate-reader/pull/3) merged at `1b2be71188eebddfacacb3caca9169879c4e9f88`; documentation-only [PR #4](https://github.com/EbiThr30/iran-plate-reader/pull/4) merged at `ddd6442b9e4465d718b2d6af1d5d2649a44e3edd`. Both main host CI runs passed (272 unit tests, 51 Python, emulator skipped). The later PR #15 exact tested engineering artifact below supersedes the older test APK; the reconciled revision requires its own CI.

## Remaining gates

1. Use the [emulator-verified debug artifact](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52841204760/artifacts/18278872567) for controlled synthetic [phone acceptance](PHONE_TEST.md). Record actual device, user-visible errors, manual state and OS behavior. No model execution or real identifier footage.
2. Owner risk acceptance: SIGNED (docs/LICENSE_DECISION.md, personal only, documentary); rights NOT VERIFIED; model/data path owner-authorized with guards intact (SHA-256 + blank-frame probe, no bundled weights). Real plate accuracy: NOT MEASURED.
3. Reconcile and verify PR #15 on current main through normal review and full CI including Emulator; no separate PR #14 merge.
4. Actual recognition accuracy, inference latency, physical-phone RAM, device/document-provider behavior and actual process-death recovery remain NOT MEASURED. A release claim requires separate acceptance evidence.

## Deferred / out of scope

Network cameras, live GPS collection, background collection, automatic enforcement, server sending, tracking or model activation without approval. Historical branch work was reconciled and archived; do not replay old ledgers or merge obsolete trees. See [integration](COMBINED_UI_INTEGRATION.md).
