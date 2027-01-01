"""Build and verify a separate owner-local Pelak Test APK from committed source."""
import argparse
from datetime import datetime, timezone
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from urllib.request import urlopen

from check_android_model import HOSTED_ENV_MARKERS, PLATRIX, ROOT, check_sources
from check_apk_identity import check_badging

REVISION = "7684c9c53e82d6a4a97e96798b8262d9b713ab37"
UPSTREAM = f"https://huggingface.co/Dibachain/Platrix/resolve/{REVISION}/"


def read_model(models, name, size, pin):
    """Use only the agreed file names. Never retry a local failure online."""
    if models is None:
        stream = urlopen(UPSTREAM + name, timeout=90)
    else:
        source = models / name
        if source.is_symlink() or not source.is_file():
            raise ValueError(f"Expected regular file for {name}")
        stream = source.open("rb")
    with stream:
        data = stream.read(size + 1)
    if len(data) != size or hashlib.sha256(data).hexdigest() != pin:
        raise ValueError(f"Wrong size or digest for {name}")
    return data


def verify_identity(apk, aapt, apksigner):
    badging = subprocess.check_output([str(aapt), "dump", "badging", str(apk)],
                                      text=True, timeout=30)
    package, label = check_badging(badging, "pelak-test")
    version = re.search(r"^package: .* versionCode='([1-9][0-9]*)' versionName='([^'\r\n]+)'", badging, re.M)
    if not version:
        raise ValueError("Missing APK version information")
    certs = subprocess.check_output([str(apksigner), "verify", "--print-certs", str(apk)],
                                    text=True, timeout=90)
    digests = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", certs, re.M)
    if len(digests) != 1:
        raise ValueError("Expected a single verified signing certificate")
    return (f"APK identity verified: {package} | {label}\n"
            f"versionCode={version[1]} versionName={version[2]}\n"
            f"Signer certificate SHA-256 {digests[0]}\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--download", action="store_true", help="Fetch the pinned pair from Hugging Face")
    parser.add_argument("models", nargs="?", type=Path, help="External directory holding the two ONNX files")
    parser.add_argument("output", type=Path, help="New private output directory outside this checkout")
    args = parser.parse_args()
    if HOSTED_ENV_MARKERS & os.environ.keys():
        parser.error("Private packaging is permitted only on the owner's local computer")
    if args.download == (args.models is not None):
        parser.error("Choose either an external models directory or --download")
    models = args.models.resolve() if args.models else None
    output = args.output.resolve()
    if ((models and models.is_relative_to(ROOT)) or output.is_relative_to(ROOT)
            or output.exists() or args.output.is_symlink() or not output.parent.is_dir()):
        parser.error("Use external paths and a new output directory under an existing private folder")
    if not os.environ.get("ANDROID_HOME"):
        parser.error("Set ANDROID_HOME to the Android SDK")
    build_tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0"
    aapt = build_tools / ("aapt.exe" if os.name == "nt" else "aapt")
    apksigner = build_tools / ("apksigner.bat" if os.name == "nt" else "apksigner")
    if not aapt.is_file() or not apksigner.is_file():
        parser.error("Install build-tools 36.0.0 in ANDROID_HOME")
    check_sources(ROOT)
    subprocess.run(["git", "diff", "--exit-code", "--quiet", "HEAD"], cwd=ROOT, check=True)
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    with tempfile.TemporaryDirectory(dir=output.parent) as temp:
        work = Path(temp) / "source"
        subprocess.run(["git", "clone", "--local", "--no-hardlinks", str(ROOT), str(work)], check=True)
        subprocess.run(["git", "checkout", "--detach", revision], cwd=work, check=True)
        for asset, (size, pin) in PLATRIX.items():
            target = work / "app/src/main" / asset
            try:
                data = read_model(models, target.name, size, pin)
            except (OSError, ValueError) as exc:
                parser.error(f"Cannot verify {target.name} ({type(exc).__name__})")
            target.parent.mkdir(parents=True, exist_ok=True)
            with target.open("xb") as stream:
                stream.write(data)
        wrapper = work / ("gradlew.bat" if os.name == "nt" else "gradlew")
        subprocess.run([str(wrapper), "--no-daemon", "--no-build-cache", "--no-configuration-cache",
                        "--no-scan", ":app:assemblePelakTest"], cwd=work, check=True)
        apk = work / "app/build/outputs/apk/pelakTest/app-pelakTest.apk"
        identity = verify_identity(apk, aapt, apksigner)
        # Run from the original, weight-free tree so its source gates still apply.
        report = subprocess.check_output([sys.executable, str(ROOT / "tools/check_android_model.py"),
                                          "--private-model", "--apk", str(apk)], text=True)
        verified = Path(temp) / "verified"
        verified.mkdir(mode=0o700)
        final = output / "owner-platrix.apk"
        apk.rename(verified / final.name)
        receipt = (f"{revision}\nVerified UTC {datetime.now(timezone.utc).isoformat()}\n"
                   f"Platrix revision {REVISION}\n" + identity + report.replace(str(apk), str(final)))
        (verified / "verification.txt").write_text(receipt, encoding="utf-8")
        verified.rename(output)
        print(receipt)


if __name__ == "__main__":
    main()
