# پلاک‌خوان ایران | نقشهٔ اجرای مرحله‌ای در Kilo

**مقصد** — با گوشی، ویدئوی ذخیره‌شده یا دوربین خارجی سازگار، برای هر عبور قابل‌تفکیک یک رکورد قابل‌بازبینی بگیر. بهترین تصویر صحنه و برش همان پلاک، متن اصلاح‌شده، نوع تخلف و آدرس را در یک فایل تحویل بده. پردازش روی اندروید و بدون اینترنت انجام شود. تصمیم دربارهٔ تخلف با کاربر است.

فایل را کنار settings.gradle.kts بگذار. ROADMAP.md قبلی را حفظ کن. در Kilo همان Code، Auto Free و Manual تصویر کافی است. در هر New Session پیام زیر را بفرست. اجرای فرمان‌های اسکیل، ساخت Issue یا نصب ابزار لازم نیست.

```text
Read KILO_ROADMAP.md through END RULES, then only the selected ticket and its referenced notes. Execute NEXT once in this checkout. Respect repository ownership. Implement and test the smallest missing behavior or prove it already works. Update the cursor, report in Persian and STOP. Free model only. No subagents, paid fallback, commit or push.
```

## Cursor

NEXT = A01  
ACTIVE = none  
BLOCKED = none  
VERIFIED = none  
LAST = none

## Agent rules

1. One session = one ticket or one testable slice of it. Never run the entire backlog. No /goal, recursive workflows, extra models, remote tools or background agents. Use TDD and diagnosing-bugs principles directly. If free quota ends, resume from Git diff and ACTIVE on the next free session.
2. Check root STOP before editing. Follow AGENTS.md if present, docs/AGENT_PROTOCOL.md and docs/DEVELOPMENT_GUIDE.md including required startup documents. Read the newest root PROGRESS.md section before historical notes. Search relevant sections, not whole trees. Respect stricter local rules. Use the existing checkout for A01 read-only discovery. Only edit assigned paths in an authorized separate branch/worktree. Main, build files, manifest, navigation, MainActivity and wiring belong to the integrator. Never self-assign shared paths. If blocked by ownership, report the exact paths, proposed change and one approval needed. Do not silently switch branches. If STOP exists follow repo stop protocol and stop.
3. At start inspect git status --short --branch, git rev-parse --short HEAD and relevant diff including staged edits. Preserve unrelated work. If ACTIVE is set, resume it after checking files. If branch changed, reconcile evidence first. No reset, stash, clean, amend, automatic staging, commits, pushes or deletion of user files. Keep this plan local unless the owner chooses otherwise.
4. Choose NEXT only if its prerequisites are verified. Otherwise choose the earliest ready prerequisite. If blocked, record why and point NEXT at the earliest independent ready ticket for the NEXT session. Revisit blocked items when evidence or approval arrives. If nothing is ready, set NEXT = WAIT and list the minimum missing inputs. Never count blocked items as finished. A01 is mandatory before every other ID. A02 is required for all code changes. A03 and A04 can proceed independently after A02.
5. The IDs are checks, not confirmed defects. Trace the active caller first. If covered, run the focused test and record VERIFIED without rewriting it. If missing, reproduce with one failing behavior test, make the smallest change and rerun. Target one production file plus one test at a time. Split larger work into ID.a / ID.b with a concrete next assertion in LAST. The parent stays open until all criteria pass. After two failed attempts at the same symptom, save a short redacted diagnosis and stop. Never weaken a test to get green.
6. No new dependency, model, dataset or SDK change without owner approval including license, size and offline impact. Do not send images, private paths, URIs, addresses, real plate strings, logs containing evidence, keys or weights to a model or Git. Use artificial fixtures only in tests. No fake production readings. Uncertain readings need manual review. Keep Release recognition gated. No automatic penalties or automatic approval.
7. For editable sessions set ACTIVE before work. At end check git diff --check, inspect changed paths including new files, record exact command, counts, failure or NOT RUN, evidence path and residual risk. Append one compact entry to PROGRESS.md if authorized, preserve history. Update only Cursor here. Add a verified ID once, clear ACTIVE on completion or blocking, set LAST to branch/base + evidence + next action. For read-only sessions return the proposed cursor in chat, do not claim persistence. User can paste it at the top or send it with the next prompt. Never declare device success from compilation.
8. Reply in Persian in at most eight lines covering ID, branch, files, change or proof, tests, limits, NEXT and any integrator request. Stop. If a mismatch invalidates a previous result, reopen only affected IDs. No duplicate progress documents.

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

