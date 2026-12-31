"""Check the model contract and the actual contents of a distributable test APK.

No model weights are downloaded, loaded or published by this check.
"""
from argparse import ArgumentParser
import json
import re
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
PIN = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"
WEIGHTS = {".onnx", ".pt", ".pth", ".tflite", ".h5", ".pb", ".ort"}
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


def check_apk(apk):
    with ZipFile(apk) as package:
        files = [PurePosixPath(n) for n in package.namelist()]
        require(not any(p.suffix.lower() in WEIGHTS for p in files), "Unexpected model weights in APK")
        for abi in ("arm64-v8a", "x86_64"):
            libs = {p.name for p in files if p.parent == PurePosixPath("lib", abi)}
            require(NATIVE <= libs, f"{abi} missing native ONNX libraries: {sorted(NATIVE - libs)}")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path)
    args = parser.parse_args()
    check_sources(ROOT)
    print("Source checks passed. Owner installation enabled. No weights or data archives found.")
    if args.apk is not None:
        check_apk(args.apk)
        print("APK includes ONNX Runtime and JNI for arm64-v8a and x86_64. No plate model bundled.")
    print("These checks do not measure on-device plate recognition.")
