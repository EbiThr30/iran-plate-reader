"""Owner-local Pelak Test verification with optional read-only device sampling.

python tools/check_pelak_offline.py Pelak-Test-Offline.apk
Append --samples 30 while running a local video on one USB phone.
Requires Python 3.11+, Android SDK build-tools 36.0.0, ANDROID_HOME and (for sampling)
platform-tools. Does not install, stop, clear, or export application data.
A valid signature alone cannot establish signer trust. Compare the printed
digests with the original build receipt or supply --expected-sha256.
"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import zipfile

PACKAGE = "com.example.iranplatereader.pelaktest"
PINS = {
    "assets/models/plate_yolo_fallback.onnx":
        (12265080, "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af"),
    "assets/models/ocr_crnn.onnx":
        (10452525, "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e"),
}


def run(*args):
    return subprocess.check_output(args, text=True, timeout=90, encoding="utf-8")


def check_models(path):
    with zipfile.ZipFile(path) as apk:
        names = [name for name in apk.namelist()
                 if name.lower().endswith(".onnx") or name.startswith("assets/models/")]
        if sorted(names) != sorted(PINS):
            raise ValueError("Unexpected or missing model entries")
        for name, (size, pin) in PINS.items():
            if apk.getinfo(name).file_size != size or hashlib.sha256(apk.read(name)).hexdigest() != pin:
                raise ValueError("Model mismatch: " + name)


def sample(adb, digest, count):
    def shell(*args):
        return run(adb, "shell", *args).strip()

    paths = shell("pm", "path", PACKAGE).splitlines()
    if len(paths) != 1 or not re.fullmatch(r"package:/[a-zA-Z0-9._~=/+-]+/base.apk", paths[0]):
        raise ValueError("Expected one installed Pelak Test APK")
    if shell("sha256sum", paths[0][8:]).split()[0] != digest:
        raise ValueError("Installed APK differs from input")
    print("Device:", shell("getprop", "ro.product.model"), "API", shell("getprop", "ro.build.version.sdk"))
    pid = shell("pidof", PACKAGE)
    if not pid.isdigit():
        raise ValueError("Open Pelak Test first")
    values = []
    for i in range(count):
        if i:
            time.sleep(1)
        if shell("pidof", PACKAGE) != pid:
            raise ValueError("Process changed during sampling")
        report = shell("dumpsys", "meminfo", pid)
        match = re.search(r"TOTAL PSS:\s*(\d+)", report) or re.search(r"(?m)^\s*TOTAL\s+(\d+)", report)
        if not match:
            raise ValueError("Unsupported Android meminfo output")
        values.append(int(match[1]))
    print("PSS KiB samples:", len(values), "sampled peak:", max(values), "mean:", round(sum(values)/count))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--expected-sha256")
    parser.add_argument("--samples", type=int, default=0)
    args = parser.parse_args()
    if not 0 <= args.samples <= 3600:
        parser.error("Use 0 to 3600 samples")
    sdk = Path(os.environ["ANDROID_HOME"])
    bt = sdk / "build-tools" / "36.0.0"
    exe = ".exe" if os.name == "nt" else ""
    with args.apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if args.expected_sha256 and args.expected_sha256.lower() != digest:
        raise ValueError("Unexpected APK digest")
    print("APK SHA-256:", digest)
    # Use Java directly so paths are never passed to cmd.exe via apksigner.bat.
    print(run("java", "-jar", bt / "lib/apksigner.jar", "verify", "--print-certs", args.apk.resolve()))
    subprocess.run([sys.executable, Path(__file__).with_name("check_apk_identity.py"),
                    "--apk", args.apk, "--aapt", bt / ("aapt" + exe), "--identity", "pelak-test"],
                   check=True, timeout=60)
    check_models(args.apk)
    print("Both pinned Platrix files verified. Android inference and accuracy remain unmeasured.")
    if args.samples:
        sample(sdk / "platform-tools" / ("adb" + exe), digest, args.samples)


if __name__ == "__main__":
    main()
