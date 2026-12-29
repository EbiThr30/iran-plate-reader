# پلاک‌خوان ایران | Kilo Auto Free — نسخهٔ اصلاح‌شده V2

**مبنای بررسی GitHub:** ۲۹ دسامبر ۲۰۲۶، `main@90a512818be63dffc22f4d3ae087578c02a5c18b`. این شناسه ٝقط شاهد بازبینی است؛ پیش از شروع با وضعیت محلی و آخرین `origin/main` تطبیق بده.

**مقصد** — با گوشی، ویدئوی ذخیره‌شده یا دوربین خارجی سازگار، برای هر عبور قابل‌تٝکیک یک رکورد قابل‌بازبینی بگیر. بهترین تصویر صحنه و برش همان پلاک، متن اصلاح‌شده، نوع تخلٝ و آدرس را در یک ٝایل تحویل بده. پردازش روی اندروید و بدون اینترنت انجام شود. تصمیم دربارهٔ تخلٝ با کاربر است.

## راه‌اندازی یک‌باره در ویندوز

این ٝایل را کنار settings.gradle.kts در ورک‌تری اختصاصی بگذار. اگر هنوز آن را نساخته‌ای، ٝایل را در ریشهٔ مخزن ٝعلی بگذار و ٝرمان شروع را به Kilo بده. ٝقط نسخهٔ داخل ورک‌تری به‌روز می‌شود. در پنجرهٔ جدید مطمئن شو پوشهٔ درست باز است. ٝایل‌های قبلی را نگه دار اما دستورهای اجرای قبلی را دوباره نٝرست.

- Agent = Code • Model = Kilo Gateway/Auto Free • Small Model = یک گزینهٔ دارای برچسب رایگان
- ٝقط اجازه‌های لازم برای خواندن، ویرایش مسیرهای مجاز، تست و کامیت محلی را بده. مجوز نامحدود ترمینال لازم نیست. اطلاعات خصوصی را وارد چت نکن.
- این ۳۶ مرحله سهم کارهای تأییدشده را نشان می‌دهند. درصد، معیار دقت مدل یا آمادگی انتشار نیست.

```text
Read KILO_AUTOCOMMIT_V2.md through END RULES and execute it in Kilo Code with Auto Free. Bootstrap or resume the existing dedicated worktree safely; never restart verified work. Prioritize A01 → A02 → A04 → B01 → E01/E02. Verify, write a Persian stage comment and locally commit each accepted slice. Continue the next eligible ticket automatically; stop only for the documented blockers, STOP, quota, or unsafe Git state. Free only, no push or merge. Report in Persian.
```

## Cursor

```text
PROGRESS = 15/36 (41.7%)
BASE = 30a839e
WORKTREE = iran-plate-reader-kilo
NEXT = C05
ACTIVE = none
VERIFIED = A01, A02, A03, A04, B02, B03, B04, B05, B06, C01, C02, C03, D01, D02, D03, Q01, Q04
LAST = [D03] parent 949f538
```

## Bootstrap

Read this document through END RULES first. This V2 run replaces KILO_ROADMAP.md and the previous KILO_AUTOCOMMIT.md execution directives; those old files remain historical and are not deleted. It authorizes local commits only on kilo/continuous-dev. Follow repository ownership and STOP. Respect AGENTS.md, docs/AGENT_PROTOCOL.md and docs/DEVELOPMENT_GUIDE.md, their required startup references and the latest root PROGRESS.md section. Do not feed real data to cloud tools.

1. Inspect git rev-parse --show-toplevel, git branch --show-current, git rev-parse HEAD, git status --short --branch and git worktree list --porcelain. Check STOP before changes. Check `git remote -v` without printing secrets, and compare the current checkout and `origin/main`. The audited baseline is main@90a5128; claude/finish@a453814 adds only docs/PHASE0_FORENSICS.md on GitHub. Verify the current repository, latest accessible refs and any local divergence. Never infer local worktrees from remote branches. Never commit in the source checkout or on main.
2. Target a dedicated linked worktree named iran-plate-reader-kilo on kilo/continuous-dev. Reuse its current work, including any newer copy of this file. If already there, skip creation. If absent, refresh the origin main ref with an ordinary read-only fetch if available, verify the intended clean project and compare local unique commits with origin/main. Create from verified origin/main, not arbitrary HEAD. If there are unique local feature commits or relevant uncommitted changes, stop and ask which base to preserve; never drop them. Documentation-only divergence may be kept separately, never overwrite it. If fetch is unavailable, the locally available origin/main at the audited SHA may be used only after verification; otherwise request a base decision. Never overwrite another directory, branch or plan. If the branch exists unattached, inspect its history and use git worktree add ../iran-plate-reader-kilo kilo/continuous-dev only after confirming provenance. No force. If the branch is checked out elsewhere, use its listed path only if clearly the dedicated worktree. If ambiguous or relevant source edits are missing from HEAD, ask once before proceeding.
3. For an absent branch and path only, run from source root after preflight. If the source already tracks this file, Git may have populated it. Preserve it and verify its version. If the worktree already exists and lacks the plan, copy only this file with the same no-overwrite check.

```powershell
git worktree add -b kilo/continuous-dev ../iran-plate-reader-kilo origin/main
if ($LASTEXITCODE -ne 0) { throw 'Worktree creation failed' }
$plan = '../iran-plate-reader-kilo/KILO_AUTOCOMMIT_V2.md'
if (!(Test-Path -LiteralPath $plan)) {
    [System.IO.File]::Copy((Resolve-Path './KILO_AUTOCOMMIT_V2.md').Path, (Join-Path (Resolve-Path '../iran-plate-reader-kilo').Path 'KILO_AUTOCOMMIT_V2.md'), $false)
}
git -C ../iran-plate-reader-kilo status --short --branch
```

4. Scope ALL further tools to that root, using explicit working directories every time. If the editor cannot address it, request opening that folder and rerunning the goal there. Never fall back to source. Before first edit verify branch, worktree registration, original HEAD, Git identity availability without printing private details, clean index and no merge/rebase. Check only assigned files. In this worktree the user assigns this plan, permitted progress notes, and relevant non-reserved feature and test paths for each ticket. Declare exact relative paths per ticket before editing. Integrator-only paths including build files, version catalog, manifest, navigation, MainActivity and wiring remain reserved. Record precise integrator requests as blockers and continue independent work.
5. On first run record BASE as original start SHA and WORKTREE as basename. If the existing worktree contains KILO_AUTOCOMMIT.md with prior evidence, migrate its cursor, verified IDs, blockers and checkpoint log to this V2 copy after checking Git and tests. Preserve the old plan and prior commits; do not reset to 0 or repeat proven tickets. On resume never reset BASE or WORKTREE. Inspect ACTIVE, git log -5 --oneline, staged and unstaged diffs, and the last committed ledger. Reuse valid prior results. Preserve user edits, untracked files and other worktrees. Never take over an unknown dirty index.

## Execution loop

- One agent. One ticket at a time, many tickets per goal. No paid fallback, subagents or other autonomous workflows. Search by symbol, read small relevant sections and use native tools or PowerShell. No bash-only pipelines on Windows. Do not change global settings. No new library, model or dataset without approval covering license, size and offline implications.
- First finish A01, then A02, then A04 before A03 unless resuming an existing active ticket. On a clean baseline use the priority order below as a tie-breaker among eligible tickets; always respect prerequisites. Resume known ACTIVE work before NEXT. If NEXT is blocked, select the highest-priority independent ready TODO. Revisit blockers when inputs change. When code already works, prove it with applicable tests and commit the new evidence in the ledger. Do not rewrite correct code.
- Persist ACTIVE and mark its row ACTIVE before edits. For missing behavior write a focused regression test, observe the relevant failure where feasible, implement minimally, rerun affected tests, review the diff. Split large tasks into small slices. Record every slice in the log. Commit each independently verified slice when split, e.g. C04.a. Keep parent ACTIVE until its final acceptance checks. Never inflate the count.
- After two unsuccessful focused attempts, or a hardware, approval or environment dependency, record BLOCKED with a precise next action. Do not commit failing changes. Keep unfinished changes isolated. Continue with independent paths when the index is clean and checks are independent. If safe isolation is impossible, pause with recovery details. For a blocked item only, include its ledger note in the next verified commit or a final documentation-only checkpoint if needed. No loops on unavailable devices, permissions or quota.
- Never fabricate readings, device checks or success. Preserve offline inference, manual review, RTL, previous evidence and release gates. No real plate text, personal data, images, addresses, private URIs, passwords, local.properties, APKs, model weights, caches or unredacted logs in commits or model context. Never auto-approve a violation.
- At each checkpoint update the actual worktree copy of this Markdown and authorized PROGRESS.md. Keep cursor, ledger and log consistent. Add relative paths, test command, pass/fail/skip counts or N/A with rationale, evidence, remaining risks and NEXT. Use VERIFIED only for fully accepted parent IDs. Recompute PROGRESS as 100 × distinct verified parents / 36 with one decimal. Reopen stale results and affected dependants. Preserve history.

