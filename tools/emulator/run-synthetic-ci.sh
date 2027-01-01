#!/usr/bin/env bash
# A disposable GitHub-hosted runner only. Never connect to a real device.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == "true" ]] || { echo "Hosted CI only."; exit 2; }
[[ -e /dev/kvm ]] || { echo "KVM missing; no Android runtime tests executed."; exit 2; }
SDK="${ANDROID_HOME:?Android SDK required}"
IMAGE="system-images;android-35;google_apis;x86_64"
AVD="lpi-synthetic-ci"
SERIAL="emulator-5554"
APKS="${1:?directory containing app-debug.apk and app-debug-androidTest.apk}"
# Only the disposable hosted VM's KVM is accessed.
if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then
  sudo setfacl -m "u:$(id -un):rw" /dev/kvm
fi
sdkmanager "platform-tools" "emulator" "$IMAGE"
printf 'no\n' | avdmanager create avd --name "$AVD" --package "$IMAGE" --force
ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"
"$ADB" start-server
# Refuse to start alongside any existing device; no actual device is queried.
[[ "$("$ADB" devices | awk 'NR > 1 && NF { print $1 }')" == "" ]] || { echo "Unexpected Android device."; exit 2; }
"$EMULATOR" -avd "$AVD" -port 5554 -no-window -no-audio -no-snapshot -wipe-data \
  -no-boot-anim -gpu swiftshader_indirect -camera-back none -camera-front none > emulator-boot.log 2>&1 &
