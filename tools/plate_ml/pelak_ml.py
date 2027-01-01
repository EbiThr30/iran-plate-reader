"""Private host diagnostics and gated CRNN training. Run from a trusted checkout."""
import argparse
import hashlib
import tempfile
from io import BytesIO
import json
import math
from pathlib import Path
import platform
import sys

import numpy as np
from PIL import Image, __version__ as pillow_version

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
sys.path.insert(0, str(ROOT / "data-collection"))
from check_android_model import PLATRIX

LABELS = "0123456789ابتثجحدزسشصطعقلمنهوپژی"
PASSENGER = "بپتثجچدذرزسشصضطظعغفقکلمنوهی"
DET, OCR = "plate_yolo_fallback.onnx", "ocr_crnn.onnx"
PINS = {Path(key).name: pin for key, (_, pin) in PLATRIX.items()}
UPSTREAM = "https://huggingface.co/Dibachain/Platrix/tree/7684c9c53e82d6a4a97e96798b8262d9b713ab37"
CONDITIONS = ("day", "night", "moving")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def verified(path, pin):
    raw = path.read_bytes()
    require(digest(raw) == pin, "Input SHA-256 mismatch")
    return raw


def private(path):
    from pelak_data import private_root
    return private_root(path)


def approval(root, role, pin):
    """Check that the reviewer supplied a scoped grant and its evidence. No legal inference."""
    raw = (root / "rights" / (role + ".json")).read_bytes()
    doc = json.loads(raw)
    require(doc["role"] == role and doc["input_sha256"] == pin and doc["approved"] is True,
            "Missing approval for this input and purpose")
    for key in ("source", "license", "reviewer"):
        require(isinstance(doc[key], str) and doc[key].strip().lower() not in
                ("", "unknown", "pending", "unverified"), "Incomplete rights record")
    evidence = (root / doc["evidence"]).resolve()
    require(evidence.is_relative_to(root) and verified(evidence, doc["evidence_sha256"]),
            "Missing local rights evidence")
    return digest(raw)


def image(root, row):
    path = (root / row["image_path"]).resolve()
    require(path.is_relative_to(root), "Frame outside dataset")
    with Image.open(BytesIO(verified(path, row["image_sha256"]))) as im:
        return im.convert("RGB")


def target(im, row):
    x, y, w, h = row["bbox"]
    return (x*im.width, y*im.height, (x+w)*im.width, (y+h)*im.height)


def crop(im, box):
    x0, y0, x1, y1 = box
    region = im.crop((max(0, math.floor(x0)), max(0, math.floor(y0)),
                      min(im.width, math.ceil(x1)), min(im.height, math.ceil(y1))))
    return region.resize((128, 32), Image.Resampling.BILINEAR).convert("L")


def iou(a, b):
    area = lambda r: max(0, r[2]-r[0]) * max(0, r[3]-r[1])
    inter = area((max(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), min(a[3], b[3])))
    return inter / (area(a) + area(b) - inter)


def inference(model, data, shape):
    outputs = model.run(None, {model.get_inputs()[0].name: data})
    require(len(outputs) == 1 and outputs[0].shape == shape and
            outputs[0].dtype == np.float32 and np.isfinite(outputs[0]).all(),
            "Invalid ONNX output")
    return outputs[0][0]


def detect(detector, im):
    scale = min(640/im.width, 640/im.height)
    dx, dy = (640-im.width*scale)/2, (640-im.height*scale)/2
    canvas = im.transform((640, 640), Image.Transform.AFFINE,
                          (1/scale, 0, -dx/scale, 0, 1/scale, -dy/scale),
                          Image.Resampling.BILINEAR, fillcolor=(114,)*3)
    rgb = np.asarray(canvas, dtype=np.float32).transpose(2, 0, 1)[None]/255
    boxes = inference(detector, rgb, (1, 5, 8400))
    kept = []
    for i in np.argsort(-boxes[4], kind="stable"):
        x, y, w, h, score = map(float, boxes[:, i])
        if score < float(np.float32(.35)):
            break
        box = (max(0., (x-w/2-dx)/scale), max(0., (y-h/2-dy)/scale),
               min(im.width, (x+w/2-dx)/scale), min(im.height, (y+h/2-dy)/scale))
        if box[2]-box[0] >= 2 and box[3]-box[1] >= 2 and all(iou(box, b) <= .45 for b in kept):
            kept.append(box)
        if len(kept) == 32:
            break
    return kept


