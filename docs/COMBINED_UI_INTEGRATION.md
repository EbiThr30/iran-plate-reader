# Combined UI integration — candidate, not release

- Merged product base: `c3fd1c188d6e0afef296eeee387c2a33bacf4a2e` (PR #1, exact tested product `874e5b2c8af43deab9a6271a8c8d779bf6f0fa42`).
- UI source: `14d0001c448ed36b4f25fbed39344517b8dba1ee` (separately green 52750857059).
- Dry-run identified 8 conflicts. No wholesale merge of source trees or historical Kilo branches.

## Selective adaptation

- Use the existing Persian font across Material 3 roles and keep size and line-height scaling.
- Add accessible, truthful model-status presentation, without modifying the model policy, model picker, or model artifact handling.
- Present existing local-file selection error/cancellation and metadata-read cancellation; keep the existing ViewModel, permissions, source lifetime and model status preview behavior.
- Correct the existing local output destination picker feedback on cancel or launch failure; retain all product selected-state revalidation, existing privacy/integrity limits, staging and failure handling, no additional output capability.
- Add display-only responsiveness and status tests, a synthetic destination-cancel test which writes no documents, and four light-theme captures on top of the existing twenty dark/other real emulator captures. Keep every existing product database ownership, manual review, model gate and screenshot foreground assertion.

## Conflicts disposition

Retain the product baseline for database lifetime, aggregate count consistency, review and settings behavior, review labels, camera lifecycle, local lock and model gate. Adapt only the focused UI differences above; overlapping presentation changes and unnecessary refactors remain on the isolated UI source branch. Kilo remains an archival reviewed source, not a merge input. No app permissions, recognition logic, camera processing, background collection, tracking, model execution or external sending changed. The owner risk acceptance is SIGNED for personal, non-commercial use; accuracy is NOT MEASURED.

## Acceptance required

Run the exact combined candidate host build, schema, Lint, existing tests and synthetic emulator smoke with all 24 actual screenshots. The two independent green source runs do not certify this combined tree. Record the run URL, counts, artifacts, SHA and any skipped or failed checks in the integration PR. No main change before combined validation. Physical phone and real model acceptance NOT MEASURED.

## Verified outcome

Exact combined candidate `4be31339` passed [CI 52756884558](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52756884558): 272 unit, 44 emulator and 51 Python tests, 24 actual screenshot files, build/schema/Lint. PR #2 merged at `74da8da` with identical Git tree. The later exact merge host check passed and emulator was skipped. See [current engineering status](CURRENT_ENGINEERING_STATUS.md) for exact artifact provenance and limitations. Physical phone and model execution remain NOT MEASURED.
