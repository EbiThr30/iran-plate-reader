# LPI — engineering factory plan (bounded V1)
Updated: 2026-12-31 (Asia/Tehran). Status below is evidence-based, not a production or model acceptance claim.

## 0. Baseline / integration
- Verified remote main: `849af969f6c66008f594411b79144cd635fbfb11`. No direct main writes, force-pushes or historical re-merges in this lane.
- Reuse the independent integration branch `dot/phone-accessibility-polish-20261231` (PR #15) rather than create a redundant branch: it descends from exact PR #14 `791264c2633377e141d9e4f68397b4dc93f944d0` and that main. PR #13 is a separate documentation task; do not overwrite it. PR #14 remains separately reviewable but is already an ancestor of #15.
- Sources reviewed: README, CURRENT_ENGINEERING_STATUS, NEXT_ACTION, FEATURE_AUDIT, TODO, PHONE_TEST, LICENSE_DECISION, MODEL_GATE_DECISION and SCOPE_REGISTER; no root AGENTS.md returned. Historic Linux UI and phone-test feedback are references only, not a mandate to add surveillance capability.
- Phone feedback: user demonstrated a dashboard with zero local records, a video preview/finished decode, and the quick-review date filter. No operational recognition was performed; zero is consistent with the blocked gate. Phone APK revision/OS and full acceptance remain unverified. No identifiers or private footage used for tests or committed.

## 1. Scope and numbered gap ledger
PASS here means only the evidence/criterion noted; neither model accuracy nor device acceptance is inferred from host or synthetic runs.

| ID / severity | Requirement / finding | Owner / exclusive files | Acceptance evidence | Status |
|---|---|---|---|---|
| A1 / P1 | Distinguish frame preview and stored-record counts; truthful empty/blocked status | UI lead: MainActivity.kt | PR14 exact run 52836789933; UI assertions and 24 screenshots | PASS |
| A2 / P1 | Remove date filter from quick review only; preserve Reports/History and explicit existing safeguards | UI lead: RoomBatchScreen.kt, navigation | PR14 instrumentation confirms no quick-review date panel and report-date validation | PASS |
| A3 / P2 | Consistent review label, headings, settled-state TalkBack semantics; no announcing per-frame updates | UI lead: MainActivity.kt; test owner: OperationalScreensAuditTest.kt | PR15 exact run 52839390199, heading/live-region assertions | PASS (synthetic) |
| B1 / P1 | Clear source-relative timestamp, pause/replay and preview-only completion; no real-world location inference | Workflow lead: MainActivity.kt, LiveCameraPreview.kt | PR15 copy changes, actual abstract decode-only UI test | PASS (synthetic) |
| B2 / P1 | Local media lifecycle, permissions, cancellation, preview stop, invalid input and checkpoint behavior; maintain privacy | Workflow/QA: existing media tests | Existing suites green. Actual test handset lifecycle/interruption and full A–J | PARTIAL |
| C1 / P0 | Current exact source build, schema, lint, unit, Python and 2 PowerShell checks; actual Emulator, screenshot captures, APK hash | QA lead: existing CI only; integration owner handles workflows | PR15 exact run 52839390199; 273 JVM, 58 Python, 45 instrumentation, 24 screenshots, all four jobs passed | PASS for tested code revision |
| C2 / P1 | Verify 10-minute decode-only, process-death, peak device RAM, compact/large font, Android 10 and modern handset | Device QA: PHONE_TEST.md A–J | Owner reported basic S21 decode/preview only; exact version, OS, full lifecycle/RAM and Android 10 device acceptance not measured | NOT MEASURED |
| D1 / P0 | Preserve license/activation gate, no new identifiers/collection/permissions, no model files | Governance reviewer, read-only | Gate run 52839390038 reports BLOCKED, model execution SKIPPED; manifest and model path unchanged | BLOCKED for model, engineering gate retained |
| E1 / P0 | Final exact SHA APK and screenshot links, independent diff review, draft PR, no direct merge | Integration owner | Verified APK below; after this doc-only commit recheck CI for current head | PARTIAL (final head CI pending) |

## 2. Worktree/ownership and coordination
- UI reviewer: accessible labels, RTL presentation, empty/error states; no shared file writes.
- Workflow reviewer: media lifecycle/status and abstract test plan; no shared file writes.
- CI/release reviewer: job/log/artifact verification, independent diff check; read-only.
- Integration owner alone reconciles `MainActivity.kt`, `LiveCameraPreview.kt`, `RoomBatchScreen.kt`, `DemoNavigationTest.kt`, `OperationalScreensAuditTest.kt` and `.github/workflows/android.yml`; use scoped commits and exact ref checks.
- No parallel duplicate builds or fabricated agent claims. Three focused reviewers were run; avoid unneeded dozens of agents. No direct main writes; draft PR until exact-SHA checks pass. No automatic merge.

## 3. Verified checkpoints
- PR14 head `791264c2633377e141d9e4f68397b4dc93f944d0`: [run 52836789933](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52836789933), 273 unit (0 skip/fail/error), 58 Python, 44 Emulator, 24 screenshots. [APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52836789933/artifacts/18276452674), raw SHA-256 `eb9ef385efae1a3a5838a6d2ee6cec0f500ab9ecdaa6c03b03e64ce207564f23`.
- PR15 code head `90074c74a88a98199bd67c6de384ea9ff5a03e55`: [run 52839390199](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52839390199), all 4 jobs green; host log 273 unit (0 skip/fail/error); Python 20+32+6; actual Emulator log OK (45 tests), 24 screenshots. [Emulator-tested APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52839390199/artifacts/18278441766), raw SHA-256 `658dc2f11ad9e52f299b837c82567035017ea86692c24739bf00a09099346063` matches host/emulator logs; [screenshots](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52839390199/artifacts/18278540430). Artifact byte download and visual review are distinct from CI counts; neither physical device nor model acceptance follows from this.
- Real model, data provenance/rights, inference, accuracy, actual device RAM remain PENDING or NOT MEASURED. Do not download weights, collect identifiers or change gate.

## 4. NEXT / acceptance
1. Run fresh full CI on documentation commit (no runtime changes). Inspect counts, selected exact artifact and get independent review.
2. Keep draft separate from main; communicate final test results and APK link/hash. Only reviewed normal PR integration on explicit owner direction.
3. On authorized test-only S21, follow [PHONE_TEST.md](PHONE_TEST.md) A–J with blank/abstract clips. Verify package signature before installation; do not uninstall or replace a production installation or its data. Record OS, APK hash, elapsed decoder-only time, frame count, lifecycle and RAM method. No new identity processing.
4. Model/data rights stay PENDING; do not bypass the block. The prior Linux surveillance capabilities (automatic identity capture/matching, location collection, tracking, live records, automated enforcement, network cameras, expanded bulk/export/transmission) are not engineering V1 tasks. No fabricated reads or test fixtures in release inference.

## 5. Observed later maintainer handoff (2026-12-31)

PR #15 was integrated and PR #16 removed only the 22 tracked gitlinks. Exact main `21436426c7e5d3e34cca7021b0e060a3e9d55e31` passed [CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258) with 273 JVM, 58 Python, 45 actual emulator tests and 24 captures. The prior branch-specific checkpoints above are historical, not pending merges. See [current status](CURRENT_ENGINEERING_STATUS.md) and [phone acceptance](PHONE_TEST.md). Owner risk acceptance SIGNED does not establish upstream rights; inference remains BLOCKED and full phone acceptance remains NOT MEASURED. No operational activation.
