# Agent and integration protocol

The current demo work uses SPEC v1.1 and the master-orchestrator request.
Real recognition is enabled for the owner's personal, non-commercial devices under signed risk acceptance, but accuracy is NOT MEASURED; synthetic output must be visibly labelled and never presented as real accuracy.

## Ownership

- The integrator alone changes or merges main. Each agent uses a separate
  worktree and branch with explicitly assigned paths; all other paths are
  read-only. Existing unrelated worktrees and files are not removed.
- Build files, the version catalog, manifest, navigation, MainActivity and
  dependency wiring are integrator-owned. Agents request changes instead of
  editing them. Feature strings belong in a feature-specific resource file.
- Each agent reports its branch, changed files, commands and results, acceptance
  evidence, unresolved risks and any shared-file requests. The integrator
  verifies the diff and reruns the relevant checks before integrating.
- Never push, rewrite history, reset shared work, amend published commits, or
  delete files that were not created for the current task. Stage explicit paths.

## Shared resources and stop

- At most two Gradle processes may run concurrently.
- Before using an emulator, acquire exclusive ownership through
  `tools/emulator/.emu-lock`; release only the lock acquired by the caller.
  The lock protocol and health-check scripts still need implementation.
- If `STOP` exists in the repository root, finish the current atomic step,
  leave no half-completed commit, update `PROGRESS.md`, and stop.
- Existing audit images were present before this session and are preserved.
  The user authorized proceeding despite those images and an independently
  changed `b0-fixes` worktree. Do not edit that worktree or treat this as
  permission to overwrite future unexpected changes in main.

## Verification and privacy

Use the installed JDK and Android SDK via process-scoped environment variables;
never modify machine or user environment variables. Prefer offline Gradle runs.
Record exact commands, test counts, failures, retries and device availability.
Do not count APK compilation as an executed device test or report fake recognition
as real. Never log plates, images or private URIs.
