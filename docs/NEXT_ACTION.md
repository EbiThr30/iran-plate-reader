# NEXT_ACTION — owner-enabled personal V1

> See [current release status](../README.md#release-status-after-prs-27-and-28-main-b1d1efa) and [Platrix](BUNDLED_PLATRIX.md). Historical results apply only to the revisions tested. Single-file private instructions are legacy only.

Start with [current engineering status](CURRENT_ENGINEERING_STATUS.md) and [Field readiness](FIELD_READINESS.md). The exact verified integration baseline is `3ca6947f54bed05e79034106308251fafe0d74d1` (356 JVM, 63 synthetic app/JNI, 14 database instrumented tests; 24 screenshot captures). New code needs its own fresh CI; historical PR #15 and Kilo snapshots do not verify it.

## Remaining gates

1. Merge no obsolete bundle or branch. Finish the current integration changes; run fresh Android build/test/lint/schema, model contract, synthetic emulator and migration/screenshot checks on their exact SHA. Check the actual installed APK hash, not a different prior binary. No public release or production claim from CI.
2. Controlled owner-device acceptance: use the current verified weight-free APK and the owner's existing SHA-256-pinned local model `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd` (or explicit private-local build under its existing constraints). Test Samsung S21 and a second authorized physical Android device, without deleting existing app data or bypassing signature checks. Follow [PHONE_TEST.md](PHONE_TEST.md) and the [field checklist](FIELD_READINESS.md). Record actual runtime state, UI readability, camera lifecycle, pause/resume/cancel, process-death recovery, evidence retention, review and CSV/XLSX/ZIP output.
3. Label and independently evaluate a permissioned local set before claiming OCR quality. The real model has passed host Java 1.32/1.22 CPU and Python compatibility probes, and a single source-video comparison is informative but unlabelled. Measure detection recall, exact plate accuracy, CER, false positives, missed/duplicate groups and ID switches with fixed definitions, and report Android decode throughput separately from actual inference latency, application PSS, battery/thermal behavior. No invented performance or accuracy pass threshold.
4. Model/data rights: the [signed owner risk acceptance](LICENSE_DECISION.md) permits personal, non-commercial execution on the owner's own devices; upstream publisher/data rights remain NOT VERIFIED. Release inference for that restricted personal scope remains enabled, not public distribution or commercial/operational clearance. Ordinary builds and CI remain weight-free.

## Deferred / out of scope

Network/multi-camera sources, live GPS/background collection, independent whole-vehicle identity tracking, automatic enforcement and external sending. Current conservative plate-region association is not a verified vehicle tracker. Physical-device field accuracy, true process-death recovery, Android real-model latency/PSS/thermal behavior and production readiness remain unproven.
