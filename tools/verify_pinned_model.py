#!/usr/bin/env python3
"""Opt-in host probe of an owner-supplied pinned model. No downloads or weights in CI.

Requires numpy and onnxruntime; --synthetic-tiles additionally requires Pillow
and a Persian-capable bold font available locally. This is a compatibility probe,
not model accuracy testing or proof of behavior on Android.
"""
from argparse import ArgumentParser
import ast
import hashlib
from pathlib import Path
import time

from check_android_model import ROOT, LABEL_MANIFEST, PIN, label_manifest_names, require


def synthetic_tiles(font, width=280, background=(114, 114, 114)):
    from PIL import Image, ImageDraw, ImageFont
    def tile(text):
        image = Image.new("RGB", (480, 108), "white")
        draw = ImageDraw.Draw(image)
        draw.rounded_rectangle((1, 1, 478, 106), radius=8, outline="#333333", width=3)
        draw.rectangle((3, 4, 38, 103), fill=(23, 67, 137))
        for y, color in [(10, "green"), (16, "white"), (22, "red")]:
            draw.rectangle((7, y, 31, y + 5), fill=color)
        draw.text((20, 67), "IR", font=ImageFont.truetype(font, 12), fill="white", anchor="mm")
        small = ImageFont.truetype(font, 18)
        digits = str.maketrans("0123456789", "۰۱۲۳۴۵۶۷۸۹")
        large = ImageFont.truetype(font, 58)
        for i, char in enumerate(text[:6]):
            draw.text((72 + 53 * i, 54), char.translate(digits), font=large, fill="black", anchor="mm")
        draw.line((389, 5, 389, 102), fill="black", width=3)
        draw.text((433, 20), "ایران", font=small, fill="black", anchor="mm")
        region = ImageFont.truetype(font, 48)
        for i, char in enumerate(text[6:]):
            draw.text((411 + i * 40, 70), char.translate(digits), font=region, fill="black", anchor="mm")
        return image.resize((width, round(width * 108 / 480)))
    # Artificial graphics, not actual vehicle plate pictures or a training set.
    canvas = Image.new("RGB", (640, 640), background)
    positions = ((26, 155), (332, 320)) if width == 280 else ((135, 150), (360, 340))
    canvas.paste(tile("12ب34567"), positions[0])
    canvas.paste(tile("89ی12345"), positions[1])
    return canvas


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("model", type=Path, help="owner-supplied local ONNX path")
    parser.add_argument("--synthetic-tiles", type=Path, metavar="FONT", help="draw two synthetic tiles with this local font")
    args = parser.parse_args()
    require(args.model.is_file() and 0 < args.model.stat().st_size <= 16_000_000, "Missing or oversized model")
    model = args.model.read_bytes()
    require(len(model) <= 16_000_000 and hashlib.sha256(model).hexdigest() == PIN, "Model digest mismatch")
    import numpy as np
    import onnxruntime as ort
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    session = ort.InferenceSession(model, options, providers=["CPUExecutionProvider"])
    inputs, outputs = session.get_inputs(), session.get_outputs()
    require([(x.name, x.shape, x.type) for x in inputs] == [("images", [1, 3, 640, 640], "tensor(float)")], "Input mismatch")
    require([(x.name, x.shape, x.type) for x in outputs] == [("output0", [1, 45, 8400], "tensor(float)")], "Output mismatch")
    metadata = ast.literal_eval(session.get_modelmeta().custom_metadata_map["names"])
    expected = label_manifest_names(ROOT / LABEL_MANIFEST)
    require(metadata == dict(enumerate(expected)), "Model class IDs do not match label manifest")
    print(f"Pinned SHA-256 verified; ORT {ort.__version__}; 41 metadata classes verified; inputs/outputs exact.")

    def probe(label, image, blank=False):
        start = time.perf_counter()
        output = session.run(None, {"images": image})[0]
        elapsed = (time.perf_counter() - start) * 1000
        require(output.shape == (1, 45, 8400) and output.dtype == np.float32 and np.isfinite(output).all(), "Invalid tensor output")
        scores = output[0, 4:]
        maxima = scores.max(axis=0)
        above = maxima >= .45
        classes = scores.argmax(axis=0)
        count = int(above.sum())
        plates = int((above & (classes == 0)).sum())
        print(f"{label}: finite float32 {output.shape}; threshold anchors={count}; plate anchors={plates}; max score={float(maxima.max()):.6g}; host {elapsed:.1f} ms")
        if blank:
            require(count == 0, "Blank frame produced threshold detections")
        else:
            print("Raw anchor counts before NMS, not recognized plates:", {expected[i]: int((above & (classes == i)).sum()) for i in np.unique(classes[above])})

    for label, brightness in [("black", 0), ("gray", 114 / 255), ("white", 1)]:
        probe(label, np.full((1, 3, 640, 640), brightness, dtype=np.float32), blank=True)
    if args.synthetic_tiles:
        # Different apparent sizes and backgrounds expose sensitivity; do not
        # filter the report to the examples that produce plate detections.
        for width, background in [(280, 114), (140, 255), (190, 255), (140, 30), (190, 30)]:
            canvas = synthetic_tiles(str(args.synthetic_tiles), width, (background,) * 3)
            image = np.asarray(canvas, dtype=np.float32).transpose(2, 0, 1)[None] / 255
            probe(f"two synthetic tiles width={width}, bg={background}", image)
    print("Compatibility is not end-to-end OCR accuracy or physical Android-device verification.")


if __name__ == "__main__":
    main()