def decode(logits):
    """Match the app's greedy CTC decoder, confidence and supported grammar."""
    previous = -1
    text = ""
    for row in logits:
        idx = int(row.argmax())
        if previous != idx and idx < len(LABELS):
            if 1 / np.exp((row-row[idx]).astype(np.float64)).sum() < float(np.float32(.35)):
                return None
            text += LABELS[idx]
        previous = idx
    if len(text) == 8 and text[2] in PASSENGER and (text[:2]+text[3:]).isdigit():
        return text
    return None


def read(reader, im, box):
    gray = np.asarray(crop(im, box), dtype=np.float32)[None, None]/255
    return decode(inference(reader, gray, (1, 31, 33)))


def score(root, rows, detector, reader):
    """Count all frames. Stage attribution uses the highest confidence IoU >= .5 match."""
    groups = {c: dict(frames=0, matched=0, exact_gt_crop=0, exact_matched_crop=0,
                      proposals=0, passages={}, vehicles={}) for c in CONDITIONS}
    for row in rows:
        im = image(root, row)
        gt = target(im, row)
        boxes = detect(detector, im)
        match = next((b for b in boxes if iou(b, gt) >= .5), None)
        exact_gt = read(reader, im, gt) == row["text"]
        exact_match = match is not None and read(reader, im, match) == row["text"]
        for condition in [row["lighting"]] + (["moving"] if row["moving"] else []):
            group = groups[condition]
            group["frames"] += 1
            group["proposals"] += len(boxes)
            group["matched"] += int(match is not None)
            group["exact_gt_crop"] += int(exact_gt)
            group["exact_matched_crop"] += int(exact_match)
            for kind in ("passage", "vehicle"):
                events = group[kind + "s"]
                key = row[kind + "_id"]
                events[key] = events.get(key, False) or match is not None
    for g in groups.values():
        for key in ("passages", "vehicles"):
            hits = g.pop(key)
            g[key] = len(hits)
            g["missed_" + key] = len(hits) - sum(hits.values())
        g["recall"] = g["matched"]/g["frames"] if g["frames"] else None
        g["reader_gt_exact_rate"] = g["exact_gt_crop"]/g["frames"] if g["frames"] else None
        g["reader_match_exact_rate"] = g["exact_matched_crop"]/g["matched"] if g["matched"] else None
    return groups


def session(raw):
    import onnxruntime as ort
    require(ort.__version__ == "1.22.0", "Use ONNX Runtime 1.22.0")
    opts = ort.SessionOptions()
    opts.intra_op_num_threads = 2
    return ort.InferenceSession(raw, opts, providers=["CPUExecutionProvider"])


def baseline(root, pin, models):
    from pelak_data import load_split
    grants = {name: approval(root, name + "-evaluation", sha) for name, sha in PINS.items()}
    grants["data"] = approval(root, "evaluation", pin)
    rows = load_split(root, "test", pin)
    require(rows and all(any(r["lighting"] == c or (c == "moving" and r["moving"])
                             for r in rows) for c in CONDITIONS), "Missing baseline group")
    det, ocr = (session(verified(models/name, PINS[name])) for name in (DET, OCR))
    scores = score(root, rows, det, ocr)
    return dict(purpose="current-pair-host-diagnostics", split="test", lock_sha256=pin,
                pair=PINS, upstream=UPSTREAM, approvals=grants, diagnostics=scores,
                runtime="1.22.0", numpy=np.__version__, pillow=pillow_version,
                python=platform.python_version(), evaluator=digest(Path(__file__).read_bytes()))