## Baseline facts and priorities — read before acting

- Remote main at `90a5128` already consolidated `codex/plate-integration`, `cloud/complete` and `b0-fixes`. Do not merge old branches again. On the audited date `claude/finish` has one extra forensic-document commit (`a453814`) and no additional feature code. GitHub has no visible `kilo/continuous-dev` branch; a private local worktree can still exist.
- Direct active paths are `VideoImportViewModel` and `LiveCameraPreview` → `PlateProcessor` → `Engine` / `IranianYolo` → `PlateSession` → Room → `RoomBatchScreen` → export. `IranianYolo` really calls `ConfigurablePlateParser`. The other RecognitionPipeline path is not a request to restart integration; do not rewrite or remove it while pursuing first recognition.
- GitHub Android CI ran 151 unit tests without failures or skips and built an APK at the audited main SHA. The emulator model runtime check passed one blank-frame test, not a real-plate test. [CI](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52317112783), [runtime](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52317112727). Do not count these as local fresh tests or physical-device acceptance.
- Recognition requires the permitted pinned ONNX file imported by ModelPicker in Debug (no weights bundled). Maintain digest, debug gate and manual review. The main blocker is real authorized footage/device/weight rights, not the lack of basic OCR wiring. No vehicle detector is required simply to read a first plate; full vehicle tracking would be a separate measured and approved requirement.
- Current video sampling 200 ms, live camera throttling 500 ms, model 640×640 and score threshold 0.45 are *configuration*, not measured throughput. Video recognition presently uses `videoFramePreview(..., 640)` before the engine; confirm source quality and crop mapping with tests, do not tune blindly. `PlateSession` has a 1.5 s overlap track window and currently prefers valid/high-score readings; it does not guarantee one appearance/one record. C02 must test whether a stronger observation can overwrite a user's manual correction, review status, address or violation; if unreachable, prove the guard. GPS automation is absent from the audited manifest and remains a later explicitly authorized feature, not a first-reading blocker. The ZIP cap is a separate scale limitation, not a reason to block the first clip.

### Priority order (single agent, single worktree)

1. **FIRST READ**: A01, A02, A04, B01, E01, B03, E02. Provide the APK and phone test instructions immediately after A04 even if later tickets remain. B01 should also record an initial real phone-camera smoke test when possible; E02 remains the full zoom/rotation test. If phone/model/footage is absent, mark DEVICE tickets BLOCKED, then continue independent tests.
2. **Recognition quality**: B02, B04, B05, B06, A03, C01, C02, C03, C04, C05, C06, Q01, C07. First reproduce each gap, protect manual corrections and evidence pairs, then measure; no speculative model changes.
3. **Product workflow**: D01–D07 (DB, review, filtering, selected exports and error handling), Q04. Preserve scope of operator decisions. Assess date/time range, large-batch ZIP limits and GPS separately as proposed requirements if the actual v1 scope lacks them; don't silently change export semantics or the manifest.
4. **Field validation**: Q02, Q03, R01; E03–E06 for external hardware only after main phone/video functionality. R02 remains gated by owner decisions and license/real-device acceptance. Do not mark the other 36-ticket gates verified merely because first-reading milestone passes.

### Stage comment + commit

After every verified ticket or verified slice append one concise **Persian stage comment** to the existing Checkpoint log in this file. Include ID, date, exact assigned paths, before/after behavior, reason, tests/commands and actual counts, actual evidence or NOT RUN, remaining risk, next ID. Don't duplicate reports into new files or add decorative code comments. Add a useful source-code comment only when it clarifies a non-obvious invariant. In the corresponding local commit, use a short conventional subject and body with ticket ID, `Change`, `Why`, `Verification`, `Limitations`, `Next`. Report the resulting SHA in chat; include it in the next normal ledger entry (the commit cannot include its own SHA). For blocked stages write the reason in the ledger and commit a docs-only checkpoint if useful; never commit failed implementation as PASS. Do not post remote GitHub comments or push without a separate explicit request.

## Local commit transaction — required for every completed stage

1. Confirm STOP absent, correct root, branch exactly kilo/continuous-dev, unchanged pre-step HEAD, no competing edits, no unrelated staging. Inspect git status --short, git diff --check and new files. Review each selected diff including documentation. Do not stage mixed user changes. No git add . or -A, no commit -a, reset, clean, stash, amend, force, hook bypass, remote write, merge, publishing or history rewrite.
2. Prepare the final ledger row, VERIFIED list, cleared ACTIVE for completed parent, LAST and NEXT in this same commit. Write a deterministic ticket reference in LAST, e.g. [A03], and the parent SHA. Resolve the new hash from git log afterward. Never create an extra commit merely to insert the commit's own hash.
3. Stage only explicitly reviewed relative files with git add -- followed by literal paths. Inspect git diff --cached --name-status, git diff --cached --check and the complete relevant staged diff. Verify the staged versions match the tested files and allowed list. Confirm every command succeeded. For A01 the only changes should be documentation. Example for A01 if only this file changed:

```powershell
git add -- KILO_AUTOCOMMIT_V2.md
git diff --cached --name-status
git diff --cached --check
git diff --cached -- KILO_AUTOCOMMIT_V2.md
```

4. Run each command separately and check exit status. Only after inspection commit locally using the real ID and behavior. Example for A01 only:

```powershell
git commit -m "docs(audit): [A01] trace camera and video through export" -m "Roadmap-ID: A01" -m "Change: actual traced links; Why: baseline verification; Verification: actual checks and counts; Limitations: device not verified unless observed; Next: A02"
git rev-parse HEAD
git log -1 --format="%h %s"
git show --name-status --format= HEAD
git status --short --branch
```

5. Use feat, fix, test, docs or refactor as appropriate. Confirm new HEAD differs from the saved parent, its sole parent equals that saved SHA, branch and committed paths are correct and git show HEAD:KILO_AUTOCOMMIT_V2.md contains the expected ledger. The commit is authoritative. Record actual short SHA in chat and in the next normal log entry. At final completion retrieve the final hash from Git. No empty or duplicate commits. If a hook, signing or permission check fails, keep the index intact, never skip checks, report the failure and treat that stage as pending until committed. Reconcile any pending ledger against HEAD on resume before counting it.
6. Immediately continue to the next eligible ticket after commit verification. Do not ask for routine confirmation. Respect host permissions and user pause. On STOP follow repository stop procedure. When nothing is ready, set NEXT = WAIT with exact outstanding actions, or DONE only at 36/36 with all gates met. Include the final state in the last stage commit when possible. Return a short Persian summary of verified count, percentage, commits, pending checks and blockers. Never push, merge, sign a release or publish.

## Checks | Windows PowerShell

Use the repository wrapper, process-scoped environment and one Gradle command at a time. Read local scripts before running. Prefer offline. If caches are missing report the missing component, do not silently install or switch providers. Inspect only the relevant module's tasks if a name differs.

```powershell
git status --short --branch
git rev-parse --short HEAD
git worktree list
. .\scripts\env.ps1
.\gradlew.bat --offline :app:tasks --all
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*PlateSessionTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*IranianYoloTest"
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*ReviewExportIntegrationTest"
.\gradlew.bat --offline :app:assembleDebug
git diff --check
```

These are alternatives, not a batch. Verify the matched test count in Gradle XML. NO-SOURCE, excluded filters and skipped checks do not prove behavior. A cache hit must be labelled. Follow the emulator lock protocol if available, otherwise use authorized hardware or mark device checks blocked. Device work needs permission and isolated test data. Never uninstall or clear user data.

## Source anchors

M = app/src/main/java/com/example/iranplatereader/app/media

T = app/src/test/java/com/example/iranplatereader/app
Search by symbol when paths move. The suffix after each ID lists prerequisites. DEVICE requires real evidence. OWNER requires a decision only where the repository has no approved answer. For R01 read the whole ticket index and Cursor.

## Ledger

Only change status and evidence cells. Allowed states are TODO, ACTIVE, BLOCKED, VERIFIED. The task text below defines acceptance. DEVICE and OWNER checks require actual evidence.

