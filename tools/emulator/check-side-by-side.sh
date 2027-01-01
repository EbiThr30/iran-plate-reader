#!/usr/bin/env bash
# Disposable hosted CI only. Never inspect a physical device or existing user data.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == "true" ]] || { echo "Hosted CI only."; exit 2; }
ADB="${1:?adb path required}"
TEST_APK="${2:?Pelak Test APK path required}"
SERIAL="emulator-5554"
MAIN="com.example.iranplatereader"
TEST="com.example.iranplatereader.pelaktest"
ACTIVITY="com.example.iranplatereader.app.MainActivity"
MARKER="files/pelak-identity-ci.txt"
[[ "$("$ADB" devices | awk 'NR > 1 && NF { print $1 }')" == "$SERIAL" ]] || { echo "Unexpected device."; exit 2; }
[[ "$("$ADB" -s "$SERIAL" shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || { echo "Not a disposable emulator."; exit 2; }
[[ -f "$TEST_APK" ]] || { echo "Missing Pelak Test APK."; exit 2; }

package_path() { "$ADB" -s "$SERIAL" shell pm path "$1" | tr -d '\r'; }
# The production debug APK has already been installed and fully instrumented.
[[ "$(package_path "$MAIN")" == package:* ]]
if "$ADB" -s "$SERIAL" shell pm list packages "$TEST" | tr -d '\r' | grep -Fxq "package:$TEST"; then
  echo "Unexpected pre-existing test package."; exit 2
fi

write_marker() {
  # Package, directory and marker contents are fixed CI constants, not operator data.
  "$ADB" -s "$SERIAL" shell "run-as $1 sh -c 'mkdir -p files && printf %s $2 > $MARKER'"
}
read_marker() { "$ADB" -s "$SERIAL" exec-out run-as "$1" cat "$MARKER"; }
app_uid() { "$ADB" -s "$SERIAL" shell run-as "$1" id -u | tr -d '\r'; }
launch() {
  local package="$1" result
  result="$(timeout 30 "$ADB" -s "$SERIAL" shell am start -W -n "$package/$ACTIVITY" | tr -d '\r')"
  printf '%s\n' "$result"
  grep -q '^Status: ok$' <<< "$result"
  # A reported successful launch is insufficient if the process immediately exits.
  sleep 1
  [[ -n "$("$ADB" -s "$SERIAL" shell pidof "$package" | tr -d '\r')" ]]
}

write_marker "$MAIN" MAIN_PRIVATE_FIXTURE
[[ "$(read_marker "$MAIN")" == "MAIN_PRIVATE_FIXTURE" ]]
"$ADB" -s "$SERIAL" install -t "$TEST_APK"
[[ "$(package_path "$MAIN")" == package:* && "$(package_path "$TEST")" == package:* ]]
# Installing the sibling did not replace production's package or its private sandbox.
[[ "$(read_marker "$MAIN")" == "MAIN_PRIVATE_FIXTURE" ]]
"$ADB" -s "$SERIAL" shell "run-as $TEST sh -c 'test ! -e $MARKER'"
write_marker "$TEST" TEST_PRIVATE_FIXTURE
MAIN_UID="$(app_uid "$MAIN")"
TEST_UID="$(app_uid "$TEST")"
[[ "$MAIN_UID" =~ ^[0-9]+$ && "$TEST_UID" =~ ^[0-9]+$ && "$MAIN_UID" != "$TEST_UID" ]]
[[ "$(read_marker "$MAIN")" == "MAIN_PRIVATE_FIXTURE" && "$(read_marker "$TEST")" == "TEST_PRIVATE_FIXTURE" ]]
launch "$MAIN"
launch "$TEST"

# Same-signature, same-version replacement using Android package manager's update path.
# This is not a guarantee of signature compatibility with an arbitrary legacy APK.
"$ADB" -s "$SERIAL" install -r -t "$TEST_APK"
[[ "$(package_path "$MAIN")" == package:* && "$(package_path "$TEST")" == package:* ]]
[[ "$(app_uid "$MAIN")" == "$MAIN_UID" && "$(app_uid "$TEST")" == "$TEST_UID" ]]
[[ "$(read_marker "$MAIN")" == "MAIN_PRIVATE_FIXTURE" && "$(read_marker "$TEST")" == "TEST_PRIVATE_FIXTURE" ]]
launch "$TEST"
# Only remove the two synthetic marker files from this isolated disposable emulator.
"$ADB" -s "$SERIAL" shell run-as "$MAIN" rm "$MARKER"
"$ADB" -s "$SERIAL" shell run-as "$TEST" rm "$MARKER"
"$ADB" -s "$SERIAL" shell am force-stop "$TEST"
"$ADB" -s "$SERIAL" shell am force-stop "$MAIN"
echo "Side-by-side PASS: main and Pelak Test installed/launched, distinct app UIDs and private markers retained after test reinstall."
