# Manual phone acceptance — NOT MEASURED

Do not replace an installed app with a different signature, uninstall or delete
operator records. For side-by-side testing use the weight-free `Pelak Test` identity
([package and commands](PELAK_TEST_APK.md)); its model is independently installed via
the local picker. An explicit [owner-local private Pelak Test alternative](PRIVATE_DEBUG_APK.md)
can contain the exact pinned asset, but is not the normal weight-free CI fixture and
must never be distributed. A prior main or differently signed app remains untouched. Install the explicitly delivered debug APK on an authorized
test device only; keep it offline. No actual plate data, personal images,
identifiers, GPS or unapproved model required for this procedure. Use the
provided six abstract silent test clips (test source set), including the
60-second fixture. For long-media lifecycle testing, use a 10-minute
nonidentifying synthetic/blank clip.

1. Open the app; dashboard must read local counters and truthfully state
   offline/model/location availability. Open each operational menu; verify
   the Persian RTL layout at normal and large text sizes, light/dark theme,
   and orientation change.
2. In Input choose a synthetic video via the Android file picker. Confirm
   metadata and duration. Start decoding, observe progress, pause, resume,
   cancel; pick a different file and test a locally generated invalid file.
   Test interruption/return and, only on the disposable device, process-kill
   recovery. Record whether any progress resets or duplicate groups appear.
3. On the safe test device, deny camera permission; verify understandable
   error and no collection. If permission is later granted, explicitly start
   a preview pointed only at a blank controlled scene, stop and leave the
   page; verify no background preview/collection. No external camera or GPS.
4. Check settings: theme choices, sampling and evidence resolution choices,
   and their documented session/persistence behavior. Verify unsupported
   controls are absent or explicitly labeled. If a user-provided model is installed, the model screen checks the digest and runs a blank frame off the UI thread. No model is bundled.
5. Check Review, Report, History, filters, selected count, disabled ZIP when
   no eligible data; do not invent an actual record from a synthetic decode-only
   fixture. The separate instrumented synthetic Room test verifies manual
   edits, rejection/reopen and evidence/export gating without real images.
6. For 10-minute nonidentifying synthetic video, record complete decode status,
   time, peak RAM measurement method and whether process interruption loses
   progress. Do not call decode time "model inference". Mark unmeasured values.
7. Under the signed owner risk acceptance, the owner may run the real-model acceptance plan for personal devices and must record that accuracy remains NOT MEASURED until independently validated. Do not capture or process public street footage here.

Record exact APK SHA, Git commit, device/OS, test date, expected vs actual
outcome, failure/screenshot references (no private details). Current physical
phone, 10-minute decode, actual inference latency/RAM, and accuracy results:
**NOT MEASURED**.

## Exact UI path and results record (synthetic only)

On the test-only phone, first copy a nonidentifying blank or abstract clip to
a local folder. Take no photographs of real vehicles, roads, or people. Do not
change a production device's installation or data. No model file is needed.

| Step | Tap / action | Expected, not observed |
|---|---|---|
| A | Launch app → خانه → شروع نوبت • دوربین یا ویدئو | ورودی opens with decode-only/model-missing notice; counts are factual. |
| B | انتخاب فایل ویدئو → choose the local synthetic clip | File format, resolution, rotation and duration appear. |
| C | شروع رمزگشایی فریم‌ها → توقف موقت → ادامه | Counter advances; pause/continue stable, correct source timestamp shown. No claim of recognition. |
| D | لغو → انتخاب فایل ویدئو → choose the blank 10-minute clip → شروع رمزگشایی فریم‌ها | Decode runs safely; finish state records actual elapsed time/counters. |
| E | During another blank-clip run, use Android system app info → Force stop **only on disposable test device** → relaunch → ورودی | Inspect whether checkpoint restored, how much re-decoding occurs, whether groups duplicate; do not assume recovery without loss. |
| F | ورودی → شروع دوربین موبایل → deny permission | Understandable denial and no preview/collection. |
| G | If later granting permission on test device: point at blank wall → شروع دوربین موبایل → توقف دوربین → خانه | Preview stops on action and on navigation, no background capture. |
| H | بازبینی → بیشتر → گزارش و خروجی → تاریخچه | Empty or valid local test group state; ZIP disabled when no eligible records. |
| I | بیشتر → تنظیمات → inspect sampling, evidence size, themes, light/dark schedule | Choices are explicit; record session/persistence behavior and unsupported settings. |
| J | بیشتر → مدیریت مدل | Without weights expect «فقط پیش‌نمایش». A bad digest must never report success. With the pinned personal model expect «اجرای مدل تأیید شد» only after a successful blank-frame run. |