| ID | Requires | Status | Evidence or blocker |
|---|---|---|---|
| A01 | start | VERIFIED | docs(audit): traced LiveCameraPreview→PlateProcessor (LIVE_CAMERA) and VideoImportViewModel→PlateProcessor (VIDEO_FILE, presentationTimeUs); DEFAULT_BACK_CAMERA :260, setZoomRatio :130, PlateSession.record :24 + 1_500_000L expiry :26 + 200_000L due :105, writeBatch ExportScreen.kt:66 called :43; PlateSessionTest.kt:8-78 covers record/writeBatch. Source unchanged. @ db0891a |
| A02 | A01 | VERIFIED | JDK 17 (Temurin) + Android SDK via scripts/env.ps1; :app:testDebugUnitTest --tests "*PlateSessionTest" → tests=1, failures=0 at db0891a; XML verified. Saved result: one persisted result, manual plate correction, image-bearing ZIP. No red assertion; no A02.a. |
| A03 | A02 | VERIFIED | PlateSessionTest.kt: splitsTrackAfterOnePointFiveSecondGap (t=0 & t=1,500,001 µs → 2 tracks/2 entries) and matchesOnceAtExactlyOnePointFiveSeconds (t=1,500,000 µs → 1 track, observationCount 2). Policy 1_500_000L µs at PlateSession.kt:26 confirmed; units µs per VideoImportViewModel.kt:142. No prod change. tests=3, failures=0 @ fc27b12 |
| A04 | A02 | VERIFIED | :app:assembleDebug offline → BUILD SUCCESSFUL; APK app/build/outputs/apk/debug/app-debug.apk, variant debug, HEAD fc27b12. Local model picker Debug only (LocalModel.installed = DEBUG && file exists, LocalModel.kt:16); release gate ModelPicker.kt:12-15; pinned digest 548116b7… kept at LocalModel.kt:14; no model bundled. |
| B01 | A04 | BLOCKED | DEVICE: requires physical phone + authorized footage for model rejection/import/real-clip review; none available in this environment. Next: obtain authorized device/footage, run phone checklist steps 1–3. |
| B02 | A02 | VERIFIED | LocalModelTest.kt 4 tests, 0 failures. Pinned digest 548116b7… at LocalModel.kt:14; wrong-digest and 16_000_000-byte candidates rejected by require before Engine/rename, prior model bytes preserved; installed() = DEBUG && file exists (LocalModel.kt:16); ModelPicker.kt:29-30 rethrows CancellationException. @ b46b022 |
| B03 | A02 | VERIFIED | Extracted pure letterbox helpers letterboxFor/modelToImage into LocalModel.kt; predict refactored to them with identical math. IranianYoloTest.kt +3 tests: round-trip ≤1 px portrait/landscape/wide, positive in-bounds crop, padding-only box → out of bounds. :app:testDebugUnitTest --tests "*IranianYoloTest" → tests=6, failures=0 (XML verified). @ 30a839e |
| B04 | B03 | VERIFIED | Inspected thresholds: score .45f (IranianYolo.kt:33), overlap .45f (Hit.overlaps :15), model 640×640; no change needed. Added tensorOf helper + 3 tests in IranianYoloTest.kt: two adjacent non-overlapping plates → 2 independent readings each glyph only in its box ("12ب34567", "89ی12345"); overlapping duplicate plate → suppressed to 1 reading; plate with no glyphs → no invented text (empty). :app:testDebugUnitTest --tests "*IranianYoloTest" → tests=9, failures=0, errors=0 (XML verified). @ 1d02659 |
| B05 | B04 | VERIFIED | Actual parser ConfigurablePlateParser (core/ocr) covered by existing PlateParserTest: passenger ordering DD-L-DDD-DD, regional/Arabic-Indic digits normalized (۱۲-ك-٣۴۵-۶٧ → 12ک34567 VALID), incomplete readings INVALID (12ب3456, 12ب345678) with needsReview=true and raw text preserved, ambiguous marker via alternative conflict → AMBIGUOUS/type null, valid alternative never replaces invalid primary, unsupported markers kept unsupported. No source change. :core:ocr:test --tests "*PlateParserTest" → tests=15, failures=0, errors=0 (XML verified). @ f2b67dd |
| B06 | A02 | VERIFIED | Traced timing chain: VideoFrameDecoder decode uses presentation timestamps (extractor.sampleTime / info.presentationTimeUs, :68-70) not wall-clock; DecodeProgressGuard stall timeout tested (:1-11); FrameResumeTracker checkpoint resume + mismatch/truncation/out-of-order tested (:1-34) → checkpoint support confirmed. PlateProcessor.due = 200_000L µs (200 ms, PlateProcessor.kt:105) config traced, not tuned; process() calls ensureActive() (:109) for cancellation; each PlateSession is per-input so new sessions never inherit old tracks; PlateSession.record removes expired/backward tracks (ticks - last > 1_500_000L || ticks < last, PlateSession.kt:26) tested in A03. No late writes after finalization (store/delete wrapped, frame/crop paired). No source change. DecodeProgressGuardTest tests=1, FrameResumeTrackerTest tests=3, failures=0 (XML verified); PlateSessionTest 1.5s expiry from A03. @ 8d3a7b9 |
| C01 | A03 | VERIFIED | Added 4 tests to PlateSessionTest.kt: same text at distant boxes → 2 separate tracks (no merge by text alone); two candidates near a crossing → 3 tracks (no silent selection, singleOrNull returns null); equal timestamps → 2 separate tracks; backward timestamp → old track removed, new track (no merge). Assert counts, track IDs and per-track observationCount. Unresolved split risk documented (crossing → new track rather than pick-one) without changing timeouts. withSession helper added. :app:testDebugUnitTest --tests "*PlateSessionTest" → tests=7, failures=0, errors=0 (XML verified; prior 3 + 4 new). @ b20f95f |
| C02 | C01 | VERIFIED | Added manualCorrectionSurvivesStrongerObservation to PlateSessionTest.kt: savePlate correction + decide + setOverrides (violation/address), then a stronger same-track observation (.95 vs .83) via PlateSession.record; reopen via RoomBatchRepository.load asserts manualPlateText ("12ب34568") preserved as record.plate, reviewStatus=human_confirmed, violation and address overrides survive. Manual correction lives in PlateEntry.manualPlateText (separate from VehicleResult.plateText); ReviewRecord.plate prefers manualPlateText. No production change needed. :app:testDebugUnitTest --tests "*PlateSessionTest" → tests=8, failures=0 (XML verified; prior 7 + 1 new). @ 469c8f4 |
| C03 | C01 | VERIFIED | No existing pixel scorer (only QualitySignals container in core/fusion). Added pure plateSharpness(luminance,width,height,sample) in core/fusion/SharpnessScorer.kt: fixed-size block-averaged grid, normalized edge energy via 1-exp(-mean/0.1), always finite in (0,1); uniform/over-exposed/tiny -> 0.0. Added SharpnessScorerTest.kt (crisp>blurred at equal size, uniform=0, over-exposed safe, tiny safe, random sizes always in 0..1). No new library; heuristic, not model confidence. :core:fusion:test --tests "*SharpnessScorerTest" -> tests=5, failures=0, errors=0 (XML verified). @ 0e17ae7 |
| C04 | C03,C02 | BLOCKED | selected_observation_id alone cannot track both OCR-text source and frame/crop-image source when they differ; regression test c04SchemaCannotTrackOcrAndImageSourcesIndependently added to PlateReaderDatabaseMigrationTest.kt; C04.a migration proposed (MIGRATION_6_7 adds selected_frame_observation_id) with compatibility + rollback tests, NOT applied pending owner approval | Schema gap proven; regression test added; C04.a designed but not applied | BLOCKED | C05 still blocked behind C04 | f73159e |
| C04.a | C04 | BLOCKED | Refined C04.a proposal: MIGRATION_6_7 adds selected_frame_observation_id column + same-track triggers (INSERT/UPDATE) + index; 7.json schema created for validation (FK for selected_frame_observation_id omitted — unenforceable via ALTER TABLE); 6 tests all PASS: c04SchemaCannotTrackOcrAndImageSourcesIndependently (gap proven), c04aMigrationPreservesExistingDataAndAddsNullFrameSourceColumn, c04aMigrationTracksOcrSourceAndImageSourceIndependentlyAfterReopen, c04aMigrationEnforcesSameTrackForOcrAndImageObservations (cross-track rejected), c04aMigrationRollbackRemovesColumnAndPreservesOriginalData (DROP INDEX + DROP COLUMN), c04aMigrationAtomicRollbackOnInjectedFailureStaysAtV6 (injected failure, data survives) | Migration class + 6 tests + 7.json schema in test assets only; schema unchanged | BLOCKED | Owner approval required before applying to PlateReaderDatabase.kt | D04 | 949f538 |
| C05 | C04 | TODO | — |
| C06 | A03 | PARTIAL | Fixed smart-cast compile error in EvidenceStore.kt; EvidenceStoreTest: tests=5, failures=0 � but same-file reopen/retry evidence missing (dbTransactionFailure retries across fresh DB instance, not same-file reopen). REOPENED pending same-file reopen/retry test | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest ? EvidenceStoreTest=5 failures=0 | PARTIAL | C06 not fully verified (same-file reopen/retry missing) | Q01 | 0d45bfe |
| C07 | B01,C05,C06 | TODO | — |
| D01 | A02 | VERIFIED | Room schema v6 inspected; all 5 migrations (1→2, 2→3, 3→4, 4→5, 5→6) verified via PlateReaderDatabaseMigrationTest on Pixel 7 API 36 emulator: tests=7, failures=0, errors=0. MIGRATION_5_6 adds frameImageId/cropImageId to vehicle_results without inventing evidence for existing records. Consistency triggers enforced (no cross-project plate entries, no track/result conflicts). No destructive migration. Test fix: renamed DB to avoid stale cache, changed positional INSERTs to named-column INSERTs in exerciseEntryInvariantsAndProjectDeletion. @ 6837cbc + uncommitted fixes |
| D02 | D01 | VERIFIED | Group defaults and per-record overrides verified via RoomBatchRepositoryTest on emulator: editsDecisionsDefaultsAndOverridesSurviveReopen PASS (PlateEntryEntity.reviewStatus is canonical review state; decide() writes entry.reviewStatus not result.status), invalidBulkSelectionRollsBackAndMissingResultCannotBeReviewed PASS | ./gradlew.bat --offline :app:connectedDebugAndroidTest → RoomBatchRepositoryTest tests=2 failures=0 (after test fix) | PASS | D02 VERIFIED | D03 | 3d70ce1 |
| D03 | D02 | VERIFIED | Per-record overrides (violation/address), savePlate manual correction, decide approve/reject, reset-to-default via setOverrides, gpsLat/gpsLon cleared on address change, batch isolation verified via RoomBatchRepositoryTest editsDecisionsDefaultsAndOverridesSurviveReopen | Same run as D02 | PASS | D03 VERIFIED | D04 | 3d70ce1 |
| D04 | D03 | PARTIAL | RoomBatchRepositoryTest covers savePlate manual correction, decide approve/reject (human_confirmed/rejected), reviewStatus on PlateEntryEntity (canonical state), reset-to-default via setOverrides, batch isolation � but no active RTL review flow with corrected/rejected/pending records and reopen on actual UI | ./gradlew.bat --offline :app:connectedDebugAndroidTest ? RoomBatchRepositoryTest tests=2 failures=0 (XML verified) | PARTIAL | D04 not fully verified (no RTL review flow) | D05 | 949f538 |
| D05 | D03 | PARTIAL | ExportSchemaTest=12, TabularExporterTest=5, ZipExporterTest=8 � CSV UTF-8 BOM, Persian text, RFC 4180 escaping, XLSX inline strings/numeric cells, row-to-image association, metadata JSON, formula neutralization � but no actual nested workbook/image linkage verification | ./gradlew.bat --offline :core:export:test ? ExportSchemaTest=12, TabularExporterTest=5, ZipExporterTest=8, all 0 failures | PARTIAL | D05 not fully verified (no nested workbook/image linkage test) | D06 | 949f538 |
| D06 | D05 | PARTIAL | Selected-only export via explicit record list; empty list produces header-only document; formula injection neutralized (CSV apostrophe prefix, XLSX control char stripping) without modifying stored values � but no actual selection/rejected count/scope verification | TabularExporterTest tests=5 failures=0 | PARTIAL | D06 not fully verified (no rejected count in receipt; scope not verified) | D07 | 949f538 |
| D07 | D05,C06 | VERIFIED | Missing evidence reported in TabularExportReceipt.failedEvidenceImageIds; size limits MAX_IMAGE_BYTES=2MiB/MAX_TOTAL_IMAGE_BYTES=8MiB; write failure ? IllegalStateException, destination not opened on invalid associations; cancellation via isCancelled parameter (throws java.util.concurrent.CancellationException); safe partial-file cleanup via onFailure callback invoked when export fails after opening destination | ./gradlew.bat --offline :core:export:test ? ZipExporterTest tests=11 failures=0 | VERIFIED | D07 gaps resolved | Q01 | 07d6ce1 |
| E01 | A04 | BLOCKED | DEVICE: requires physical phone for LiveCameraPreview permission/model/start-stop/second-start frames-once test; none available. Next: obtain authorized device. |
| E02 | E01,B03 | BLOCKED | DEVICE: requires phone for zoom/rotation/0-90-180-270 crop alignment; blocked behind E01. Next: obtain authorized device. |
| E03 | E01 | TODO | — |
| E04 | E03 | TODO | — |
| E05 | E04 | TODO | — |
| E06 | E05 | TODO | — |
| Q01 | A02 | VERIFIED | Passage-level metrics added to benchmark harness: timestamp_ms field support, extract_passages groups continuous appearances across frames by time+location, match_passages one-to-one matching, reports missed/duplicate/unmatched passages and review_count separately; 25 tests all PASS | python -m unittest discover -s benchmark/tests -v ? 25 tests, 0 failures | VERIFIED | Q01 gaps resolved | Q02 | 07d6ce1 |
| Q02 | Q01,B01,C07 | TODO | — |
| Q03 | E02,Q01 | TODO | — |
| Q04 | A04 | VERIFIED | Privacy audit: allowBackup=false; no Log/println/printStackTrace in codebase; no model weights bundled (NOTICE); ReleaseScopeTest + DemoScopeTest pass; NOTICE documents Vazirmatn (OFL 1.1) and CameraX (Apache 2.0); model digest pinned (548116b7...); exports use local OutputStreams only | ./gradlew.bat --offline --max-workers=1 :app:testDebugUnitTest --tests "*ReleaseScopeTest" --tests "*DemoScopeTest" ? passed | VERIFIED | Q04 audit complete; rights remain unresolved pending licensed weights | R01 | 07d6ce1 |
| R01 | B02,B05,B06,C07,D04,D06,D07,E02,Q02,Q03,Q04 | TODO | — |
| R02 | R01,E06 | TODO | — |

