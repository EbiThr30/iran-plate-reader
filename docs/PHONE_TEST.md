# Manual phone acceptance — NOT MEASURED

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
