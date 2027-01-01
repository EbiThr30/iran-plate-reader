# Agent handoff

## Resume on integration/ET-final-completion

**Engineering candidate. Final release blocked.** Continue on this branch. Before editing, fetch origin, inspect status and compare HEAD with origin/main. Check [PR 30](https://github.com/EbiThr30/iran-plate-reader/pull/30) for the current HEAD, human approval and matching CI. Follow [the merge gates](docs/REVIEW_BLOCKER.md). Historical results below apply to earlier commits.

1. The custodian must [freeze approved vehicle-disjoint footage](data-collection/PELAK_DATA.md). Keep the test partition and lock under independent control.
2. Run the [two-stage baseline before training](tools/plate_ml/README.md). Select only on validation. No trained replacement is installed.
3. Collect [per-track counts and exposure](docs/MOVING_CAPTURE.md) without changing thresholds. Run [S21 acceptance](docs/S21_ACCEPTANCE_FA.md) and [score original proposals](benchmark/README.md#frozen-android-passage-scoring) with the fixed APK. Keep manual review on every card.
4. Missing field data, device evidence, rights or independent approval keep the release blocked. A private integration build is for testing only.

### Selected offline pair

Use [Dibachain/Platrix at the pinned revision](https://huggingface.co/Dibachain/Platrix/tree/7684c9c53e82d6a4a97e96798b8262d9b713ab37). Both files are at the upstream root. Match the bytes and SHA-256 in [NOTICE](NOTICE) and [the build guide](docs/BUNDLED_PLATRIX.md) before use.

| Stage | File | ORT 1.22.0 host blank output |
|---|---|---|
| Detection | `plate_yolo_fallback.onnx` | [1,5,8400] |
| Full plate OCR | `ocr_crnn.onnx` | [1,31,33] |

The detector is the primary bundled choice despite its filename. It produced nonempty detections on 8/8 synthetic scenes versus 5/8 for plate_yolo.onnx. The reader matches the bundled decoder. Both real files passed digest checks and host probes on JDK 17 and 21. These probes cannot establish recognition accuracy. Keep weights, private APKs and field records outside this public repository. The legacy owner's decision does not clear Platrix. Dataset and redistribution rights remain unresolved.

### Verified baseline and next work

[Android CI #279](https://github.com/EbiThr30/iran-plate-reader/actions/runs/53155760623) passed with 415 JVM tests and 73 + 14 synthetic emulator tests. Both APKs were weight-free. Local Python suites passed 47 + 20 + 38 tests. The [real-weight host smoke](docs/BUNDLED_PLATRIX.md#optional-host-test-with-real-weights-and-synthetic-cards) at 29512fe persisted eight pending proposals in the right fields, but only four matched the single synthetic label. Keep manual review and collect independent evidence before tuning. Recheck with:

```sh
python3 tools/check_android_model.py
for suite in tools data-collection/tests benchmark/tests; do
    python3 -m unittest discover -s "$suite" || exit 1
done
```

1. Run `python3 tools/check_repository_hygiene.py --staged` before committing. On the owner's computer follow [the private build guide](docs/BUNDLED_PLATRIX.md). Hosted packaging stopped at CODEX_CI. Preserve that guard. Retain the private verification receipt, signer and APK hash locally. No verified private APK exists in this handoff.
2. Follow [the Persian S21 checklist](docs/S21_ACCEPTANCE_FA.md). ADB saw no device. Confirm both stages without legacy fallback, measure exposure, latency and PSS, then verify Excel/ZIP recovery after process death.
3. Collect the independent labeled holdout and run both benchmark commands in the guide. Day and night each have zero measured samples. No error-rate claim is supported.
4. Keep versionCode 1 until the issuance inventory is available. Record subsequent evidence by revision and keep unresolved rights visible before any release decision.

## Historical notes

## Previous handoff — 2026-12-20

Read [PROJECT_STATUS.md](PROJECT_STATUS.md), [docs/PROGRESS.md](docs/PROGRESS.md),
[docs/TRACEABILITY.md](docs/TRACEABILITY.md), [docs/SCOPE_REGISTER.md](docs/SCOPE_REGISTER.md)
and [TEST_REPORT.md](TEST_REPORT.md) first. The historical handoffs below are
not the current status where they conflict with these documents.

The app remains a mock/foundation prototype: no real model weights or
permissioned evaluation dataset are present, P4 remains NO-GO, and recognition,
persistent review/evidence and real UI export are not connected. Draft OCR
parsing, fusion, Room/review and tabular/ZIP writers are foundations, not
completed product workflows. The latest user request requires camera and video
sources and manual violation/batch review for v1; see the scope register.

The saved emulator XML and historical 15/21 result conflict and cannot be
attributed confidently to the current revision. Rerun device tests rather than
claiming success or failure for the current build. No tests were run in the
2026-12-20 documentation audit. Next steps and blockers are in
[PROJECT_STATUS.md](PROJECT_STATUS.md).

## Historical handoffs

## PROJECT HANDOFF
- **Project Name:** Iranian Plate Reader (Android)
- **Current Version:** 0.1.0 (P1 demo in progress; debug APK built)
- **Current Status:** The A–E foundation wave passed build, lint, JVM and Python checks. UI and Room migration instrumented tests compile but need a device. The next wave has not been started, as requested; see [ROADMAP.md](ROADMAP.md).
- **Architecture:** Kotlin/Compose app with configured `core:model`, `core:common`, `core:database`, `core:media` and `core:export` foundations. A ViewModel owns initial video-import state; detector/tracker/OCR/fusion remain unimplemented. Details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Completed Modules:** Domain/common contracts; Room v2 schema/DAOs/mappers and migration; incremental media interfaces; offline evaluation/license screening; design-only export contract. P1, P2/P3 and all real processing remain incomplete.
- **Pending Modules:** P1 device verification and all real processing modules; see [ROADMAP.md](ROADMAP.md).
- **Technical Decisions:** JDK 17, Gradle 9.6.0, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.12.00, ONNX Runtime Android 1.32.0, minSdk 29 draft, compile SDK API 37 minor 1 and targetSdk 37; applicationId temporary `com.example.iranplatereader`; encryption recommendation remains proposed. Approved tool/dependency versions were not changed.
- **Dependencies:** Compose UI/Material3, Activity Compose, Navigation Compose 2.10.2, Lifecycle ViewModel 2.11.0, CameraX 1.6.2, JUnit 4.13.2; AndroidX test runner, extension and Compose UI test dependencies were added for P1. ONNX Runtime is pinned but not integrated.
- **Known Issues:** lint has 0 errors, 14 app warnings and 7 `core:database` warnings; AGP legacy-DSL/Kotlin compatibility deprecations remain. No Android emulator or device was available to execute instrumented tests or visually validate the UI. CI has not run on GitHub.
- **Tests Performed:** debug app and Android-test APKs built; 44 JVM tests and 8 synthetic benchmark tests passed. The synthetic evaluator smoke test is not model evaluation. Instrumented tests were compiled, not executed. Exact commands/results are in [TEST_REPORT.md](TEST_REPORT.md).
- **Next Tasks:** stop at the current wave boundary. Device/emulator tests remain outstanding, including UI navigation/theme persistence and Room migration. Do not start another wave until directed; do not bypass P4's GO/NO-GO gate. Android is first, eventual Windows/Linux, offline-first; external cameras are deferred.
- **Files Created/Modified:** Earlier P1/P2/P3 files remain; the current wave adds `core/model`, `core/common`, `core/database`, `core/media`, `core/export`, `benchmark`, schema snapshots and related tests/docs. See [CHANGELOG.md](CHANGELOG.md).
- **Acceptance Criteria (P1):** demo screens, theme and tests exist; UI navigation and actual Android preference persistence require device execution. P1 is not yet declared complete.

## Fresh audit handoff — 2026-12-19

- Wave 1 implementation now includes domain contracts/fakes, approval, review,
  batch and ZIP foundations.
- P4 gate document exists with verdict NO-GO.
- Android focused Gradle suite passes.
- Engineering platform suite passes 95 tests with 1 skipped.
- Wave 2 integration tests pass for platform approval flow and Android
  review/export flow.

- JDK 17 is now confirmed for the Android baseline; `testDebugUnitTest`, `lint`
  and `assembleDebug` pass under the documented local JDK/SDK paths.
- No Android device or emulator is connected; UI and Room instrumentation remain
  compiled-only.
- The synthetic benchmark and 19 dataset-tool tests pass, but P4 remains blocked
  by absent authorized data and model assets.
- Engineering platform Ollama discovery and actual local generation both work.
  The platform now has bounded allowlisted subprocess execution, explicit
  human approval gates and isolated Git worktree foundations, with 77 passing
  unittest cases.
- Do not infer real recognition accuracy, Git approval or device behavior from
  the current evidence.

## Next-agent entry point

Start with [docs/DEVELOPMENT_GUIDE.md](docs/DEVELOPMENT_GUIDE.md), then read
[docs/SPEC_v1.1.md](docs/SPEC_v1.1.md), [docs/SPEC_v1.2.md](docs/SPEC_v1.2.md), [PROJECT_STATUS.md](PROJECT_STATUS.md), and
the P1 checklist in [TASKS.md](TASKS.md). The user has supplied legacy-system
photos and video and requested its capabilities; review
[docs/LEGACY_REFERENCE_REVIEW.md](docs/LEGACY_REFERENCE_REVIEW.md).
P0 means only that the build and
documentation skeleton is ready; there is no working plate-reading workflow yet.
The user requested continued development. P1 may use mock data while the final
batch-export format remains unresolved.

Current unresolved decisions and risks:
- Target devices are undecided; `minSdk = 29` is a draft and `applicationId` is temporary.
- The ADR-0003 retention/encryption recommendation is not approved; decide before P9.
- Accuracy, latency, and peak-RAM targets are not set; baseline and agree before
  using them as acceptance thresholds.
- P4's model, data, license, and conversion evaluation is a mandatory GO/NO-GO gate.
- Migration and UI instrumented tests have not run; CI has not run on GitHub.
  Benchmark tests use synthetic data only; no model evaluation or license
  clearance has been established.

Before editing, inspect current repository status and files and preserve all
pre-existing changes. Add focused tests, run relevant build/test/lint tasks and
update status/report/handoff documents. Continue sequentially without approval
pauses when requested, without bypassing technical or licensing gates. Use no
paid services, paid APIs or paid datasets.