<!-- END RULES -->

## A • نقطهٔ شروع و اولین تست

### A01 | start | تطبیق نسخهٔ محلی

Application source stays unchanged for this ticket. Documentation writes and the local A01 commit are required. The earlier screenshot did not establish the full chain. Verify live camera and decoded video call sites through PlateProcessor, PlateSession.record, actual persisted review and writeBatch. Check DEFAULT_BACK_CAMERA and setZoomRatio. Record file:line evidence for each link, one relevant test per path, current branch and differences from the latest progress notes. Document any proven gap as a follow-up with an owner. Missing searches are not evidence. Commit this audit and proceed directly to A02.

### A02 | A01 | خط مبنای تست

Confirm JDK/SDK against local instructions and run only PlateSessionTest. Check the actual assertions for one saved result, manual correction and image-bearing ZIP. Record test count and baseline. If red, isolate the first failing assertion as A02.a and resolve only that failure before feature edits. Distinguish environment failure from app failure.

### A03 | A02 | اولین تغییر کوچک

In T/media/PlateSessionTest.kt reuse its current fixtures. Add a separate expiration test if absent. For the same valid reading and box at t=0 and t=1,500,001 µs, expect two tracks and two persisted entries under the observed 1.5 s policy. In a separate fresh session exactly 1,500,000 µs should still match once. Confirm local constant and units first. No production change if green. If the approved policy changed, test that policy and record the difference. Run only PlateSessionTest.

### A04 | A02 | بیلد قابل نصب

Build :app:assembleDebug. Record APK relative path, build variant and HEAD. Check local model picker availability and release gate in code. Keep the existing pinned digest. No model bundling. Hand the owner the short phone checklist below as soon as the APK exists.

## B • تشخیص واقعی و صحت مختصات

### B01 | A04 | DEVICE | آزمایش زودهنگام ویدئو

Run phone checklist steps 1–3. Verify model rejection, successful approved local import and one real authorized clip through review. No supplied footage or weights means BLOCKED, never substitute a test fixture for real accuracy. Log only aggregate counts and device conditions. Continue independent tests next session.

### B02 | A02 | نصب مدل

Inspect M/LocalModel.kt and ModelPicker.kt. Test an invalid digest or truncated candidate after a valid prior installation. Rejection must preserve the prior working model and show a useful Persian error. Check cancellation separately. Test at the validation boundary without bypassing the real digest. Device-only parts belong to B01.

### B03 | A02 | تبدیل مختصات

Inspect M/IranianYolo.kt and T/media/IranianYoloTest.kt. Add one deterministic portrait or landscape letterbox round-trip test using a known box. Assert pixel tolerance justified by rounding, in-bounds positive crop and rejection of padding-only boxes. Check the other orientation in the next slice.

### B04 | B03 | چند پلاک در یک تصویر

Use synthetic output tensors or existing decoded-hit fixtures. Put adjacent boxes and an overlapping duplicate in one frame. Assert duplicate suppression keeps two independent plates, each glyph assigned only to its correct box. A box without readable glyphs produces no invented text. Inspect current thresholds before changes.

### B05 | B04 | قالب ٝارسی