emu_pid=$!
cleanup() {
  local result=$?
  # Record the disposable emulator's actual window, activity and power state on
  # failure; do not retry failed assertions or dismiss unexpected dialogs.
  if (( result != 0 )); then
    {
      for service in window activity power; do
        echo "=== dumpsys $service ==="
        timeout 10 "$ADB" -s "$SERIAL" shell dumpsys "$service" || true
      done
      echo "=== recent logcat ==="
      timeout 10 "$ADB" -s "$SERIAL" logcat -d -t 2000 || true
    } > emulator-focus-diagnostics.log 2>&1
  fi
  kill "$emu_pid" 2>/dev/null || true
  wait "$emu_pid" 2>/dev/null || true
}
trap cleanup EXIT
timeout 240 "$ADB" -s "$SERIAL" wait-for-device
for attempt in $(seq 1 90); do
  [[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')" == "1" ]] && break
  sleep 2
done
[[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')" == "1" ]] || { echo "Emulator boot timeout."; exit 2; }
[[ "$("$ADB" devices | awk 'NR > 1 && NF { print $1 }')" == "$SERIAL" ]] || { echo "Unexpected devices."; exit 2; }
# Compose semantics interactions need not generate physical input; don't let
# the disposable emulator time out or lock during the full instrumented suite.
# Do not hide unexpected overlays (such as an ANR): the screenshot focus guard
# must continue rejecting them. This changes only the isolated CI emulator.
"$ADB" -s "$SERIAL" shell svc power stayon true
"$ADB" -s "$SERIAL" shell settings put system screen_off_timeout 2147483647
"$ADB" -s "$SERIAL" shell input keyevent KEYCODE_WAKEUP
"$ADB" -s "$SERIAL" shell wm dismiss-keyguard
"$ADB" -s "$SERIAL" shell input keyevent 82
[[ "$("$ADB" -s "$SERIAL" shell settings get system screen_off_timeout | tr -d '\r')" == "2147483647" ]]
[[ "$("$ADB" -s "$SERIAL" shell settings get global stay_on_while_plugged_in | tr -d '\r')" =~ ^[1-9][0-9]*$ ]]
# A bounded power-state check makes a locked/asleep test setup a visible error.
for attempt in $(seq 1 10); do
  POWER_STATE="$("$ADB" -s "$SERIAL" shell dumpsys power)"
  if grep -q 'mWakefulness=Awake' <<< "$POWER_STATE"; then break; fi
  sleep 1
done
grep -q 'mWakefulness=Awake' <<< "$POWER_STATE" || { echo "Emulator did not wake up."; exit 2; }
"$ADB" -s "$SERIAL" install -t "$APKS/app-debug.apk"
"$ADB" -s "$SERIAL" install -t "$APKS/app-debug-androidTest.apk"
# Synthetic assets, Room and a weight-free ONNX operator. Never load owner weights in CI.
CLASSES="com.example.iranplatereader.app.media.OnnxNativeSmokeTest,com.example.iranplatereader.app.media.AbstractVideoFixtureTest,com.example.iranplatereader.app.media.SyntheticV1FlowTest,com.example.iranplatereader.app.media.EvidenceBoundsPersistenceTest,com.example.iranplatereader.app.media.VideoFrameDecoderTest,com.example.iranplatereader.app.media.VideoFrameSourceTest,com.example.iranplatereader.app.media.VideoMetadataReaderTest,com.example.iranplatereader.app.media.VideoImportViewModelTest,com.example.iranplatereader.app.ui.batch.RoomBatchScreenTest,com.example.iranplatereader.app.ui.batch.RoomBatchRepositoryTest,com.example.iranplatereader.app.DemoNavigationTest,com.example.iranplatereader.app.OperationalScreensAuditTest,com.example.iranplatereader.app.ui.export.LocalExportDocumentTest,com.example.iranplatereader.app.ui.batch.DuplicateWorkflowTest"
timeout 600 "$ADB" -s "$SERIAL" shell am instrument -w -r -e class "$CLASSES" \
  com.example.iranplatereader.test/androidx.test.runner.AndroidJUnitRunner | tee instrumentation.log
# Pull only predeclared app-private synthetic screenshots from the isolated emulator.
mkdir -p operational-ui-screenshots
for name in 01-dashboard 02-import 03-import-camera 04-results-empty 05-reports-empty \
  06-history-empty 07-models 08-settings-general 09-settings-processing \
  10-settings-violations-empty 11-settings-violation-added 12-settings-sources \
  13-settings-account-lock 14-about 15-about-license 16-results-fixture \
  17-report-filters 18-review-detail 19-review-edit 20-review-rejected \
  21-light-settings 22-light-dashboard 23-light-import 24-light-reports; do
  "$ADB" -s "$SERIAL" exec-out run-as com.example.iranplatereader cat "files/synthetic-screenshots/$name.png" > "operational-ui-screenshots/$name.png" || true
done
python3 - <<'PYSCREEN'
from pathlib import Path
import hashlib, json, struct
root = Path("operational-ui-screenshots")
items = []
for p in sorted(root.glob("*.png")):
    raw = p.read_bytes()
    if len(raw) >= 24 and raw.startswith(b"\x89PNG\r\n\x1a\n") and raw[12:16] == b"IHDR":
        w, h = struct.unpack(">II", raw[16:24])
        if w and h:
            items.append({"file": p.name, "width": w, "height": h, "sha256": hashlib.sha256(raw).hexdigest()})
            continue
    p.unlink()  # only invalid generated snapshot destinations
(root/"MANIFEST.json").write_text(json.dumps({"scope": "actual disposable Android emulator, empty/synthetic fixture only", "screenshots": items}, indent=2))
assert len(items) == 24, f"Expected 24 actual screenshots, got {len(items)}"
print("Actual emulator screenshots captured:", len(items))
PYSCREEN
# adb can exit zero even when Android reports a failed test.
python3 - <<'PY'
import re
from pathlib import Path
out=Path("instrumentation.log").read_text()
match=re.search(r"^OK \(([1-9][0-9]*) tests?\)\s*$",out,re.MULTILINE)
assert match and int(match.group(1)) >= 48 and "FAILURES!!!" not in out and "INSTRUMENTATION_FAILED" not in out, "Synthetic instrumentation did not pass"
assert "INSTRUMENTATION_STATUS_CODE: -3" not in out and "INSTRUMENTATION_STATUS_CODE: -4" not in out, "Skipped or assumption-failed test"
assert "executesFloatNegationThroughAndroidJni" in out, "ONNX JNI test was not discovered"
assert "class=com.example.iranplatereader.app.ui.export.LocalExportDocumentTest" in out and "test=exportRequestsLocalDestinationWithoutChangingFileTypeOrName" in out, "Local-only destination contract was not exercised"
print("Synthetic instrumentation and ONNX JNI passed:",match.group(1),"tests")
PY
# The test writes measured in-process PSS and elapsed decoder throughput to a
# predeclared app-private report. Do not query or print any operator data.
"$ADB" -s "$SERIAL" exec-out run-as com.example.iranplatereader \
  cat files/synthetic-benchmarks/decoder-ten-minute.json > decoder-ten-minute.json
python3 - <<'PYBENCHMARK'
from pathlib import Path
import json
report = json.loads(Path("decoder-ten-minute.json").read_text())
assert report["delivered_media_frames"] == 6000
assert report["resumed_delivered_frames"] == 5700
assert report["replayed_checkpoint_frames"] == 300
assert report["elapsed_ms_per_delivered_media_frame"] > 0
assert report["app_process_sampled_peak_pss_kib"] > 0
assert report["pss_samples"] == 62
assert report["inference_ms_per_frame"] == "NOT MEASURED"
assert report["physical_phone_peak_ram"] == "NOT MEASURED"
assert report["process_death_recovery"] == "NOT MEASURED"
print("Synthetic emulator decoder benchmark (includes replay, excludes real inference and other processes):")
print(json.dumps(report, indent=2))
PYBENCHMARK

# Library instrumentation is self-contained and uses synthetic databases.
"$ADB" -s "$SERIAL" install -t "$APKS/database.apk"
timeout 180 "$ADB" -s "$SERIAL" shell am instrument -w -r \
  com.example.iranplatereader.core.database.test/androidx.test.runner.AndroidJUnitRunner | tee migrations.log
grep -Eq '^OK .*tests?' migrations.log
grep -q 'PlateReaderDatabaseMigrationTest' migrations.log
grep -q 'ObservationOwnershipTest' migrations.log
if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_STATUS_CODE: -(3|4)' migrations.log; then exit 1; fi

# Verify ordinary weight-free Pelak Test alongside the fully tested main debug package.
# Both are signed by CI debug signing; no physical device or owner model is involved.
bash tools/emulator/check-side-by-side.sh "$ADB" "$APKS/app-pelakTest.apk" | tee side-by-side.log
