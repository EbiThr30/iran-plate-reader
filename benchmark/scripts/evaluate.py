#!/usr/bin/env python3
"""Evaluate already-produced detections; no images or models are loaded."""

import argparse
import hashlib
import json
import math
import sys
import unicodedata
from pathlib import Path


CLASSES = ("vehicle", "plate")
TRANSLATION = str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹يك", "01234567890123456789یک")


def normalize(text):
    return unicodedata.normalize("NFKC", text).translate(TRANSLATION).strip()


def number(value, where):
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
        raise ValueError(f"{where} must be a finite number")
    return value


def validate(data):
    if not isinstance(data, dict) or data.get("schema_version") != 1 or isinstance(data.get("schema_version"), bool):
        raise ValueError("schema_version must be 1")
    if "memory" in data:
        memory = data["memory"]
        if not isinstance(memory, dict):
            raise ValueError("memory must be an object")
        peak = memory.get("peak_bytes")
        if isinstance(peak, bool) or not isinstance(peak, int) or peak < 0:
            raise ValueError("memory.peak_bytes must be a non-negative integer")
        for field in ("metric", "measurement_method", "scope"):
            if not isinstance(memory.get(field), str) or not memory[field].strip():
                raise ValueError(f"memory.{field} must be a non-empty string")
    samples = data.get("samples")
    if not isinstance(samples, list) or not samples:
        raise ValueError("samples must be a non-empty array")
    ids = set()
    for sample in samples:
        if not isinstance(sample, dict) or not isinstance(sample.get("id"), str) or not sample["id"].strip():
            raise ValueError("each sample requires a non-empty string id")
        if sample["id"] in ids:
            raise ValueError(f"duplicate sample id: {sample['id']}")
        ids.add(sample["id"])
        if number(sample.get("latency_ms"), "latency_ms") < 0:
            raise ValueError("latency_ms must be non-negative")
        for field in ("ground_truth", "predictions"):
            objects = sample.get(field)
            if not isinstance(objects, list):
                raise ValueError(f"{field} must be an array")
            for obj in objects:
                if not isinstance(obj, dict) or obj.get("class") not in CLASSES:
                    raise ValueError(f"{field}: class must be vehicle or plate")
                box = obj.get("bbox")
                if not isinstance(box, list) or len(box) != 4:
                    raise ValueError(f"{field}: bbox must have four numbers")
                x1, y1, x2, y2 = [number(v, "bbox coordinate") for v in box]
                if x1 < 0 or y1 < 0 or x2 <= x1 or y2 <= y1:
                    raise ValueError(f"{field}: bbox must have non-negative origin and positive area")
                if field == "predictions":
                    score = number(obj.get("score"), "score")
                    if not 0 <= score <= 1:
                        raise ValueError("score must be in [0, 1]")
                if obj["class"] == "plate":
                    if not isinstance(obj.get("text"), str):
                        raise ValueError(f"{field}: plate text must be a string")
                    if field == "ground_truth" and not normalize(obj["text"]):
                        raise ValueError("ground-truth plate text must not be empty")
    return samples


def iou(a, b):
    intersection = max(0, min(a[2], b[2]) - max(a[0], b[0])) * max(0, min(a[3], b[3]) - max(a[1], b[1]))
    area_a = (a[2] - a[0]) * (a[3] - a[1])
    area_b = (b[2] - b[0]) * (b[3] - b[1])
    return intersection / (area_a + area_b - intersection)


def distance(a, b):
    previous = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        current = [i]
        for j, cb in enumerate(b, 1):
            current.append(min(current[-1] + 1, previous[j] + 1, previous[j - 1] + (ca != cb)))
        previous = current
    return previous[-1]


def ratio(numerator, denominator):
    return numerator / denominator if denominator else None


def evaluate(data, iou_threshold=0.5, score_threshold=0.0):
    samples = validate(data)
    if not 0 < number(iou_threshold, "iou_threshold") <= 1:
        raise ValueError("iou_threshold must be in (0, 1]")
    if not 0 <= number(score_threshold, "score_threshold") <= 1:
        raise ValueError("score_threshold must be in [0, 1]")
    results = {kind: {"tp": 0, "fp": 0, "fn": 0} for kind in CLASSES}
    chars = edits = exact = 0
    for sample in samples:
        for kind in CLASSES:
            truth = [o for o in sample["ground_truth"] if o["class"] == kind]
            preds = [o for o in sample["predictions"] if o["class"] == kind and o["score"] >= score_threshold]
            preds.sort(key=lambda o: -o["score"])  # stable input order breaks score ties
            unmatched = set(range(len(truth)))
            matched = {}
            for pred in preds:
                candidates = [(iou(pred["bbox"], truth[i]["bbox"]), i) for i in sorted(unmatched)]
                if candidates:
                    overlap, index = max(candidates, key=lambda pair: (pair[0], -pair[1]))
                    if overlap >= iou_threshold:
                        unmatched.remove(index)
                        matched[index] = pred
            tp = len(matched)
            results[kind]["tp"] += tp
            results[kind]["fp"] += len(preds) - tp
            results[kind]["fn"] += len(truth) - tp
            if kind == "plate":
                for index, obj in enumerate(truth):
                    target = normalize(obj["text"])
                    predicted = normalize(matched[index]["text"]) if index in matched else ""
                    chars += len(target)
                    edits += distance(target, predicted)
                    exact += target == predicted
    for metrics in results.values():
        metrics["precision"] = ratio(metrics["tp"], metrics["tp"] + metrics["fp"])
        metrics["recall"] = ratio(metrics["tp"], metrics["tp"] + metrics["fn"])
    latencies = sorted(sample["latency_ms"] for sample in samples)
    result = {
        "schema_version": 1,
        "sample_count": len(samples),
        "iou_threshold": iou_threshold,
        "score_threshold": score_threshold,
        "detection": results,
        "ocr_end_to_end": {
            "ground_truth_plates": results["plate"]["tp"] + results["plate"]["fn"],
            "reference_characters": chars,
            "edit_distance": edits,
            "character_accuracy": 1 - edits / chars if chars else None,
            "exact_plates": exact,
            "exact_plate_accuracy": ratio(exact, results["plate"]["tp"] + results["plate"]["fn"]),
        },
        "latency_ms": {
            "count": len(latencies),
            "mean": sum(latencies) / len(latencies),
            "p50": latencies[math.ceil(0.50 * len(latencies)) - 1],
            "p95": latencies[math.ceil(0.95 * len(latencies)) - 1],
        },
    }
    if "memory" in data:
        result["memory"] = {
            field: data["memory"][field]
            for field in ("peak_bytes", "metric", "measurement_method", "scope")
        }
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="UTF-8 JSON with annotations and predictions")
    parser.add_argument("--iou", type=float, default=0.5)
    parser.add_argument("--score", type=float, default=0.0)
    args = parser.parse_args(argv)
    try:
        raw = args.input.read_bytes()
        data = json.loads(raw.decode("utf-8-sig"))
        result = evaluate(data, args.iou, args.score)
        result["input_sha256"] = hashlib.sha256(raw).hexdigest()
        print(json.dumps(result, ensure_ascii=False, indent=2, allow_nan=False))
    except (OSError, UnicodeError, json.JSONDecodeError, ValueError, OverflowError) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
