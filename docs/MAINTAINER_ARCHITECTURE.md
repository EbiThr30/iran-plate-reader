# Maintainer architecture and engineering decisions

**Scope:** this is a maintainability map of the existing, offline, model-blocked Android V1 product at `874e5b2c8af43deab9a6271a8c8d779bf6f0fa42`, not a proposal for new identification, monitoring or collection functions. Kilo is the reviewed archive; avoid reimplementing the validated product in it. See [current branch and test evidence](BRANCH_STATUS_CURRENT.md) and [Kilo handoff](NEXT_ACTION.md).

## 1. System boundaries

```text
User / Android UI (RTL, accessible, adaptive)
     |
     +-- explicit local file selection / foreground preview
     |
     +-- manual review and existing settings
     |           |
     |      local repository (state and integrity)
     |           |
     |      app-private storage
     |
     +-- user-selected local document destination
     |
     +-- explicit unavailable-model status (PENDING)
```

No background collection, telemetry, external sending or model acquisition is part of this architecture. Source selection and permissions are explicit. A blocked capability is shown as blocked; production and debug paths must not turn a placeholder into a reported result.

| Area | Existing responsibility | Ownership and allowed maintenance |
|---|---|---|
| `app`, UI/theme/navigation | Compose screens, Persian RTL, accessible interaction, display state and theme | UI specialists: user-facing state, visual quality, error/empty/disabled states; no inference behavior. |
| App UI repository and lifecycle | Application-scoped local database ownership; review/settings state | Data specialists: safe resource ownership, consistency, cancellation and preservation; no new collection or data categories. |
| `core/database`, `core/model` | Existing local data contract, schema and infrastructure | Schema owner reviews migration and backward compatibility; never silently drop records. |
| `core/export` | Existing user-mediated selected local output | Keep output restricted to user-selected scope and show actual errors; no automatic transmission. |
| Test suites and CI | Host unit, Python synthetic fixtures, emulator and packaging evidence | QA/release owns exact-source results, artifact integrity and truthful skips; every fixture non-identifying. |
| Model/data decision | Explicit unavailable state and PENDING approval record | Separate governance owner; do not enable or install based on source availability. |

## 2. Engineering decisions

| ID | Decision | Why | Verification |
|---|---|---|---|
| ADR-01 | One current product candidate; old branches are archives or reviewed experiments | Avoid duplicate fixes, stale dependencies and conflicting merges. | Exact Git ancestry and [branch report](BRANCH_STATUS_CURRENT.md). |
| ADR-02 | UI never invents a result | Empty, disabled, blocked and error states must be distinct. | Operational screen and theme tests, actual synthetic emulator screenshots. |
| ADR-03 | Local UI database lifetime follows the application owner | A screen navigation event should not close shared resources while suspended work unwinds. Independently acquired test handles remain caller-owned. | Product exact synthetic regression for screen remount and independent handle; integrity tests. |
| ADR-04 | Theme persistence is a narrow preference boundary | Read is non-mutating; settings must not crash the first composition on malformed stored values. | Current product theme test suite. Historical Kilo implementation is not a new verified product; the checked commentary clarifies existing schedule semantics only. |
| ADR-05 | Local data and file errors are explicit | A failed output or cancelled action must not be presented as success or delete unrelated user data. | Synthetic failure, cancellation and reopen tests. Actual provider and process-death behavior remains unmeasured. |
| ADR-06 | Model/data permission is fail-closed | Availability of files or a license tag is not authorization or accurate behavior. | [PENDING decision](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md); separate reviewed decision required. |
| ADR-07 | Release evidence is immutable and scoped | Successful checks on one source tree are not proof of a divergent combined tree. | Exact commit, run URL, test counts, artifact digest and test scope in QA. |

## 3. Code and comments standard

- Keep each screen's render state separate from storage effects. Explain **why** a boundary exists, especially lifetime, authorization, and failure handling.
- Document public module contracts and invalid states. Prefer short KDoc on non-obvious units, constraints and ownership; never restate a line of Kotlin in English.
- Leave code behavior unchanged for documentation-only improvements. If behavior changes, add a focused regression and run applicable checks before calling it verified.
- Keep test fixtures isolated and abstract. Comments distinguish a synthetic pass from real-device acceptance.
- No passwords, tokens, personal data, actual identifiers, private URLs or obsolete model instructions in code comments, fixtures, documentation or logs.
- Avoid blanket business or security guarantees. A limitation is a first-class documented result.

## 4. Worktree and handoff contract

| Branch family | Responsibility |
|---|---|
| Historical ancestors and Kilo | Read-only historical source reference. Current documentation replaces old progress claims; no wholesale merge. |
| `team/android-product` | Current tested offline product. Product UI, local data reliability, release evidence. |
| Independent UI worktree | Separately verified presentation changes; coordinate shared files and validate the combined source after owner-approved integration. |
| `claude/complete` | Integration base of PR #1, not an independently promoted production release. |
| `main` | Owner-controlled integration target only after combined tests. |

For every handoff: state immutable base/source SHA, changed modules, test commands/results in the team's existing workflow, actual blockers and ownership. The receiving team must verify the new head before reporting success. No force-push or surprise branch switch. Preserve historical records but do not use them as active instructions.

## 5. Acceptance evidence

The exact product [CI 52745623621](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52745623621) passed 266 unit, 43 emulator and 51 Python tests with build/schema/Lint. The independent UI [CI 52750857059](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52750857059) passed 267 unit, 42 emulator and 51 Python tests. Both refer to their individual trees; no new combined result is implied. All current acceptance is synthetic or UI engineering evidence.

Do not mark physical-phone accuracy, inference, real-data rights or actual process-death recognition recovery as completed. [Phone test checklist](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/PHONE_TEST.md), [model/data gate](https://github.com/EbiThr30/iran-plate-reader/blob/874e5b2c8af43deab9a6271a8c8d779bf6f0fa42/docs/LICENSE_DECISION.md) and [all-branch closeout](BRANCH_STATUS_CURRENT.md) govern outstanding work.