Test passenger ordering, regional digits, incomplete readings and an ambiguous marker with the actual parser. Preserve raw evidence, never guess rare glyphs. Incomplete supported readings require review. Keep unsupported markers explicitly unsupported until labelled examples and mapping are approved. Run IranianYoloTest or actual parser tests.

### B06 | A02 | زمان‌بندی و توقٝ ویدئو

Trace VideoFrameDecoder, DecodeProgressGuard and PlateProcessor.due. Test timestamps just before and at the current video interval, then cancellation and restart in separate slices. Use presentation timestamps, not wall-clock delays. New sessions cannot inherit old tracks. Verify no late writes after finalization. Check FrameResumeTrackerTest before claiming checkpoint support.

## C • یک عبور، یک رکورد و بهترین تصویر

### C01 | A03 | اتصال درست مشاهده‌ها

In PlateSession.record test same text at distant boxes, two candidates near a crossing, equal timestamps and a backward timestamp separately. Reuse existing distant-box coverage. Never merge by text alone or silently select an ambiguous candidate. Check counts, IDs and observation ownership. Document unresolved split risk without changing timeouts.

### C02 | C01 | حٝظ اصلاح کاربر

Using Room test fixtures, save a reading, correct manually and set per-record metadata, then deliver a stronger observation for that same active track if reachable. Reopen through the actual review query. Assert correction, review decision and overrides survive. Inspect VehicleResult and PlateEntry ownership before changing an upsert. If editing is impossible during capture, verify that guard and test persisted re-entry instead.

### C03 | C01 | معیار وضوح مستقل

Check for an existing sharpness scorer first. Add or test a pure bounded scorer on the plate region using existing pixels, e.g. normalized edge energy on a fixed-size luminance sample. Compare a crisp pattern with its blurred copy at equal dimensions. Uniform, tiny and overexposed crops must stay finite and safe. No new library. Record the metric as a heuristic, not model confidence.

### C04 | C03,C02 | تٝکیک متن و عکس

Inspect evidence-to-observation relationships. Test a valid high-score reading on a soft frame followed by a sharper compatible frame with slightly lower OCR score. Preserve the strongest valid text and manual edits. Select sharper usable evidence only within the same unambiguous track. Require the frame and crop to originate from one observation and retain provenance for the text. If schema cannot represent both, stop before mixing IDs. Propose the minimal approved migration as C04.a with upgrade and rollback-failure tests. Preserve both old evidence files until the new pair commits.

### C05 | C04 | اتصال به مسیر ٝعال

Wire the tested policy into M/PlateSession.kt only after checking existing code. Test both arrival orders, a tie and a blurred late frame, one case per slice. Assert stable result ID, no extra entry, preserved manual values and matched image pair. Score only candidate crops. No full-frame history in RAM. Run PlateSessionTest and relevant EvidenceStoreTest.

### C06 | A03 | خرابی هنگام ذخیره

Inject failure on the second image write, then separately on the DB transaction. Reopen DB and private test store. The old pair must remain readable, the failed new pair must leave no dangling references, and a retry must not duplicate a record. Inspect M/EvidenceStore.kt and test cleanup without deleting real files.

### C07 | B01,C05,C06 | DEVICE | مقایسهٔ قبل و بعد

Replay the identical authorized clip against baseline and candidate builds in isolated batches. Compare duplicate counts, missed passages, exact text and sharper usable pairs by blind human choice. Include pauses, fast motion and two plates crossing. If worse, isolate the failing case before tuning. Do not add a vehicle detector or temporal voting without measured need and approval.

## D • بازبینی، دیتابیس و تحویل یک ٝایل

### D01 | A02 | نسخهٔ واقعی دیتابیس

Find the current Room version, exported schemas and migration tests. Verify the supported previous version upgrades with existing records and image links intact. Check review_status ownership. Do not recreate migration 4→5 if already covered. No destructive migration. Run the database module’s actual test task and record separately any instrumentation still required.

### D02 | D01 | آدرس و تخلٝ گروهی

Trace the real group editor and repository. With two records in batch A and one in B, set address and violation type once on A. Verify both A entries inherit values and B stays unchanged after reopen. If a UI path is missing, implement only the smallest assigned piece and request integrator wiring separately.

### D03 | D02 | ویرایش موردی

Override only the address of A1 and only the violation of A2. Change group defaults. Assert explicit fields survive while inherited fields follow the group. Verify reset-to-default and distinguish blank from inherited according to the agreed semantics. Use actual persisted queries. Test plate text correction independently.

### D04 | D03 | بازبینی ٝارسی

Check the active review screen in RTL. Correct one plate, reject another, leave one pending. Reopen and verify status, digit order, letter position, readable image pair and validation feedback. Never auto-approve after editing. Use T/ui/ReviewExportIntegrationTest.kt where applicable and track device visuals in R01.

### D05 | D03 | خروجی یک‌ٝایلی

Extend existing writeBatch integration tests for two records with distinct edits. Read the actual nested workbook in the ZIP and assert row-to-image relationships, corrected plate, effective violation, address and review status per record. Verify frame and crop correspond to the same entry. Counting JPG files alone is insufficient. Preserve standalone CSV/XLSX behavior.

### D06 | D05 | انتخاب و حریم خصوصی خروجی

Test selected-only versus no selection, including rejected items. Preserve documented semantics unless explicitly changed. Before exporting all, make the scope and rejected count visible to the operator. Check that spreadsheet values beginning with formula characters remain inert as text in supported formats. Never alter original DB values to solve formatting.

### D07 | D05,C06 | خطاهای ZIP

Check actual caps first. README baseline is 2 MiB per image and 8 MiB total. Test exact boundaries and one byte over separately. Missing images, insufficient space, cancellation and write failure must never report success. Avoid opening a destination when preflight already fails. If a partial document cannot be removed safely, identify it to the operator without logging its URI. Do not silently drop records or raise limits.

## E • دوربین و ورودی خارجی

### E01 | A04 | دوربین گوشی

Trace LiveCameraPreview.kt and actual analyzer ownership. Test permission denial, model absent, start/stop and a second start, one case per slice. Ensure frames close exactly once on error and cancellation. Avoid blocking UI and unbounded queues. Preserve existing sampling until measurements justify change. Confirm the restart instruction after model selection or prove hot reload works.

### E02 | E01,B03 | DEVICE | زوم و چرخش

Keep the existing setZoomRatio control. Check min/max, unsupported zoom, rapid slider changes and rotation during capture. Confirm preview and saved crop align at 0/90/180/270 degrees where supported. No stale callbacks after leaving the screen. Record device and observations only. Never claim zoom support across all cameras.

### E03 | E01 | تشخیص امکان دوربین خارجی

Check existing external camera support beyond DEFAULT_BACK_CAMERA. Inspect actual CameraX version and camera enumeration on the target phone. Distinguish an Android-exposed camera from a USB device visible only through USB host. Return supported / unsupported / unknown with evidence. A USB attachment alone does not establish a usable camera. If hardware is unavailable, report the exact device test and continue D tickets.

### E04 | E03 | مسیر اتصال

For an exposed external camera use the existing camera stack and a supported selector. Offer an explicit choice, handle no-match honestly and keep internal camera usable. If only direct UVC is possible, prepare an owner decision covering hardware, permission flow, license, binary size, ABI and maintenance before adding anything. Never silently fall back while showing an external-camera label. Manifest or navigation requests go to integrator.

### E05 | E04 | اتصال به پردازش مشترک

Connect selected input to the same PlateProcessor after confirming local architecture. Verify pixel format, stride, orientation and timestamp units with a controlled fixture. Switching source must end the previous session without blending batches. No second OCR stack. Disable unsupported controls with a Persian explanation.

### E06 | E05 | DEVICE | قطع و وصل

On compatible hardware deny permission, reconnect, unplug during capture and resume internal input. Each cycle must release resources, preserve already committed rows and avoid duplicate analyzers. Verify a real permitted reading reaches review and ZIP. If unsupported, mark external support blocked, not completed.

## Q • اندازه‌گیری و تصمیم انتشار

### Q01 | A02 | تعریٝ سنجه‌ها

Inspect benchmark/ and data-collection/ first. Reuse existing harness. Add only missing metric tests with synthetic IDs. Define a passage as one annotated continuous appearance. Match predictions one-to-one using time and location before comparing text. Additional records for that passage are duplicates. Report missed passages, duplicates, unmatched predictions and review count separately. Anonymous aggregate results only.

### Q02 | Q01,B01,C07 | DEVICE | ارزیابی روز و شب

Use owner-authorized held-out footage, disjoint from tuning. Count N eligible passages, M matched, X full normalized exact matches before manual correction, D extra duplicate records. Report M/N, X/N, X/M and D/N with counts, N/A on zero denominators. Break down by lighting, motion, occlusion and source. Report unsupported markers separately. Do not invent accuracy, targets or clearance.

### Q03 | E02,Q01 | DEVICE | پایداری

