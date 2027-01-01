"""Verify actual Android package ID, default launcher label, and launchable activity using aapt.

No APK installation, model loading, or device access is performed.
"""
from argparse import ArgumentParser
from pathlib import Path
import re
import subprocess

MAIN_PACKAGE = "com.example.iranplatereader"
TEST_PACKAGE = MAIN_PACKAGE + ".pelaktest"
ACTIVITY = "com.example.iranplatereader.app.MainActivity"
IDENTITIES = {"main": (MAIN_PACKAGE, "Iranian Plate Reader"), "pelak-test": (TEST_PACKAGE, "Pelak Test")}


def check_badging(output, identity):
    package, label = IDENTITIES[identity]
    lines = output.splitlines()
    packages = [m.group(1) for line in lines if (m := re.match(r"^package: name='([^']+)'(?:\s|$)", line))]
    labels = [m.group(1) for line in lines if (m := re.fullmatch(r"application-label:'([^']*)'", line))]
    launcher_lines = [line for line in lines if line.startswith("launchable-activity:")]
    launchers = [m for line in launcher_lines if (m := re.match(r"^launchable-activity:\s+name='([^']+)'\s+label='([^']*)'(?:\s|$)", line))]
    if packages != [package]:
        raise ValueError(f"APK package ID does not match expected {package}")
    if labels != [label]:
        raise ValueError(f"APK default application label does not match expected {label}")
    # Activity-specific label may be empty (inherit application label) or identical.
    if len(launcher_lines) != 1 or len(launchers) != 1 or launchers[0].group(1) != ACTIVITY or launchers[0].group(2) not in ("", label):
        raise ValueError("APK launcher activity or label is unexpected")
    return package, label


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--aapt", type=Path, required=True, help="Android build-tools aapt/aapt.exe")
    parser.add_argument("--identity", choices=tuple(IDENTITIES), required=True)
    args = parser.parse_args()
    if not args.apk.is_file() or not args.aapt.is_file():
        parser.error("Expected existing APK and Android build-tools aapt executable")
    result = subprocess.run([str(args.aapt.resolve()), "dump", "badging", str(args.apk.resolve())],
                            capture_output=True, text=True, check=True, timeout=30)
    package, label = check_badging(result.stdout, args.identity)
    print(f"APK identity verified: {package} | {label} | {ACTIVITY}")


if __name__ == "__main__":
    main()