<!-- END RULES -->

## A • نقطهٔ شروع و اولین تست

### A01 | start | تطبیق نسخهٔ محلی

Read-only application audit. Compare HEAD, branch, root PROGRESS.md newest entry, README, protocol and the relevant scope register with actual calls. Search PlateProcessor, PlateSession.record, writeBatch, DEFAULT_BACK_CAMERA and setZoomRatio. Identify active camera and video callers and one test per path. Return paths and lines, current branch permissions, and any divergences. Only roadmap cursor and permitted progress notes may change. Do not redo a repo-wide audit. If on main, give a proposed dedicated worktree command with the actual base and safe new path for the integrator, do not run it. Do not use an older handoff to restart model integration.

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

### B05 | B04 | قالب فارسی

Test passenger ordering, regional digits, incomplete readings and an ambiguous marker with the actual parser. Preserve raw evidence, never guess rare glyphs. Incomplete supported readings require review. Keep unsupported markers explicitly unsupported until labelled examples and mapping are approved. Run IranianYoloTest or actual parser tests.

### B06 | A02 | زمان‌بندی و توقف ویدئو

Trace VideoFrameDecoder, DecodeProgressGuard and PlateProcessor.due. Test timestamps just before and at the current video interval, then cancellation and restart in separate slices. Use presentation timestamps, not wall-clock delays. New sessions cannot inherit old tracks. Verify no late writes after finalization. Check FrameResumeTrackerTest before claiming checkpoint support.

## C • یک عبور، یک رکورد و بهترین تصویر

### C01 | A03 | اتصال درست مشاهده‌ها

In PlateSession.record test same text at distant boxes, two candidates near a crossing, equal timestamps and a backward timestamp separately. Reuse existing distant-box coverage. Never merge by text alone or silently select an ambiguous candidate. Check counts, IDs and observation ownership. Document unresolved split risk without changing timeouts.

### C02 | C01 | حفظ اصلاح کاربر

Using Room test fixtures, save a reading, correct manually and set per-record metadata, then deliver a stronger observation for that same active track if reachable. Reopen through the actual review query. Assert correction, review decision and overrides survive. Inspect VehicleResult and PlateEntry ownership before changing an upsert. If editing is impossible during capture, verify that guard and test persisted re-entry instead.

### C03 | C01 | معیار وضوح مستقل

Check for an existing sharpness scorer first. Add or test a pure bounded scorer on the plate region using existing pixels, e.g. normalized edge energy on a fixed-size luminance sample. Compare a crisp pattern with its blurred copy at equal dimensions. Uniform, tiny and overexposed crops must stay finite and safe. No new library. Record the metric as a heuristic, not model confidence.

### C04 | C03,C02 | تفکیک متن و عکس

Inspect evidence-to-observation relationships. Test a valid high-score reading on a soft frame followed by a sharper compatible frame with slightly lower OCR score. Preserve the strongest valid text and manual edits. Select sharper usable evidence only within the same unambiguous track. Require the frame and crop to originate from one observation and retain provenance for the text. If schema cannot represent both, stop before mixing IDs. Propose the minimal approved migration as C04.a with upgrade and rollback-failure tests. Preserve both old evidence files until the new pair commits.

### C05 | C04 | اتصال به مسیر فعال

Wire the tested policy into M/PlateSession.kt only after checking existing code. Test both arrival orders, a tie and a blurred late frame, one case per slice. Assert stable result ID, no extra entry, preserved manual values and matched image pair. Score only candidate crops. No full-frame history in RAM. Run PlateSessionTest and relevant EvidenceStoreTest.

### C06 | A03 | خرابی هنگام ذخیره

