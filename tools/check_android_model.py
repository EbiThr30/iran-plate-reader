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
PRIVATE_MODEL_ASSET = "assets/lpi-model/iran-640.onnx"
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


def check_apk(apk, *, private_model=False):
    """Private mode admits exactly the pinned asset; all normal APK checks reject weights."""
    with ZipFile(apk) as package:
        names = package.namelist()
        require(len(names) == len(set(names)), "Duplicate APK members")
        files = [PurePosixPath(n) for n in names]
        weight_names = [name for name, path in zip(names, files) if path.suffix.lower() in WEIGHTS]
        if private_model:
            require(weight_names == [PRIVATE_MODEL_ASSET], "Private APK must contain only the exact pinned model asset")
        else:
            require(not weight_names, "Unexpected model weights in APK")
        allowed_assets = ALLOWED_APK_ASSETS | ({PRIVATE_MODEL_ASSET} if private_model else set())
        allowed_dirs = {
            str(parent) + "/"
            for asset in allowed_assets
            for parent in PurePosixPath(asset).parents
            if parent != PurePosixPath(".")
        }
        for info, path in zip(package.infolist(), files):
            if path.parts[:1] == ("assets",):
                require(info.filename in (allowed_dirs if info.is_dir() else allowed_assets),
                        f"Unexpected APK asset: {info.filename}")
        if private_model:
            info = package.getinfo(PRIVATE_MODEL_ASSET)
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
            require(digest.hexdigest() == PIN, "Private model SHA-256 does not match the pinned candidate")
        for abi in ("arm64-v8a", "x86_64"):
            libs = {p.name for p in files if p.parent == PurePosixPath("lib", abi)}
            require(NATIVE <= libs, f"{abi} missing native ONNX libraries: {sorted(NATIVE - libs)}")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--private-model", action="store_true", help="Owner-local private debug APK only; require pinned bundled asset")
    args = parser.parse_args()
    if args.private_model and args.apk is None:
        parser.error("--private-model requires --apk")
    if args.private_model and HOSTED_ENV_MARKERS & os.environ.keys():
        parser.error("Private APK verification is permitted only on the owner's local computer")
    check_sources(ROOT)
    print("Source checks passed. Owner installation enabled. No weights or data archives found.")
    if args.apk is not None:
        check_apk(args.apk, private_model=args.private_model)
        print("APK includes ONNX Runtime and JNI for arm64-v8a and x86_64.")
        if args.private_model:
            print(f"Private owner-only model asset verified: {PRIVATE_MODEL_ASSET}; SHA-256 {PIN}.")
            print("Do not distribute or upload this APK.")
        else:
            print("No plate model bundled.")
    print("These checks do not measure on-device plate recognition.")
