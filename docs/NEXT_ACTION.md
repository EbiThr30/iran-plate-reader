# NEXT_ACTION — frozen V1

See [current engineering status](CURRENT_ENGINEERING_STATUS.md) for the exact source, APK, tests and limitations. The combined engineering source `4be31339e68895a9d26b02e9431b0a1d2808dd81` passed all four CI jobs; merge `74da8da087225e3f0b97459ab9e261c1d113e8a0` has the same tree, with separate host-only checks. [PR #3](https://github.com/EbiThr30/iran-plate-reader/pull/3) tracks code-only promotion.

## Remaining gates

1. Complete the code-only promotion check and verify merged source identity; preserve privacy and fail-closed behavior.
2. Use the [emulator-verified debug artifact](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18243164303) for controlled synthetic [phone acceptance](PHONE_TEST.md). Record actual device, user-visible errors, manual state and OS behavior. No model execution or real identifier footage.
3. Model/data [license decision](LICENSE_DECISION.md) remains PENDING. No approval implied by code, tests or successful gate report.
4. Actual recognition accuracy, inference latency, physical-phone RAM, device/document-provider behavior and actual process-death recovery remain NOT MEASURED. A release claim requires separate acceptance evidence.

## Deferred / out of scope

Network cameras, live GPS collection, background collection, automatic enforcement, server sending, tracking or model activation without approval. Historical branch work was reconciled and archived; do not replay old ledgers or merge obsolete trees. See [integration](COMBINED_UI_INTEGRATION.md).