Inject failure on the second image write, then separately on the DB transaction. Reopen DB and private test store. The old pair must remain readable, the failed new pair must leave no dangling references, and a retry must not duplicate a record. Inspect M/EvidenceStore.kt and test cleanup without deleting real files.

### C07 | B01,C05,C06 | DEVICE | مقایسهٔ قبل و بعد

Replay the identical authorized clip against baseline and candidate builds in isolated batches. Compare duplicate counts, missed passages, exact text and sharper usable pairs by blind human choice. Include pauses, fast motion and two plates crossing. If worse, isolate the failing case before tuning. Do not add a vehicle detector or temporal voting without measured need and approval.

## D • بازبینی، دیتابیس و تحویل یک فایل

### D01 | A02 | نسخهٔ واقعی دیتابیس

Find the current Room version, exported schemas and migration tests. Verify the supported previous version upgrades with existing records and image links intact. Check review_status ownership. Do not recreate migration 4→5 if already covered. No destructive migration. Run the database module’s actual test task and record separately any instrumentation still required.

### D02 | D01 | آدرس و تخلف گروهی

Trace the real group editor and repository. With two records in batch A and one in B, set address and violation type once on A. Verify both A entries inherit values and B stays unchanged after reopen. If a UI path is missing, implement only the smallest assigned piece and request integrator wiring separately.

### D03 | D02 | ویرایش موردی

Override only the address of A1 and only the violation of A2. Change group defaults. Assert explicit fields survive while inherited fields follow the group. Verify reset-to-default and distinguish blank from inherited according to the agreed semantics. Use actual persisted queries. Test plate text correction independently.

### D04 | D03 | بازبینی فارسی

Check the active review screen in RTL. Correct one plate, reject another, leave one pending. Reopen and verify status, digit order, letter position, readable image pair and validation feedback. Never auto-approve after editing. Use T/ui/ReviewExportIntegrationTest.kt where applicable and track device visuals in R01.

### D05 | D03 | خروجی یک‌فایلی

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

### Q01 | A02 | تعریف سنجه‌ها

Inspect benchmark/ and data-collection/ first. Reuse existing harness. Add only missing metric tests with synthetic IDs. Define a passage as one annotated continuous appearance. Match predictions one-to-one using time and location before comparing text. Additional records for that passage are duplicates. Report missed passages, duplicates, unmatched predictions and review count separately. Anonymous aggregate results only.

### Q02 | Q01,B01,C07 | DEVICE | ارزیابی روز و شب

Use owner-authorized held-out footage, disjoint from tuning. Count N eligible passages, M matched, X full normalized exact matches before manual correction, D extra duplicate records. Report M/N, X/N, X/M and D/N with counts, N/A on zero denominators. Break down by lighting, motion, occlusion and source. Report unsupported markers separately. Do not invent accuracy, targets or clearance.

### Q03 | E02,Q01 | DEVICE | پایداری

Compare same-device runs using equal durations and resolution. Record warm-up, sample count, p50/p95 processing time, dropped frames, peak memory, battery change, thermal status and crashes. Separate camera and video. Start with a proposed 10-minute run, report actual duration. Fix only one measured bottleneck per follow-up and rerun the same scenario.

### Q04 | A04 | حفاظت از داده و نسخهٔ انتشار

Inspect logs, release variant, demo gating, backup policy, model storage and export destinations. Verify no real evidence in logs, screenshots for CI, source control or network inference. Run relevant ReleaseScopeTest and DemoScopeTest. Inspect NOTICE and model license evidence. Keep rights unresolved until documented. Never unlock Release from a green unit test.

### R01 | B02,B05,B06,C07,D04,D06,D07,E02,Q02,Q03,Q04 | DEVICE | پذیرش نسخهٔ گوشی

Run a fresh authorized video and phone-camera capture through real review, correction, app restart and ZIP. Validate the workbook and photos offline. Run relevant integration checks, Debug build, test and lint per current CI in separate slices. Record build ID, commands, actual results and outstanding risks. Without E06 call it phone/video candidate only. Do not publish.

