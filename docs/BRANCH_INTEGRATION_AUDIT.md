# All-branch integration audit — 2026-12-30

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This audit preserves the pre-activation
> branch-divergence record. See `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

Audited repository EbiThr30/iran-plate-reader. Snapshot comparison point:
`team/android-product@192b96b951233cf66d6564c5901bef9e43d07d35`.
These are Git graph counts, not percentages of work. No branch deletion,
force-push, mass cherry-pick or main update.

| Branch | Audited tip | Product-only / branch-only commits | Decision |
|---|---|---:|---|
| b0-fixes | 5757c9ca603b368affb101d4411f345d2c3cd306 | 110 / 0 | Exact ancestor, already included. |
| claude/complete | 721afe328ec4f6064798299af68abab7e578bd3f | 7 / 0 | Current integration base; product PR targets it. |
| claude/finish | 8076f9d4f9f169703fe576af414a27fb6498f196 | 69 / 0 | Exact ancestor, already included. |
| cloud/complete | d0fcbfdbdfeade3327bdea278039c0b4e879a763 | 110 / 0 | Exact ancestor, already included. |
| codex/plate-integration | 61caf0e2cdcd814ef9d4a6d77ffcc8451d871d08 | 105 / 0 | Exact ancestor; later v8 schema and review/export supersede v6. |
| dot/clear-glass-ui-20261230 | 07626ab766f5417dcdb01246821b95c0dbc328ee | 11 / 7 | Diverged at ead9b47; selectively audit safe presentation/testing. |
| kilo/continuous-dev | f44da252d12a6db8ecea9a8e51b613fc3228435d | 46 / 22 | Diverged at e200205; selective manual audit. |
| lpi/all-in-one-cards | 17828b12a0912b882ae550d9ed747441b779b2b7 | 44 / 0 | Exact ancestor; no cherry-picking. |
| main | ea18ef079f33995ed594468f61a9e6971357deb1 | 34 / 0 | Exact ancestor; protected, unchanged. |
| team/android-product | 192b96b951233cf66d6564c5901bef9e43d07d35 | 0 / 0 | Comparison point, seven verified-by-diff product commits pending CI. |

`git merge-base` and `git rev-list --left-right --count PRODUCT...BRANCH`
were run locally on exact fetched objects. Seven other branches are already
ancestors; merging their older snapshots would undo newer fixes.

## Divergent histories

- Dot: exact CI 52740831387 passed 261 host tests, 41 synthetic device
  tests and produced 20 screenshots. Branch base is older than the pre-activation
  enforced model/license gate, so its earlier LocalModelManager/ModelPicker
  code must not replace the pre-activation pending behavior. Existing current selected
  approved-export notice remains. Keep only reviewed safe accessibility and
  screenshot quality ideas, not extra source/camera/model functionality.
  Adapted the bounded 8-second pre/post app-foreground capture guard, display-only
  bidi isolation of existing time labels, and existing processing option accessibility
  semantics. Test bounds use DpRect edge subtraction as verified in Dot CI; retain
  the pre-activation product branch model block and export restrictions unchanged.
- Kilo: e74a041 frame/crop mapper is superseded by current paired-ID/bbox
  mapping and synthetic tests. Cancellation/read and staged-output safety
  are superseded by bounded private staging/selected export guards. Do not
  copy obsolete experimental pipeline or passage-matching/evaluation changes.
  Adapted only the disk-reopen testing idea: an injected private write failure
  then close/reopen preserves an existing approved synthetic blank pair and row.
  No runtime recognition or collection functionality changes.

## Integration rule

Preserve current product privacy/integrity fixes and offline model availability
policy (superseded for owner personal use by the signed 2026-12-31 risk
acceptance; the model is still user-installed, not bundled).
Keep actual phone/model acceptance NOT MEASURED; all screen/export testing
uses abstract non-identifying fixtures. Any accepted adaptations require
focused commits, host CI and synthetic emulator execution at the exact
revision. No automatic wholesale merging. Main remains untouched; current
product PR #1 remains directed to claude/complete.

The adapted product revision is a new candidate; prior Dot results do not prove
its CI. Run the independent product smoke gate and inspect the new artifacts.

Product CI 52742282650 at 192b96b: app APK compilation succeeded;
unit/device test compilation failed because this pinned Compose DpRect
does not expose width/height. Only 124 unit tests ran; emulator skipped.
The adapted test patch replaces unsupported properties with exact edge
subtraction, preserving every 48dp assertion. New CI required.

Legacy reports PROJECT_STATUS.md, PROGRESS.md, INTEGRATION_SUMMARY.md,
AGENT_HANDOFF.md, TEST_REPORT.md, docs/COMPLETION_STATUS.md and the older
DEVELOPMENT_GUIDE.md contain historical claims. Read present QA evidence and
LICENSE_DECISION instead; those archives are not current acceptance reports.
No old claims are re-published or altered by this audit.
