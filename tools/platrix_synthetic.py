"""Offline CPU compatibility only. Run with a directory of owner-local weights."""
import hashlib
import json
import sys
from pathlib import Path

import numpy as np
import onnxruntime as ort
from PIL import Image, ImageDraw, ImageFont

PINS = {
    "plate_yolo": "a54e475c402e6036bb5c70f1a6ff75179e76098a5c8039bb5d148c0b6421f5c6",
    "plate_yolo_fallback": "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af",
    "ocr_crnn": "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e",
}


def session(name):
    data = (Path(sys.argv[1]) / (name + ".onnx")).read_bytes()
    if hashlib.sha256(data).hexdigest() != PINS[name]:
        raise ValueError("wrong model digest")
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    return ort.InferenceSession(data, options, providers=["CPUExecutionProvider"])


def infer(model, x):
    result = model.run(None, {model.get_inputs()[0].name: x[None].astype(np.float32) / 255})[0]
    if not np.isfinite(result).all():
        raise ValueError("nonfinite output")
    return result[0]


def read(model, crop):
    logits = infer(model, np.asarray(crop.convert("L").resize((128, 32)))[None])
    assert logits.shape == (31, 33)
    ids = logits.argmax(1)
    return sum(int(v != 32 and (i == 0 or v != ids[i-1])) for i, v in enumerate(ids))


def compare():
    reader = session("ocr_crnn")
    for name in list(PINS)[:2]:
        detector = session(name)
        results = []
        for i in range(9):
            frame = Image.new("RGB", (1280, 720), "#454545")
            x, y = 120 + 65*i, 340
            if i:
                plate = Image.new("RGB", (420, 90), "white")
                draw = ImageDraw.Draw(plate)
                draw.rectangle((0, 0, 419, 89), outline="black", width=4)
                draw.rectangle((4, 4, 35, 85), fill="blue")
                draw.line((330, 0, 330, 90), fill="black", width=3)
                font = ImageFont.truetype("DejaVuSans-Bold.ttf", 54)
                for j, glyph in enumerate("۰۰ب۰۰۰۰۰"):
                    draw.text((42+j*48, 6), glyph, fill="black", font=font)
                plate = plate.resize((200+24*i, 44+5*i))
                frame.paste(plate, (x, y))
            canvas = Image.new("RGB", (640, 640), (114,)*3)
            canvas.paste(frame.resize((640, 360)), (0, 140))
            boxes = infer(detector, np.asarray(canvas).transpose(2, 0, 1))
            assert boxes.shape == (5, 8400)
            cx, cy, w, h, score = boxes[:, boxes[4].argmax()]
            if i == 0:
                assert score < .35
                read(reader, frame)
            length = None
            if score >= .35:
                roi = frame.crop((2*cx-w, 2*cy-280-h, 2*cx+w, 2*cy-280+h))
                length = read(reader, roi)
            results.append(dict(frame=i, score=round(float(score), 3), decoded_length=length))
        print(name, json.dumps(results))


if __name__ == "__main__":
    compare()
