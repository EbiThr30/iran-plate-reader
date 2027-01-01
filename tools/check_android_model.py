"""Check the model contract and APK contents (weight-free by default).

No model weights are downloaded, loaded or published by this check.
"""
from argparse import ArgumentParser
import hashlib
import os
import json
import re
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
PIN = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"
WEIGHTS = {".onnx", ".pt", ".pth", ".tflite", ".h5", ".pb", ".ort", ".safetensors", ".ckpt", ".torchscript"}
# Upstream LFS size recorded in docs/MODEL_CANDIDATES_RESEARCH.md.
LEGACY_BYTES = 12_297_320
LEGACY_ASSET = "assets/lpi-model/iran-640.onnx"
PLATRIX = {
    "assets/models/plate_yolo_fallback.onnx": (12265080, "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af"),
    "assets/models/ocr_crnn.onnx": (10452525, "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e"),
}
ALLOWED_APK_ASSETS = {
    "assets/licenses/vazirmatn-ofl.txt",
    "assets/dexopt/baseline.prof",
    "assets/dexopt/baseline.profm",
}
MAX_MODEL_BYTES = 16_000_000
HOSTED_ENV_MARKERS = {"CI", "GITHUB_ACTIONS", "GITHUB_RUN_ID", "GITLAB_CI", "JENKINS_URL",
                      "TF_BUILD", "BUILD_BUILDID", "TEAMCITY_VERSION", "CIRCLECI", "CODEX_CI"}
NATIVE = {"libonnxruntime.so", "libonnxruntime4j_jni.so"}
LABEL_MANIFEST = Path("model-assets/labels/data.yaml")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def label_manifest_names(path):
    """Strictly parse the small labels-only YAML subset; never allow dataset paths."""
    require(path.is_file() and path.stat().st_size <= 4096, "Missing or oversized label manifest")
    text = path.read_text(encoding="utf-8")
    require(f"# SHA-256: {PIN}" in text.splitlines(), "Label manifest pin mismatch")
    lines = [line for line in text.splitlines() if line.strip() and not line.startswith("#")]
    require(lines[:2] == ["nc: 41", "names:"], "Invalid label manifest header")
    names = []
    for i, line in enumerate(lines[2:]):
        match = re.fullmatch(r'  (\d+): ("[A-Za-z0-9]+")', line)
        require(match is not None and int(match.group(1)) == i, "Invalid label class ID or name")
        names.append(json.loads(match.group(2)))
    require(len(names) == len(set(names)) == 41 and names[0] == "plate", "Label class count or duplicates")
    return names


def check_sources(root):
    model = (root / "app/src/main/java/com/example/iranplatereader/app/media/LocalModel.kt").read_text(encoding="utf-8")
    gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
    bundled = (root / "app/src/main/java/com/example/iranplatereader/app/media/BundledModels.kt").read_text(encoding="utf-8")
    notice = (root / "NOTICE").read_text(encoding="utf-8").splitlines()
    for asset, (size, pin) in PLATRIX.items():
        require([line for line in notice if line.endswith(" " + asset)] == [f"{pin} {size} {asset}"],
                f"NOTICE contract mismatch: {asset}")
        name = PurePosixPath(asset).name
        require(f'"{name}" to "{pin}"' in gradle, f"Gradle pin mismatch: {asset}")
        require(f'PinnedAsset("{name}", {size}, "{pin}")' in " ".join(bundled.split()),
                f"Runtime contract mismatch: {asset}")
    require(f'const val DIGEST = "{PIN}"' in model, "Runtime pin changed")
    require(f'val pinnedModelSha256 = "{PIN}"' in gradle, "Gradle pin changed")
    require("MODEL_RIGHTS_REVIEWED = true" in model, "Check the owner activation decision")
    require("val modelRightsReviewed = true" in gradle, "Gradle and runtime activation must agree")
    require((root / "model-assets/manifest.json").is_file(), "Missing model-assets manifest")
    names = label_manifest_names(root / LABEL_MANIFEST)
    decoder = (root / "app/src/main/java/com/example/iranplatereader/app/media/IranianYolo.kt").read_text(encoding="utf-8")
    match = re.search(r"private val classNames = listOf\((.*?)\)", decoder, re.DOTALL)
    require(match is not None and re.findall(r'"([A-Za-z0-9]+)"', match.group(1)) == names,
            "Decoder class IDs do not match model label manifest")
    for path in root.rglob("*"):
        rel = path.relative_to(root)
        if not path.is_file():
            continue
        # Also check source assets with names such as assets/build/foo.onnx.
        if {"build", ".git", ".gradle"} & set(rel.parts) and rel.parts[:2] != ("app", "src"):
            continue
        require(path.suffix.lower() not in WEIGHTS, f"Unexpected weights in {rel}")
        if rel.parts[0] == "model-assets":
            require(path.name in {".gitkeep", "manifest.json"} or rel == LABEL_MANIFEST,
                    f"Unexpected model file in {rel}")
        if rel.parts[0] in {"data-collection", "benchmark"}:
            require(path.suffix.lower() not in {".zip", ".tar", ".gz", ".7z"}, f"Dataset archive in {rel}")


