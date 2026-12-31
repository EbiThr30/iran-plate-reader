# Post-merge acceptance review — 2026-12-30

> **Historical acceptance record.** Current status (2026-12-31): owner risk
> acceptance is SIGNED for personal, non-commercial use; the app is
> owner-enabled with a user-installed, SHA-pinned model and no bundled weights.
> Real accuracy, latency and RAM are NOT MEASURED. See `LICENSE_DECISION.md`
> and `CURRENT_ENGINEERING_STATUS.md`.

## Baseline and scope authority

Remote main was checked at `1f5185668558a78b22199902df0e62e2dcf8d1e2`. This revision differs from the fully tested application source `4be31339e68895a9d26b02e9431b0a1d2808dd81` in six Markdown files only. [Current engineering status](CURRENT_ENGINEERING_STATUS.md) supersedes the dated aspirational scope register for current acceptance. The old [scope register](SCOPE_REGISTER.md) is historical, not implementation authority. Current engineering scope remains offline, explicit local input/preview, manual local review, and existing selected-only output safeguards. Deferred operations are not enabled or evaluated by this review.

## Independently checked evidence

| Work item | Result |
|---|---|
| A — rights and governance | Pre-activation record: PENDING/blocked; published license labels do not establish rights to the underlying weights and training data. CI reported BLOCKED and skipped actual validation/execution. No models or identifying media acquired. Owner risk acceptance now covers personal, non-commercial use; upstream rights NOT VERIFIED. |
| B — active UI | Prior actual emulator log rechecked: 44 tests passed. All 24 screenshot hashes, dimensions and archive CRC rechecked. Existing responsive navigation host tests cover 320dp at 2x and normal scale; full device accessibility and actual document-provider behavior remain unmeasured. Active local format choices are CSV/XLSX/ZIP; no standalone JSON control. No independently reproduced safe presentation regression identified; no runtime patch made. |
| C — QA / artifact | [Combined CI](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558) all four jobs succeeded (272 unit, 51 Python, 44 emulator). Later main host builds succeeded, emulator skipped. Exact prior tested debug ZIP downloaded and verified, not rebuilt. Five focused Python privacy/path-safety and non-overwrite unit tests were newly executed on exact current main in an isolated worktree: all PASS, 0.012s, exit 0. No model evaluation performed. |

[Emulator-verified artifact](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558/artifacts/18243164303), ZIP 46,192,631 bytes, SHA-256 `475c84ad3de9bb444d2763da3c8fed7bf3f936a7ff0fe65110c1bdc4031e648a`; archive CRC passed. Raw `app-debug.apk` 122,756,721 bytes, SHA-256 `651b2b4b62e657859a96b179904824513eeb2604090a741ca02e037c372cba10`, source `4be31339e68895a9d26b02e9431b0a1d2808dd81`. Inner APK archive CRC also passed (564 entries); no embedded model weights found. It is the emulator-tested binary, not a later host rebuild. A fresh apksigner check was unavailable with the missing SDK.

## Remaining decisions and acceptance

- Model governance: the owner risk acceptance is SIGNED for personal,
  non-commercial use; independent weight/version/license, underlying
  rights/provenance, authorized test-data scope and separate reviewed controlled
  validation authorization remain outstanding. See [license
  decision](LICENSE_DECISION.md). No public/commercial clearance.
- Fresh Android build/emulator at current main: NOT RUN in this phase; installed cloud JDK is 21, required JDK is 17, Android SDK/adb/emulator/KVM unavailable. GitHub workflow dispatch requires authenticated access; no dispatch performed. Prior exact CI evidence is not a new run.
- Samsung S21 or other authorized physical device: NOT MEASURED. Follow the existing [phone checklist](PHONE_TEST.md) on a disposable offline device with a nonidentifying synthetic input only. Actual process death, device RAM, document provider, and physical device UX are not claimed.
- Real inference accuracy/latency: NOT MEASURED; current app is owner-enabled with a user-installed, SHA-pinned model and no bundled weights. Prior emulator blank-video decoder timings are not inference.
- No remote push/merge or release readiness claim. Changes for this review are documentation only; owner approval required before publishing.