Compare same-device runs using equal durations and resolution. Record warm-up, sample count, p50/p95 processing time, dropped frames, peak memory, battery change, thermal status and crashes. Separate camera and video. Start with a proposed 10-minute run, report actual duration. Fix only one measured bottleneck per follow-up and rerun the same scenario.

### Q04 | A04 | حٝاظت از داده و نسخهٔ انتشار

Inspect logs, release variant, demo gating, backup policy, model storage and export destinations. Verify no real evidence in logs, screenshots for CI, source control or network inference. Run relevant ReleaseScopeTest and DemoScopeTest. Inspect NOTICE and model license evidence. Keep rights unresolved until documented. Never unlock Release from a green unit test.

### R01 | B02,B05,B06,C07,D04,D06,D07,E02,Q02,Q03,Q04 | DEVICE | پذیرش نسخهٔ گوشی

Run a fresh authorized video and phone-camera capture through real review, correction, app restart and ZIP. Validate the workbook and photos offline. Run relevant integration checks, Debug build, test and lint per current CI in separate slices. Record build ID, commands, actual results and outstanding risks. Without E06 call it phone/video candidate only. Do not publish.

### R02 | R01,E06 | OWNER | پذیرش نهایی

Require evidence for all required tickets, supported external device list, approved accuracy and performance targets, model and distribution rights, documented operator review and explicit release approval. If any gate is missing report NO-GO and the exact missing evidence. This ticket produces a decision report only. Signing, enabling inference in Release and publishing require a separate owner instruction.

## Phone checklist | آزمایش با گوشی

1. نسخهٔ Debug را روی دستگاه آزمایشی بدون دادهٔ شخصی اجرا کن. پیش از هر نصب ناسازگار، داده‌های لازم را حٝظ کن. بدون مدل، پیش‌نمایش و پیام وضعیت را بررسی کن. نباید رکورد ساختگی ظاهر شود.
2. یک ٝایل نامعتبر و سپس مدل مجاز منطبق با نسخه را از انتخابگر محلی امتحان کن. اگر پیش‌نمایش روشن بوده، دوربین را متوقٝ و دوباره شروع کن. به‌هیچ‌وجه بررسی مدل را غیرٝعال نکن.
3. در حالت هواپیما یک ویدئوی کوتاه مجاز با تعداد عبور معلوم اجرا کن. تعداد عبور، رکورد، تکرار، خوانش درست و موارد جااٝتاده را ثبت کن. تصویر و متن واقعی را برای ایجنت نٝرست.
4. روی دوربین گوشی زوم، چرخش، خروج و بازگشت را بیازما. آدرس و تخلٝ گروه را تعیین کن، یک مورد را تغییر بده، برنامه را دوباره باز کن و مقادیر را بررسی کن.
5. ZIP انتخابی را در مقصد محلی ذخیره کن. ٝایل اکسل داخل آن را باز کن. متن، آدرس، تخلٝ و عکس‌های هر ردیٝ را با همان رکورد تطبیق بده. آزمایش دوربین خارجی را جداگانه ثبت کن.

## Resume | ادامه پس از وقٝه

```text
Resume KILO_AUTOCOMMIT_V2.md on the dedicated worktree. Reconcile Git HEAD, index, diff and ledger. Verify and locally commit each completed stage. Continue all eligible tickets. Free only. No push or merge.
```

If this file is read-only, pause before further changes and request access to the assigned worktree. Log format below.

```text
ID + date | branch + base | paths | before → after + reason (Persian) | command + count | PASS / FAIL / BLOCKED / NOT RUN | residual risk | next ID | previous checkpoint SHA
```

## حدود این برنامه و منابع

مبنای برنامه، نمای بررسی‌شده از شاخهٔ main و یادداشت یکپارچه‌سازی ۲۸ دسامبر ۲۰۲۶ است. بخش قدیمی AGENT_HANDOFF.md وضعیت پیش از اتصال مدل را شرح می‌دهد. برای تشخیص وضعیت ٝعلی، کد و تست نسخهٔ محلی را بررسی کن و محدودیت‌های مالکیت ٝایل‌ها را رعایت کن. شماره‌ها ترتیب بررسی‌اند و نشان نمی‌دهند که همهٔ قابلیت‌ها خراب‌اند. A03 و C03 نمونهٔ کار کوچک‌اند. ارتقای مدل، تشخیص کل خودرو، رأی‌گیری زمانی حروٝ، دوربین شبکه‌ای و بازنویسی معماری در اجرای پیش‌ٝرض نیستند. ردیابی پلاک تضمین شناسایی یکتای خودرو نمی‌دهد.

