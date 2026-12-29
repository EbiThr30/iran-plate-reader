# Local validation handoff (fill with actual facts)

## Git
- repository / isolated clone:
- branch:
- base: 136895fe5f13e5de69fa54353a77043d0c7b8185
- actual HEAD:
- merge-base with candidate:
- commits added (hash + issue + short summary):
- clean index and dirty files (separately, sanitized):
- Kilo unpublished commits included? NO unless separately approved and verified.

## Test matrix
| Requirement | Command | Tested SHA | Exit | Tests/pass/fail/error/skip | Device or host | Evidence / blocker |
|---|---|---|---|---|---|---|
| JDK/SDK/AGP | | | | | | |
| assembleDebug | | | | | | |
| DATA-005 mapper | | | | | | |
| DATA-006 DAO | | | | | | |
| DATA-007 v6 legacy | | | | | | |
| C06 persistent reopen/retry | | | | | | |
| D04 active review and RTL | | | | | | |
| D05 workbook/csv/zip | | | | | | |
| D06 selected/all/confirmed | | | | | | |
| D07 failure/caps | | | | | | |
| lint | | | | | | |
| physical authorized device/model | | | | | | |
| C04/C05 production v7 | NOT AUTHORIZED | | N/A | | | BLOCKED |

Count verified parent tickets uniquely out of 36; not code-completion or OCR-accuracy percentage. Distinguish old reports, actual fresh results, partial and blockers. Do not assert release readiness. Document actual test APK/debug APK paths and digest only if generated; do not include model or APK by default.

## Make the return package OUTSIDE clone
Review all commits and history for secrets/private evidence. Never bundle if content not authorized. From an independently clean candidate validation branch, create a **prerequisite bundle** for new commits (or preserve exact original bundle if no new commits):
```powershell
$base = '136895fe5f13e5de69fa54353a77043d0c7b8185'
$branch = (git branch --show-current).Trim()
# Ensure current branch is the unique validation branch, base is ancestor,
# and output folder is newly created outside all worktrees.
git merge-base --is-ancestor $base HEAD
git bundle create "$out\local-validation.bundle" "refs/heads/$branch" "^$base"
git bundle verify "$out\local-validation.bundle"
git log --format="%H %s" "$base..HEAD"
```
Check every exit code. If no new commits, do not create an empty bundle: report unchanged candidate HEAD and return test evidence. For changed commits, verify recovery in a disposable clone that already contains candidate base: bundle verify, fetch exact validation ref, compare recovered SHA with promised HEAD. Include required base/candidate bundle (or name exact offered original package), commit list, sanitized logs/XML, completed vs partial and genuine blockers. Save LPI-Local-Validation-Handoff.zip outside original Git worktrees. Provide exact Windows path and SHA256. Uncommitted changes are never included in the bundle; report separately. No push or merge.