### R02 | R01,E06 | OWNER | پذیرش نهایی

Require evidence for all required tickets, supported external device list, approved accuracy and performance targets, model and distribution rights, documented operator review and explicit release approval. If any gate is missing report NO-GO and the exact missing evidence. This ticket produces a decision report only. Signing, enabling inference in Release and publishing require a separate owner instruction.

## Phone checklist | آزمایش با گوشی

1. نسخهٔ Debug را روی دستگاه آزمایشی بدون دادهٔ شخصی اجرا کن. پیش از هر نصب ناسازگار، داده‌های لازم را حفظ کن. بدون مدل، پیش‌نمایش و پیام وضعیت را بررسی کن. نباید رکورد ساختگی ظاهر شود.
2. یک فایل نامعتبر و سپس مدل مجاز منطبق با نسخه را از انتخابگر محلی امتحان کن. اگر پیش‌نمایش روشن بوده، دوربین را متوقف و دوباره شروع کن. به‌هیچ‌وجه بررسی مدل را غیرفعال نکن.
3. در حالت هواپیما یک ویدئوی کوتاه مجاز با تعداد عبور معلوم اجرا کن. تعداد عبور، رکورد، تکرار، خوانش درست و موارد جاافتاده را ثبت کن. تصویر و متن واقعی را برای ایجنت نفرست.
4. روی دوربین گوشی زوم، چرخش، خروج و بازگشت را بیازما. آدرس و تخلف گروه را تعیین کن، یک مورد را تغییر بده، برنامه را دوباره باز کن و مقادیر را بررسی کن.
5. ZIP انتخابی را در مقصد محلی ذخیره کن. فایل اکسل داخل آن را باز کن. متن، آدرس، تخلف و عکس‌های هر ردیف را با همان رکورد تطبیق بده. آزمایش دوربین خارجی را جداگانه ثبت کن.

## Resume | ادامه پس از وقفه

```text
Read the Cursor and rules in KILO_ROADMAP.md. Check the current diff before editing. Resume ACTIVE if set, otherwise execute NEXT. Do not repeat a verified task. If permissions or hardware are missing, record the blocker and name the next independent ID. Persian report. Stop after one slice.
```

If Cursor is read-only, append the latest returned state to this prompt. Example format only, never evidence of a test run.

```text
ID | branch + base | paths | assertion | command + count | PASS / FAIL / BLOCKED / NOT RUN | next ID
```

## حدود این برنامه و منابع

مبنای برنامه، نمای بررسی‌شده از شاخهٔ main و یادداشت یکپارچه‌سازی ۲۸ دسامبر ۲۰۲۶ است. بخش قدیمی AGENT_HANDOFF.md وضعیت پیش از اتصال مدل را شرح می‌دهد. برای تشخیص وضعیت فعلی، کد و تست نسخهٔ محلی را بررسی کن و محدودیت‌های مالکیت فایل‌ها را رعایت کن. شماره‌ها ترتیب بررسی‌اند و نشان نمی‌دهند که همهٔ قابلیت‌ها خراب‌اند. A03 و C03 نمونهٔ کار کوچک‌اند. ارتقای مدل، تشخیص کل خودرو، رأی‌گیری زمانی حروف، دوربین شبکه‌ای و بازنویسی معماری در اجرای پیش‌فرض نیستند. ردیابی پلاک تضمین شناسایی یکتای خودرو نمی‌دهد.

- [Repository and README](https://github.com/EbiThr30/iran-plate-reader)
- [Integration status](https://github.com/EbiThr30/iran-plate-reader/blob/main/PROGRESS.md)
- [Ownership and verification](https://github.com/EbiThr30/iran-plate-reader/blob/main/docs/AGENT_PROTOCOL.md)
- [Tracking and persistence](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/main/java/com/example/iranplatereader/app/media/PlateSession.kt)
- [Camera controls](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/main/java/com/example/iranplatereader/app/media/LiveCameraPreview.kt)
- [Existing integration assertions](https://github.com/EbiThr30/iran-plate-reader/blob/main/app/src/test/java/com/example/iranplatereader/app/media/PlateSessionTest.kt)