def baseline_receipt(report):
    """Expose coverage and an evidence digest to training, never holdout outcomes."""
    coverage = {c: {"passages": report["diagnostics"][c]["passages"]} for c in CONDITIONS}
    fields = ("purpose", "split", "lock_sha256", "pair", "evaluator", "runtime")
    return dict({k: report[k] for k in fields}, diagnostics=coverage, diagnostics_sha256=digest(encoded(report)))


def check_baseline(report, pin):
    require(report["purpose"] == "current-pair-host-diagnostics" and report["split"] == "test"
            and report["lock_sha256"] == pin and report["pair"] == PINS
            and report["evaluator"] == digest(Path(__file__).read_bytes())
            and report["runtime"] == "1.22.0", "Baseline does not match this freeze or pinned models")
    pin_bytes = bytes.fromhex(report["diagnostics_sha256"])
    require(len(pin_bytes) == 32 and set(report["diagnostics"]) == set(CONDITIONS),
            "Invalid baseline receipt")
    for group in report["diagnostics"].values():
        require(set(group) == {"passages"} and type(group["passages"]) is int
                and group["passages"] > 0, "Expected coverage only for each baseline group")


def training_inputs(root, pin, receipt_pin):
    from pelak_data import load_split
    for path in (root/"frozen/test.jsonl", root/"custodian-diagnostics.json"):
        require(not path.exists() and not path.is_symlink(), "Use a separate training export")
    receipt = json.loads(verified(root/"baseline.json", receipt_pin))
    check_baseline(receipt, pin)
    grants = {"training": approval(root, "training", pin)}
    font = (root/"font.ttf").read_bytes()
    grants["font"] = approval(root, "font", digest(font))
    train = load_split(root, "train", pin)
    val = load_split(root, "val", pin)
    require(train and val, "Real train and validation data required")
    for field in ("vehicle_id", "recording_id", "video_sha256", "passage_id", "frame_id", "image_sha256", "text"):
        require({r[field] for r in train}.isdisjoint(r[field] for r in val), "Cross-split leakage")
    train = [r for r in train if r["readable"]]
    require(train, "Readable real train crops required")
    for r in train:
        label = r["text"]
        require(len(label) == 8 and label[2] in LABELS[10:] and label[2] in PASSENGER and
                all(c in LABELS[:10] for c in label[:2]+label[3:]), "Unsupported training class")
    return train, val, font, grants


def encoded(result):
    return json.dumps(result, sort_keys=True, indent=2, allow_nan=False).encode()


def record(path, result):
    raw = encoded(result)
    with path.open("xb") as f:
        f.write(raw)
    print("Receipt SHA-256", digest(raw))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("lock_sha256")
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("baseline").add_argument("models", type=Path)
    training = sub.add_parser("train")
    training.add_argument("receipt_sha256")
    training.add_argument("--epochs", type=int, default=30)
    training.add_argument("--seed", type=int, default=4201)
    args = parser.parse_args()
    root = private(args.root)
    pin = args.lock_sha256
    if args.action == "baseline":
        evidence = root/"custodian-diagnostics.json"
        receipt = root/"baseline.json"
        require(not any(p.exists() or p.is_symlink() for p in (receipt, evidence)), "Already evaluated")
        report = baseline(root, pin, private(args.models))
        summary = baseline_receipt(report)
        check_baseline(summary, pin)
        with evidence.open("xb") as f:
            f.write(encoded(report))
        record(receipt, summary)
    else:
        require(args.epochs > 0, "Positive epoch count required")
        inputs = training_inputs(root, pin, args.receipt_sha256)
        from train_crnn import train
        run = root/"reader-run"
        require(not run.exists() and not run.is_symlink(), "Refusing to overwrite previous reader run")
        with tempfile.TemporaryDirectory(dir=root) as work:
            stage = Path(work)/"candidate"
            stage.mkdir(mode=0o700)
            result = train(root, stage, args.seed, args.epochs, *inputs)
            record(stage/"training.json", dict(lock_sha256=pin, baseline_sha256=args.receipt_sha256, **result))
            stage.rename(run)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError, ImportError, RuntimeError) as error:
        sys.exit(f"BLOCKED ({type(error).__name__}). Check private inputs, rights, pins and environment.")
