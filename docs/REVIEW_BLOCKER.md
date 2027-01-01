# Independent review and main protection

**NO-GO — 2027-01-01.** No independent human approval is documented for
the integration changes after #27 and #28. No eligible reviewer has been
identified for this handoff. Branch protection has not been verified.

## Evidence needed before merge

- A person who did not author the changes must review the full diff against
  current main, including tests, Android changes, workflows and documentation.
  A second account controlled by the author or an automated review cannot qualify.
- Check both Platrix entries in tools/check_android_model.py. Test missing,
  duplicated and wrong-digest assets. Compare NOTICE with upstream evidence
  and keep unresolved weight and dataset rights explicit.
- Exercise tools/build_platrix.py in the authorized owner environment. Confirm
  that verification.txt accompanies a successful APK and identifies the revision,
  time, signer and model checks. Confirm failures cannot publish a verified output.
  Record the result without committing private artifacts.
- Submit a formal GitHub review (Approve or Request changes). After approval,
  record `Reviewed-by: <username> — <date>` with the reviewed SHA and review URL.
  Recheck after changes. A comment alone cannot clear this blocker.

## Administrator verification

Confirm the effective main rule requires a PR, at least one approval, stale
approval dismissal, strict synchronization with main and passing checks.
Check administrator bypass settings explicitly. Preserve stronger existing rules.
Verify these job names against live PR checks before requiring them.

- `build-test-lint`
- `dataset-tests`
- `local-agent-tests`
- `Verify SHA pin, installation policy and weight-free source`
- `Validate Android runtime test wiring (no inference)`

Check `synthetic-emulator` separately for this integration PR because its
trigger is conditional. Record the effective rule and CI evidence alongside
the review. Clearing these gates does not resolve licensing or device validation.
