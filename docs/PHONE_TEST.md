# Manual phone acceptance — NOT MEASURED

Current restricted test binary: [CI #120 emulator-verified debug APK](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18272706476). Tested source `e42d27a12f5a905c6d5b3705a02e07d490078fcb`; raw APK SHA-256 `96087d54a11fe829898d2a41480323eeb04cbf0d7958afb9b0bb86829f2373e7`. This is not a measured physical-phone result. Use the same binary and record the actual hash; do not substitute the differently built host APK.

Do not replace an installed app with a different signature, uninstall or delete
operator records. Install the explicitly delivered debug APK on an authorized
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
   controls are absent or explicitly labeled. Real model stays absent/blocked.
5. Check Review, Report, History, filters, selected count, disabled ZIP when
   no eligible data; do not invent an actual record from a synthetic decode-only
   fixture. The separate instrumented synthetic Room test verifies manual
   edits, rejection/reopen and evidence/export gating without real images.
6. For 10-minute nonidentifying synthetic video, record complete decode status,
   time, peak RAM measurement method and whether process interruption loses
   progress. Do not call decode time "model inference". Mark unmeasured values.
7. Only after LICENSE_DECISION clearance and separate owner-approved controlled
   validation, run the real-model acceptance plan using staged nonidentifying
   test cards and independently reviewed outcomes, then apply the P6 metrics.
   Do not capture or process public street footage here.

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
| J | بیشتر → مدیریت مدل | Model absent/blocked and status explicit; do not select unapproved file. |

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

No inference measurements should be made or reported for this model-blocked
build. The separate synthetic condition-bucket smoke test in
`benchmark/scripts/evaluate_synthetic_frames.py` only evaluates invented
marker outcomes and supplied mock timings; no handset or model is involved.