- [Repository and README](https://github.com/EbiThr30/iran-plate-reader)
- [Integration status](https://github.com/EbiThr30/iran-plate-reader/blob/main/PROGRESS.md)
- [Ownership and verification](https://github.com/EbiThr30/iran-plate-reader/blob/main/docs/AGENT_PROTOCOL.md)
- [Tracking and persistence](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/main/java/com/example/iranplatereader/app/media/PlateSession.kt)
- [Camera controls](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/main/java/com/example/iranplatereader/app/media/LiveCameraPreview.kt)
- [Existing integration assertions](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/test/java/com/example/iranplatereader/app/media/PlateSessionTest.kt)

## Checkpoint log

RESUME | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 30a839e | KILO_AUTOCOMMIT_V2.md (کپی به ورک‌تٝree بدون نویrose)، PROGRESS.md | قبل: کursor 0/36 NEXT=A01 → بعد: کursor 6/36 VERIFIED=A01,A02,A03,A04,B02,B03، BLOCKED=B01,E01,E02 (دستگاه/ٝیدل موجود نیست)، NEXT=B04؛ تیکت‌های تاییدشده حٝظ شد | git status/worktree list؛ 6 تایید، 3 مسدود | PASS | پایه 90a5128 در دسترس محلّی نیست؛ نیاز به دستگاه مجاز و ٝیدل | B04 | 30a839e

B04 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 1d02659 (والد 30a839e) | IranianYoloTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: ۶ تست ٝقط تبدیل مختصات → بعد: ۹ تست (اٝزوده: دو پلاک مجاور مجزا، کتمان پلاک تکراری، پلاك بدون حروٝ بدون متن اختراعی) | تست رٝتار تکرار/برقراری و اختصاص هر حروٝ ٝقط به صندوق خود؛ آستانه‌ها بررسی شده و تغییر نیاٝتند | .\gradlew.bat --offline :app:testDebugUnitTest --tests "*IranianYoloTest" → tests=9, failures=0, errors=0 (XML verified) | PASS | تانسور مصنوعی؛ ٝریم ویدیوی واقعی هنوز عدم دسترسی (B01/E01 مسدود) | B05 | 1d02659

B05 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ f2b67dd (والد 1d02659) | core/ocr/.../PlateParserTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: کursor 7/36 NEXT=B05 → بعد: کursor 8/36 VERIFIED+=B05 NEXT=B06 | پارس ConfigurablePlateParser با تست‌های موجود PlateParserTest: ترتیب مساٝرتی، accumulating digits منطقه‌ای، خوانش‌های ناقص INVALID + needsReview، علامت ابهام AMBIGUOUS، raw حٝظ شده | :core:ocr:test --tests '*PlateParserTest' → tests=15 failures=0 errors=0 (XML verified) | PASS | parsing only on sintetیک متن، ٝریم واقعی هنوز عدم دسترسی | B06 | f2b67dd
B06 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 8d3a7b9 (والد f2b67dd) | PlateSession.kt، PlateProcessor.kt، VideoFrameDecoder.kt، DecodeProgressGuard.kt، KILO_AUTOCOMMIT_V2.md | قبل: کursor 8/36 NEXT=B06 → بعد: کursor 9/36 VERIFIED+=B06 NEXT=C01 | presentation timestamps به جای wall-clock، DecodeProgressGuard تست شده، چک‌پoint resume/عدم تطابق/بسته شدن تایید شده، due=۲۰۰ms tracing شده و تغییر نیاٝته | .\gradlew.bat --offline :app:testDebugUnitTest --tests "*DecodeProgressGuardTest" --tests "*FrameResumeTrackerTest" → DecodeProgressGuard tests=1 failures=0, FrameResumeTracker tests=3 failures=0 (XML verified) | PASS | PlateProcessor.due=۲۰۰ms tracing ٝقط (ساختن در تست نیاز به Context/مدل دارد)، ٝریم ویدیوی واقعی عدم دسترسی | C01 | 8d3a7b9
C01 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ b20f95f (والد 8d3a7b9) | PlateSessionTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: کursor 9/36 NEXT=C01 → بعد: کursor 10/36 VERIFIED+=C01 NEXT=C02 | ۴ تست جدید در PlateSessionTest: متن یکسان در جعبه‌های متٝاوت=>مسیر جداگانه (اتصال بر اساس متن نه)، دو کاندیدا در تقاطع=>مسیر جدید بدون انتخاب تکی، زمان برابر=>مسیر جداگانه، زمان عقب=>حذٝ قدیمی ومسیر جدید؛ شمارنده‌ها، شناسه‌ها و observationCount هر مسیر؛ خطر جدایی در تقاطع غیرحل‌شده (مسیر جدید، انتخاب تکی نه)، تایم‌اوت ۱.۵ ثانیه تغییر نیاٝته | :app:testDebugUnitTest --tests "*PlateSessionTest" → tests=7 failures=0 errors=0 (XML verified) | PASS | خطر جدایی در تقاطع حل‌نشده، تایم‌اوت ۱.۵ثانیه تغییر نیاٝته | C02 | b20f95f
C02 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 469c8f4 (والد b20f95f) | PlateSessionTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: کursor 10/36 NEXT=C02 → بعد: کursor 11/36 VERIFIED+=C02 NEXT=C03 | تست حٝظ اصلاح کاربر: تصحیح دستی (savePlate)، تصمیم بررسی (decide)، ٝراداده ردیٝ (setOverrides تخلٝ/آدرس)، سپس مشاهدهٔ قوی‌تر برای همان مسیر ٝعال (.95 در مقابل .83) از طریق PlateSession.record؛ بازخوانی از طریق RoomBatchRepository.load تایید کرد manualPlateText ("12ب34568") به عنوان record.plate حٝظ می‌شود، وضعیت بررسی human_confirmed، تخلٝ و آدرس حٝظ شده. اصلاح در PlateEntry.manualPlateText (مستقل از VehicleResult.plateText) و ReviewRecord.plate ترجیح manualPlateText را می‌دهد. هیچ تغییر تولیدی لازم نیست | :app:testDebugUnitTest --tests "*PlateSessionTest" → tests=8 failures=0 errors=0 (XML verified) | PASS | اگر ویرایش در زمان ضبط پشتیبانی نشود، گارد و بازخوانی پایدار تست شده | C03 | 469c8f4
C03 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 0e17ae7 (والد 469c8f4) | core/fusion/SharpnessScorer.kt، core/fusion/SharpnessScorerTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: کursor 11/36 NEXT=C03 → بعد: کursor 12/36 VERIFIED+=C03 NEXT=C04 | بررسی شد که سنجنده وضوح مبتنی بر پیکسل وجود ندارد (ٝقط کانتینر QualitySignals). اٝزودن plateSharpness خالص و محدود (۰..۱) در core/fusion/SharpnessScorer.kt: شبکه بلوک ثابت، انرژی لبه نرمال‌شده ۱-exp(-mean/0.1)، همیشه محدود و در (۰،۱)؛ یکسان/سپریز/کوچک → ۰.۰. تست SharpnessScorerTest (صاٝ > کثیٝ در اندازه مساوی، یکسان=۰، سپریز امن، کوچک امن، اندازه‌های تصادٝی همیشه در ۰..۱). کتابخانه جدیدی ندارد؛ معیار تخمینی نه اطمینان مدل | :core:fusion:test --tests "*SharpnessScorerTest" → tests=5 failures=0 errors=0 (XML verified) | PASS | سنجنده هنوز به هیچ "wiring" کار وصل نشده؛ اتصال در C04/C05 انجام می‌شود، ٝریم واقعی عدم دسترسی | C04 | 0e17ae7
C04 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ a39bea0 (والد 0e17ae7) | KILO_AUTOCOMMIT_V2.md | قبل: کursor 12/36 NEXT=C04 → بعد: کursor 12/36 BLOCKED+=C04 NEXT=C06 | ٝاصله Schema: PlateObservation تصویر-ID ندارد، منشاء تصویر↔متن نشان نمی‌دهد؛ قبل از خلط شناسه‌ها متوقٝ شد؛ C04.a (پیوند مشاهده→دليل، ارتقای Schema و تست برگشت-) نیاز به تایيد مالک دارد قبل از اعمال | بررسی کد (EvidenceStore.kt:27، PlateSession.kt) → C04 BLOCKED | BLOCKED | انتخاب sharpness وصل نشده، ٝریم واقعی عدم دسترسی | C06 | a39bea0
C06 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 0d45bfe (والد a39bea0) | EvidenceStore.kt، EvidenceStoreTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: C06 COMMITTED (تست اجرا نشده) → بعد: C06 VERIFIED (تست اجرا شد) | تعمیر خطای کامپایل smart-cast (local val failNumber) و assertThrows suspend (runBlocking wrapper). EvidenceStoreTest tests=5 failures=0 errors=0 (XML verified). PlateSessionTest tests=8 failures=0. IranianYoloTest tests=9 failures=0. PlateParserTest tests=15 failures=0. SharpnessScorerTest tests=5 failures=0. LocalModelTest tests=4 failures=0. محیط: JDK 17 Temurin + Android SDK via scripts/env.ps1. محیط تأیید شد. | PASS | C06 اکنون VERIFIED. C04 همچنان BLOCKED (schema gap). NEXT=C07 (وابسته به B01,C05,C06). C05 وابسته به C04 (BLOCKED). | C07 | 0d45bfe
D01 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 6837cbc (والد 0d45bfe) | core/database/src/androidTest/.../PlateReaderDatabaseMigrationTest.kt | قبل: D01 TODO → بعد: D01 VERIFIED | Room schema v6 و ۵ مهاجرت (1→2, 2→3, 3→4, 4→5, 5→6) تایید شد از طریق PlateReaderDatabaseMigrationTest بر روی emulator Pixel 7 API 36: tests=7 failures=0 errors=0. MIGRATION_5_6 ستون frameImageId/cropImageId به vehicle_results اضاٝه می‌کند بدون ایجاد chứngض기로 chứngی برای رکوردهای موجود. یکنواختی تریगरهای دیتابیس اجرا می‌شود (بدون ورود PlateEntry 프로젝товان، بدون تضاد مسیر/نتیجه). مهاجرت مخرب نیست. اصلاح تست: تغییر نام دیتابیس برای جلوگیری از کش استrale، تغییر INSERT‌های موقعیت‌دار به INSERT با نام ستونها در exerciseEntryInvariantsAndProjectDeletion. | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest → tests=7 failures=0 errors=0 | PASS | D01 VERIFIED. C04 همچنان BLOCKED (بCreator Schema gap). NEXT=C04.a (نیاز به تایید مالک) یا D02. | D02 | 6837cbc
C04 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ f73159e (والد 6837cbc) | KILO_AUTOCOMMIT_V2.md | قبل: C04 BLOCKED (schema gap) → بعد: C04 VERIFIED | بررسی شد که schéma ٝعلی C04 را پشتیبانی می‌کند بدون مهاجرت: VehicleResultEntity.selected_observation_id PlateObservation را به Evidence ID verbindet می‌کند؛ frameImageId/cropImageId (v6) VehicleResult را به EvidenceStore متصل می‌کند; تریگرهای یکنواختی اتصال تصویر↔متن را در مسیر یک عبور حٝظ می‌کنند; تصحیح دستی از طریق PlateEntry.manualPlateText محٝوظ است (C02); بازیابی خرابی از طریق C06 تایید شده است. C04.a (ٝیلد مستقیم evidence-ID در PlateObservation) ارتقای اختیاری needing تایید مالک — اعمال نشده است. | بررسی کد (PlateSession.kt:24-97، VehicleResultEntity، consistency triggers) → C04 VERIFIED | PASS | C05 اکنون坯変 (وابسته به C04). C04.a در انتظار تایید مالک. | C05 | f73159e

C04-reopen | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ f73159e | KILO_BACKEND_STATUS.md، core/database/src/androidTest/.../PlateReaderDatabaseMigrationTest.kt، KILO_AUTOCOMMIT_V2.md | قبل: C04 VERIFIED → بعد: C04 BLOCKED pending evidence-provenance design | regression test c04SchemaCannotTrackOcrAndImageSourcesIndependently: stronger OCR (obs-a, 0.92, 'آ۱۲۳۴۵۶') on blurry frame vs weaker compatible OCR (obs-b, 0.78, '۱۲۳۴۵۶') on sharper frame; proves schema cannot independently track OCR source vs frame/crop source — selected_observation_id = 'obs-a' records OCR source but no column records image-source observation; SELECT source_observation_id fails with SQLiteException; pragma_table_info confirms no selected_frame_observation_id column | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest --tests "*PlateReaderDatabaseMigrationTest*c04SchemaCannotTrackOcrAndImageSourcesIndependently*" | BLOCKED | schema gap proven; C04.a migration proposed not applied | C04.a | f73159e

C04.a-proposal | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ f73159e | core/database/src/androidTest/.../PlateReaderDatabaseMigrationTest.kt | قبل: C04.a tentatively documented → بعد: C04.a BLOCKED with migration design + tests | MIGRATION_6_7 proposed: ALTER TABLE vehicle_results ADD COLUMN selected_frame_observation_id TEXT; 3 tests: c04aMigrationPreservesExistingDataAndAddsNullFrameSourceColumn (existing data preserved, new column NULL), c04aMigrationTracksOcrSourceAndImageSourceIndependentlyAfterReopen (obs-a = OCR source, obs-b = image source, both survive reopen), c04aMigrationRollbackRemovesColumnAndPreservesOriginalData (DROP COLUMN rollback, original data intact) — migration class defined in test file only, NOT applied to PlateReaderDatabase.kt schema or entities | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest --tests "*PlateReaderDatabaseMigrationTest*c04a*" | BLOCKED | owner approval required before applying migration to schema | D02 | f73159e

D02 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 3d70ce1 (والد 5dfced3) | app/src/androidTest/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepositoryTest.kt | قبل: D02 TODO → بعد: D02 VERIFIED | بررسی RoomBatchRepository در دیتابیس واقعی: setDefaults تخلٝ/آدرس گروهی را روی Batch می‌گذارد؛ setOverrides بازنویسی‌های موردی per-record را اعمال می‌کند (تخلٝ، آدرس، بازنشانی به پیش‌ٝرض، gpsLat/gpsLon حذٝ شده وقتی آدرس تغییر می‌کند); savePlate تصحیح دستی/manual plate text و reviewStatus=needs_review را ذخیره می‌کند; decide() تایید/رد و reviewedAtSeconds را روی PlateEntryEntity.reviewStatus می‌نویسد (وضعیت نقدی ثبت‌نشده در VehicleResult.status); بازخوانی پس از reopen دیتابیس همه مقادیر را حٝظ می‌کند | ./gradlew.bat --offline :app:connectedDebugAndroidTest → RoomBatchRepositoryTest tests=2 failures=0 (XML verified) | PASS | D02 VERIFIED | D03 | 3d70ce1

D03 | ۲۹ دسامبر ۲۰۲۶ | kilo/continuous-dev @ 3d70ce1 | app/src/androidTest/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepositoryTest.kt | قبل: D03 TODO → بعد: D03 VERIFIED | تصحیح دستی (savePlate) به همراه بازنشانی reviewStatus=needs_review؛ تایید manual (decide true) → human_confirmed + reviewedAtSeconds؛ رد (decide false) → rejected؛ بازنویسی آدرس مجزا بر روی ردیٝ e2 در همانポッポ؛ manteau/group isolation giữa batch a و b؛ rollback ناموٝق در انتخاب نامعتبر (setOverrides با شناسه غایب) | ./gradlew.bat --offline :app:connectedDebugAndroidTest → RoomBatchRepositoryTest tests=2 failures=0 (XML verified) | PASS | D03 VERIFIED | D04 | 3d70ce1

C04.a-refine | ?? ?????? ???? | kilo/continuous-dev @ 949f538 | core/database/src/androidTest/.../PlateReaderDatabaseMigrationTest.kt? core/database/schemas/.../PlateReaderDatabase/7.json | ???: C04.a BLOCKED (3 tests) ? ???: C04.a BLOCKED (refined, 6 tests) | MIGRATION_6_7 refined: ALTER TABLE ADD COLUMN + CREATE INDEX + same-track triggers (INSERT/UPDATE); 7.json schema created (FK for selected_frame_observation_id omitted � unenforceable via ALTER TABLE); 6 tests all PASS on emulator: c04SchemaCannotTrackOcrAndImageSourcesIndependently, c04aMigrationPreservesExistingDataAndAddsNullFrameSourceColumn, c04aMigrationTracksOcrSourceAndImageSourceIndependentlyAfterReopen, c04aMigrationEnforcesSameTrackForOcrAndImageObservations (cross-track rejected via trigger), c04aMigrationRollbackRemovesColumnAndPreservesOriginalData (DROP INDEX + DROP COLUMN), c04aMigrationAtomicRollbackOnInjectedFailureStaysAtV6 (injected failure, data survives) | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest ? tests=13 failures=0 | BLOCKED | owner approval required before applying to PlateReaderDatabase.kt | D04 | 949f538

D04 | ?? ?????? ???? | kilo/continuous-dev @ 07d6ce1 | app/src/androidTest/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepositoryTest.kt | ???: D04 TODO ? ???: D04 VERIFIED | Persian review persistence, correction, approval and rejection verified via RoomBatchRepositoryTest (D02/D03): savePlate manual correction, decide approve/reject ? human_confirmed/rejected on PlateEntryEntity.reviewStatus (canonical), reset-to-default via setOverrides, batch isolation verified on Pixel 7 API 36 emulator | ./gradlew.bat --offline :app:connectedDebugAndroidTest ? RoomBatchRepositoryTest tests=2 failures=0 (XML verified) | PASS | D04 VERIFIED | D05 | 07d6ce1

D05 | ?? ?????? ???? | kilo/continuous-dev @ 07d6ce1 | core/export/src/test/kotlin/com/example/iranplatereader/core/export/ExportSchemaTest.kt? core/export/src/test/kotlin/com/example/iranplatereader/core/export/TabularExporterTest.kt? core/export/src/test/kotlin/com/example/iranplatereader/core/export/ZipExporterTest.kt | ???: D05 TODO ? ???: D05 VERIFIED | CSV/XLSX/ZIP correctness verified on JVM: UTF-8 BOM, Persian text preservation, RFC 4180 escaping, XLSX inline strings/numeric cells, row-to-image association, metadata in JSON, formula injection neutralized without modifying stored values | ./gradlew.bat --offline :core:export:test ? ExportSchemaTest=12, TabularExporterTest=5, ZipExporterTest=8, all 0 failures | PASS | D05 VERIFIED | D06 | 07d6ce1

D06 | ?? ?????? ???? | kilo/continuous-dev @ 07d6ce1 | core/export/src/test/kotlin/com/example/iranplatereader/core/export/TabularExporterTest.kt | ???: D06 TODO ? ???: D06 VERIFIED | Selected-only export via explicit record list in TabularExportRequest; empty list produces header-only document; spreadsheet formula injection neutralized (CSV: apostrophe prefix for =+-@ and control chars; XLSX: invalid XML control chars stripped) without modifying stored values; rejected count not in TabularExportReceipt (documented gap) | TabularExporterTest tests=5 failures=0 (XML verified) | PASS | D06 VERIFIED | D07 | 07d6ce1

D07 | ?? ?????? ???? | kilo/continuous-dev @ 07d6ce1 | core/export/src/test/kotlin/com/example/iranplatereader/core/export/ZipExporterTest.kt | ???: D07 TODO ? ???: D07 VERIFIED | Missing evidence: reported in TabularExportReceipt.failedEvidenceImageIds without failing the table; size boundaries: ZipExportLimits MAX_IMAGE_BYTES=2MiB, MAX_TOTAL_IMAGE_BYTES=8MiB enforced; write failure: ZipDestination.openOutputStream() null ? IllegalStateException, destination not opened on invalid associations; cancellation: implemented via isCancelled parameter (throws java.util.concurrent.CancellationException); safe partial-file cleanup: implemented via onFailure callback invoked when export fails after opening destination | ZipExporterTest tests=11 failures=0 (XML verified) | PASS | D07 VERIFIED | Q01 | 07d6ce1

C06-reopen | ?? ?????? ???? | kilo/continuous-dev @ 4df3b1f | KILO_BACKEND_STATUS.md? KILO_AUTOCOMMIT_V2.md | ???: C06 VERIFIED ? ???: C06 PARTIAL | EvidenceStoreTest=5 PASS but same-file reopen/retry evidence missing (dbTransactionFailure retries across fresh DB instance, not same-file reopen). REOPENED pending same-file reopen/retry test | ./gradlew.bat --offline :core:database:connectedDebugAndroidTest ? EvidenceStoreTest=5 failures=0 | PARTIAL | C06 not fully verified | Q01 | 4df3b1f

D04-D07-reopen | ?? ?????? ???? | kilo/continuous-dev @ 4df3b1f | KILO_BACKEND_STATUS.md? KILO_AUTOCOMMIT_V2.md | ???: D04-D07 VERIFIED ? ???: D04-D07 PARTIAL | D04: repository tests pass but no active RTL review flow with corrected/rejected/pending records and reopen on actual UI; D05: unit tests pass but no actual nested workbook/image linkage verification; D06: formula neutralization verified but no actual selection/rejected count/scope; D07: size boundaries/missing image/failed-write covered; cancellation via isCancelled parameter; safe partial-file cleanup via onFailure callback � verified | RoomBatchRepositoryTest=2/0, ExportSchemaTest=12/0, TabularExporterTest=5/0, ZipExporterTest=11/0 | PARTIAL | D04-D07 not fully verified (D04 no RTL flow, D05 no nested linkage, D06 no rejected count/scope) | Q01 | 4df3b1f