For a new run, copy this blank record locally. Use `PASS`, `FAIL`,
or `NOT MEASURED` with expected and observed details; do not fill blanks
from previous emulator or synthetic fixture results.

- Git commit: NOT MEASURED
- APK SHA-256: NOT MEASURED
- Test date, device model, Android OS, app/runtime build: NOT MEASURED
- Fixture type and duration, input settings, source fps/resolution: NOT MEASURED
- A–J outcomes (one line apiece): NOT MEASURED
- Decode-only wall time and frame count, dropped/error frames: NOT MEASURED
- 10-minute decode completion, recovery/checkpoint observations: NOT MEASURED
- Actual app inference ms/frame (scope and timing method): NOT MEASURED
- Actual device peak RAM in MiB (metric e.g., process PSS and sampling method): NOT MEASURED
- Actual model/plate recall, exact accuracy, character error rate: NOT MEASURED
- Condition buckets (motion blur, low light, steep angle) verified against
  approved independently annotated test cases: NOT MEASURED
- Failures and nonidentifying reproduction/evidence references: NOT MEASURED

No inference measurements should be made or reported for the synthetic/decode-only procedure; real inference is NOT MEASURED. The separate synthetic condition-bucket smoke test in
`benchmark/scripts/evaluate_synthetic_frames.py` only evaluates invented
marker outcomes and supplied mock timings; no handset or model is involved.


## Samsung S21 controlled engineering addendum — NOT MEASURED

- Record exact APK SHA-256, Git SHA, app version, device and Android OS, fixture filename/format/duration and settings. Use airplane mode on an authorized disposable test handset. Do not replace a differently signed app or clear data.
- Uninterrupted run: select an abstract/blank ten-minute clip and time wall-clock from Start to terminal completion; record source duration, displayed decoded frame/error counts, and any temperature warning shown. Optional authorized USB debugging: sample application process PSS using Android's memory reporting every 5–10 seconds, note interval and sample count, and report largest sampled TOTAL PSS (KiB / 1024 = MiB). This is a sampled peak, not total-device RAM; without permission or sampling write NOT MEASURED. No inference here.
- Separate interrupted run: at approximate midpoint record source timestamp, Force stop through Android App info only on disposable device, relaunch and resume/complete. Record actual observed checkpoint/replay and any duplicates. Do not combine with uninterrupted timing or assume successful recovery.
- UI: high brightness/bright light, light/dark theme, normal and 2x font, portrait/landscape (compact window if available); verify readable RTL text, reachable controls, unclipped messages. With pre-existing nonidentifying synthetic test records only, inspect explicit export selection, cancel destination and independently reopen existing CSV/XLSX/ZIP outputs as applicable; if no eligible records exist, confirm disabled output and mark positive case NOT MEASURED. No generated real identifiers or automatic collection.

Result template (copy for each run): APK/OS/date | fixture/format | uninterrupted/interrupted | elapsed / frames / errors | PSS metric / interval / sample count / peak | checkpoint/replay/duplicate behavior | brightness/theme/font/orientation | expected / observed / PASS/FAIL/NOT MEASURED | nonidentifying screenshot/error reference. All physical-device values remain NOT MEASURED until actually tested.