def member_sha256(package, info):
    require(not info.is_dir() and 0 < info.file_size <= MAX_MODEL_BYTES, "Invalid private model size")
    digest = hashlib.sha256()
    total = 0
    # Bound actual decompressed bytes, hash the contents and consume the full
    # entry so zipfile also checks its CRC. Never extract the model to disk.
    with package.open(info) as model:
        for block in iter(lambda: model.read(65536), b""):
            total += len(block)
            require(total <= MAX_MODEL_BYTES, "Invalid private model size")
            digest.update(block)
    require(total == info.file_size and total > 0, "Invalid private model size")
    return digest.hexdigest()


def check_apk(apk, *, private_model=False, legacy_model=False):
    """Default to weight-free. Never infer the expected mode from APK contents."""
    require(not (private_model and legacy_model), "Conflicting model modes")
    expected = PLATRIX if private_model else ({LEGACY_ASSET: (None, PIN)} if legacy_model else {})
    with ZipFile(apk) as package:
        names = package.namelist()
        require(len(names) == len(set(names)), "Duplicate APK members")
        for name in names:
            parts = name.removesuffix("/").split("/")
            require(not any(p in {"", ".", ".."} for p in parts) and "\\" not in name,
                    f"Noncanonical APK member: {name!r}")
        files = [PurePosixPath(n) for n in names]
        weight_names = [name for name, path in zip(names, files) if path.suffix.lower() in WEIGHTS]
        if expected:
            missing = sorted(set(expected) - set(weight_names))
            extra = sorted(set(weight_names) - set(expected))
            require(not missing and not extra,
                    f"Private APK must contain only the exact pinned model assets. Missing {missing}, extra {extra}")
        else:
            require(not weight_names, "Unexpected model weights in APK")
        allowed_assets = ALLOWED_APK_ASSETS | set(expected)
        allowed_dirs = {
            str(parent) + "/"
            for asset in allowed_assets
            for parent in PurePosixPath(asset).parents
            if parent != PurePosixPath(".")
        }
        # A renamed copy can use a non-model extension outside assets or even
        # replace an allowlisted asset. Only hash matching uncompressed sizes.
        known = {(LEGACY_BYTES, PIN), *PLATRIX.values()}
        sizes = {size for size, _ in known}
        for info, path in zip(package.infolist(), files):
            if path.parts[:1] == ("assets",):
                require(info.filename in (allowed_dirs if info.is_dir() else allowed_assets),
                        f"Unexpected APK asset: {info.filename}")
            if info.filename not in expected and info.file_size in sizes:
                require((info.file_size, member_sha256(package, info)) not in known,
                        f"Unexpected renamed model weights in APK: {info.filename}")
        for asset, (size, pin) in expected.items():
            info = package.getinfo(asset)
            require(size is None or info.file_size == size, f"Invalid private model size: {asset}")
            require(member_sha256(package, info) == pin, f"Private model SHA-256 mismatch: {asset}")
        for abi in ("arm64-v8a", "x86_64"):
            libs = {p.name for p in files if p.parent == PurePosixPath("lib", abi)}
            require(NATIVE <= libs, f"{abi} missing native ONNX libraries: {sorted(NATIVE - libs)}")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path)
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--private-model", action="store_true", help="Require both pinned Platrix assets")
    modes.add_argument("--legacy-model", action="store_true", help="Require the single legacy owner asset")
    args = parser.parse_args()
    owner = args.private_model or args.legacy_model
    if owner and args.apk is None:
        parser.error("Owner modes require --apk")
    if owner and HOSTED_ENV_MARKERS & os.environ.keys():
        parser.error("Private APK verification is permitted only on the owner's local computer")
    check_sources(ROOT)
    print("Source checks passed. Owner installation enabled. No weights or data archives found.")
    if args.apk is not None:
        check_apk(args.apk, private_model=args.private_model, legacy_model=args.legacy_model)
        print("APK includes ONNX Runtime and JNI for arm64-v8a and x86_64.")
        if owner:
            with args.apk.open("rb") as apk:
                digest = hashlib.sha256()
                for block in iter(lambda: apk.read(65536), b""):
                    digest.update(block)
                print(args.apk, apk.tell(), "bytes SHA-256", digest.hexdigest())
            for asset, (size, pin) in (PLATRIX if args.private_model else {LEGACY_ASSET: (None, PIN)}).items():
                print(asset, size if size else "legacy", "SHA-256", pin)
            print("Do not distribute or upload this APK.")
        else:
            print("No plate model bundled.")
    print("These checks do not measure on-device plate recognition.")
