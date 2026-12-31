# Master-orchestrator progress

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This progress log preserves pre-activation
> history. See `LICENSE_DECISION.md`, `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

## Baseline verification — 2026-12-28

- `cloud/complete` is synchronized with `origin/cloud/complete` and `origin/main` at `8cd0f54`.
- Pure Kotlin module tests pass for model, common, OCR, fusion, pipeline, media, export and review.
- `:core:database:testDebugUnitTest` and debug/test APK assembly pass; `:app:lintDebug` passes.
- Python benchmark and dataset suites pass: 9 and 19 tests respectively.
- `:app:testDebugUnitTest` passes fully; the `EvidenceStoreTest.oversizedAndCancelledWritesLeaveNoEvidenceFiles` failure was fixed in commit `e25e343` by preserving the bounded-stream `IOException` in `BoundedOutputStream` and ensuring coroutine cancellation takes precedence over late encoder errors.
- GitHub Actions `build-test-lint` was failing at Android SDK setup; the `sdkmanager` package arguments in `.github/workflows/android.yml` were corrected in commit `3000958` (`platforms;android-37` and `build-tools;36.0.0` — the previous slash form is not valid sdkmanager syntax). Verification pending on the next CI run.
- `docs/claude/01.md` through `10.md` phase guides now exist (created 2026-12-28, commit `35e2293`) and encode the requested page-by-page order; phases 04+ were gated before owner activation.
- No pretrained model weights are present; P4 had not been activated and recognition accuracy is not measured.

## Assessment update — 2026-12-20

The project is a partial demo/foundation, not a real recognition app. The latest
request restores camera and manual batch review to the v1 scope; later historical
notes about parking them are superseded. Model
weights and authorized evaluation data are absent, and P4 had not been activated. See [../PROJECT_STATUS.md](../PROJECT_STATUS.md) for the current
assessment and [../TEST_REPORT.md](../TEST_REPORT.md) for conflicting saved
emulator evidence. No tests or builds were rerun for this assessment.

## W0 — in progress

- Baseline: main at `9591699`, 14 commits ahead of `origin/main`.
- Eleven untracked audit screenshots were present before work started. They are
  preserved. A separate `b0-fixes` worktree advanced independently; the user
  authorized proceeding without modifying it.
- Commit `e95ab35` removed 22 tracked `bin` duplicates and 27 tracked
  audit/current/diff outputs. All 22 duplicates matched their Kotlin source
  counterparts byte-for-byte, and all 49 working files were retained. Ignore
  rules prevent these generated files from being restaged.
- `results_empty.png` was inspected and shows the import screen, not empty
  results. `emulator_wave0_app_dashboard.png` shows the Android splash screen.
  Neither image was changed; the screenshot assertions and baseline need repair.
- JDK 17.0.21.1, the API 37.1 platform and AVD `Pixel_7_API_36` exist. `adb
  devices -l` showed no connected device. The previously absent
  `scripts/env.ps1` now configures only the caller's process.
- B0 proof requires a device: the identified regression
  tests exercise Android instrumentation, not JVM tests. The offline
  `testDebugUnitTest lint assembleDebug` baseline succeeded (107 tasks; 40
  executed, 67 up-to-date), but did not execute all pure Kotlin test tasks.
  A subsequent forced run executed 77 JVM tests with no failures or skips;
  see `TEST_REPORT.md` for exact commands and limitations.

## W1 — static audits integrated

- `docs/audit/A-SPEC.md`, `A-UX.md`, `A-DEPS.md` and `A-TESTS.md` are
  independent static inventories, not device-test or license-clearance claims.
- After each audit merge, the integrator ran the configured JVM, lint and debug
  assembly tasks offline; all four commands succeeded with 2 tasks executed
  and 117 up-to-date. The forced baseline run above is the fresh JVM execution.
- The current master request selects v1.1 and parks later-scope camera, Model
  Manager, violation, batch and extra ZIP features. Their implementation remains;
  default UI navigation now parks several controls, while other entry points
  and persistence still need verification.
- `docs/TRACEABILITY.md` and `docs/MASTER_PLAN.md` remain preliminary and must
  be refined as work is verified; the app is not a complete demo.

## W2/W3 — in progress

- Emulator lock and health check were integrated after an independent review.
  Their 15 focused tests passed when rerun by the integrator. A locked health
  check returned `no-device` (exit 1). A hung ADB command has no timeout;
  instrumentation retry and the stability acceptance test are not implemented.
- Domain foundation was merged at `af6b5d5` after 22 independent model tests
  passed. It rejects mixed tracks and timebases in fake fusion; review remains
  conservative. The post-merge JVM, lint and debug assembly command succeeded.
- The UI-system foundation was merged at `aed56a2`; its four focused tests
  passed independently, followed by a successful full configured regression.
  Tokens and a visible demo banner were subsequently wired into the app; default
  navigation now parks camera, Model Manager and sample violation batch controls.
  One targeted Robolectric navigation test passed, and the Android test APK
  compiled; device execution and screenshot inspection are still outstanding.
- A draft configurable parser was merged at `c031927`, after independent review
  and 15 independently rerun tests passed. It never substitutes an alternative
  for the raw primary reading, marks disagreement and always requires review.
  Motorcycle and other grammars require explicit configuration; the default
  passenger grammar is not authoritative.
- Temporal fusion was merged at `919f62c` after independent review and 13
  independently rerun tests passed. It is not wired to the app; its confidence
  value is an uncalibrated heuristic and it does not approve or persist results.
  Database changes are isolated, and no synthetic workflow is integrated.
- The existing AVD had ownership locks and was not altered. An isolated
  task-owned Pixel 7 emulator was created and boot completion was reported on
  `emulator-5580`; boot completion alone does not establish test acceptance.
  The outcome of the attempted B0 proof is not established by this note.

## Next

Complete W0's device-only regression proof when the emulator can safely be used,
then verify and integrate the foundations. Implement the demo workflow and
screen states before claiming completion. Real model integration was gated before owner activation; accuracy remains NOT MEASURED.
