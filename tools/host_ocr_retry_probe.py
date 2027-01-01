#!/usr/bin/env python3
"""Optional genuine local ONNX + production Kotlin readWithRetry probe.

No network, weights download, APK bundling, or CI requirement. Supply an owner
model, local Persian-capable font and standalone Kotlin compiler classpath.
Pillow bilinear rasterization / pixel-center clipping is a host approximation
of Android Canvas; the production geometry, NMS, contrast enhancement, parser
and retry decisions run in Kotlin. Only artificial synthetic text is printed.
"""
from argparse import ArgumentParser
import ast
import hashlib
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

from check_android_model import ROOT, LABEL_MANIFEST, PIN, label_manifest_names, require
from verify_pinned_model import synthetic_tiles

MEDIA = ROOT / "app/src/main/java/com/example/iranplatereader/app/media"


def infer(model, rgb, output):
    import numpy as np
    import onnxruntime as ort
    require(model.is_file() and 0 < model.stat().st_size <= 16_000_000, "Missing or oversized model")
    data = model.read_bytes()
    require(len(data) <= 16_000_000 and hashlib.sha256(data).hexdigest() == PIN, "Model digest mismatch")
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    session = ort.InferenceSession(data, options, providers=["CPUExecutionProvider"])
    metadata = ast.literal_eval(session.get_modelmeta().custom_metadata_map["names"])
    require(metadata == dict(enumerate(label_manifest_names(ROOT / LABEL_MANIFEST))), "Metadata mismatch")
    require([(x.name, x.shape, x.type) for x in session.get_inputs()] == [("images", [1, 3, 640, 640], "tensor(float)")], "Input mismatch")
    require([(x.name, x.shape, x.type) for x in session.get_outputs()] == [("output0", [1, 45, 8400], "tensor(float)")], "Output mismatch")
    image = np.frombuffer(rgb.read_bytes(), np.uint8).reshape((640, 640, 3)).astype(np.float32).transpose(2, 0, 1)[None] / 255
    result = session.run(None, {"images": image})[0]
    require(result.shape == (1, 45, 8400) and result.dtype == np.float32 and np.isfinite(result).all(), "Invalid tensor")
    result.astype(">f4").tofile(output)


def render(source, rgb, dx, dy, scale, coordinates):
    from PIL import Image
    import numpy as np
    require(scale > 0 and len(coordinates) % 4 == 0, "Invalid host retry transform")
    with Image.open(source) as image:
        transformed = image.convert("RGB").transform((640, 640), Image.Transform.AFFINE,
            (1 / scale, 0, -dx / scale, 0, 1 / scale, -dy / scale),
            resample=Image.Resampling.BILINEAR, fillcolor=(114, 114, 114))
    pixels = np.array(transformed)
    if coordinates:
        y, x = np.ogrid[:640, :640]
        def region(i):
            l, t, r, b = coordinates[i:i+4]
            return (x + .5 >= l) & (x + .5 < r) & (y + .5 >= t) & (y + .5 < b)
        mask = region(0)
        for i in range(4, len(coordinates), 4):
            mask &= ~region(i)
        pixels[~mask] = 114
    rgb.write_bytes(pixels.tobytes())


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("model", type=Path)
    parser.add_argument("font", type=Path)
    parser.add_argument("--kotlin-classpath", required=True, help="classpath containing matching standalone Kotlin compiler, stdlib and dependencies")
    args = parser.parse_args()
    with TemporaryDirectory(prefix="lpr-host-ocr-") as temp:
        directory = Path(temp)
        # Extract the unchanged production geometry functions into an isolated
        # compilation unit; LocalModel also imports Android and native JNI.
        text = (MEDIA / "LocalModel.kt").read_text(encoding="utf-8")
        start = text.index("internal data class Letterbox")
        stop = text.index("internal class Engine", start)
        letterbox = directory / "Letterbox.kt"
        letterbox.write_text("package com.example.iranplatereader.app.media\nimport kotlin.math.*\n" + text[start:stop], encoding="utf-8")
        kotlin = args.kotlin_classpath
        jar = directory / "probe.jar"
        sources = sorted((ROOT / "core/model/src/main/kotlin").rglob("*.kt")) + sorted((ROOT / "core/ocr/src/main/kotlin").rglob("*.kt"))
        sources += [letterbox, MEDIA / "IranianYolo.kt", MEDIA / "ModelTensorContract.kt", MEDIA / "RetryContrast.kt", ROOT / "tools/HostOcrRetryProbe.kt"]
        subprocess.run(["java", "-cp", kotlin, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-no-reflect", "-cp", kotlin,
                        "-d", str(jar), *map(str, sources)], check=True)
        for width, background in [(280, 114), (140, 255), (190, 255), (140, 30), (190, 30)]:
            print(f"\nSynthetic pair width={width}, bg={background}", flush=True)
            image = synthetic_tiles(str(args.font), width, (background,) * 3)
            source, rgb, tensor = (directory / "first.png", directory / "first.rgb", directory / "first.tensor")
            image.save(source)
            rgb.write_bytes(image.tobytes())
            infer(args.model, rgb, tensor)
            subprocess.run(["java", "-cp", str(jar) + os.pathsep + kotlin, "com.example.iranplatereader.app.media.HostOcrRetryProbeKt",
                            sys.executable, str(Path(__file__).resolve()), str(args.model.resolve()), str(source), str(tensor), str(directory)], check=True)
    print("Only host synthetic evidence: not Android/device verification or an accuracy estimate.")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "render":
        render(Path(sys.argv[2]), Path(sys.argv[3]), *map(float, sys.argv[4:7]), list(map(float, sys.argv[7:])))
    elif len(sys.argv) == 5 and sys.argv[1] == "infer":
        infer(*map(Path, sys.argv[2:]))
    else:
        main()
