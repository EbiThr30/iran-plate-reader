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
        timestamp = sample.get("timestamp_ms")
        if timestamp is not None:
            number(timestamp, "timestamp_ms")
            if timestamp < 0:
                raise ValueError("timestamp_ms must be non-negative")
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


def extract_passages(samples, kind, time_gap_ms, iou_threshold, score_threshold=0.0, use_ground_truth=True):
    """Extract continuous passages from samples sorted by time.

    A passage is one annotated continuous appearance of an object across frames.
    Returns a list of passage dicts with keys: id, class, start_time, end_time,
    bboxes, frame_count, sample_ids, objects.
    """
    indexed = list(enumerate(samples))
    indexed.sort(key=lambda pair: (pair[1].get("timestamp_ms", 0), pair[0]))

    passages = []
    open_passages = []
    passage_counter = 0

    for _input_index, sample in indexed:
        timestamp = sample.get("timestamp_ms", 0)
        source = sample["ground_truth"] if use_ground_truth else sample["predictions"]
        objects = [
            o for o in source
            if o["class"] == kind and (use_ground_truth or o["score"] >= score_threshold)
        ]

        used_passage_ids = set()
        for obj in objects:
            best_passage = None
            best_overlap = 0.0
            for p in open_passages:
                if id(p) in used_passage_ids:
                    continue
                last_obj = p["objects"][-1]
                if abs(timestamp - last_obj["timestamp_ms"]) > time_gap_ms:
                    continue
                overlap = iou(obj["bbox"], last_obj["bbox"])
                if overlap >= iou_threshold and overlap > best_overlap:
                    best_overlap = overlap
                    best_passage = p

            if best_passage is not None:
                used_passage_ids.add(id(best_passage))
                best_passage["objects"].append({
                    "bbox": obj["bbox"],
                    "timestamp_ms": timestamp,
                    "sample_id": sample["id"],
                    "text": obj.get("text", ""),
                })
                best_passage["end_time"] = timestamp
                best_passage["frame_count"] += 1
                best_passage["sample_ids"].append(sample["id"])
                best_passage["bboxes"].append(obj["bbox"])
            else:
                passage_counter += 1
                passage = {
                    "id": f"passage-{passage_counter}",
                    "class": kind,
                    "start_time": timestamp,
                    "end_time": timestamp,
                    "bboxes": [obj["bbox"]],
                    "frame_count": 1,
                    "sample_ids": [sample["id"]],
                    "objects": [{
                        "bbox": obj["bbox"],
                        "timestamp_ms": timestamp,
                        "sample_id": sample["id"],
                        "text": obj.get("text", ""),
                    }],
                }
                passages.append(passage)
                open_passages.append(passage)
                used_passage_ids.add(id(passage))

        open_passages = [p for p in open_passages if id(p) in used_passage_ids]

    return passages


def match_passages(gt_passages, pred_passages, iou_threshold):
    """Match GT passages to prediction passages one-to-one using time and location.

    Returns dict with matched pairs, missed GT passages, duplicates, and unmatched predictions.
    """
    candidates = []
    for gt in gt_passages:
        for pred in pred_passages:
            if gt["end_time"] < pred["start_time"] or pred["end_time"] < gt["start_time"]:
                continue
            overlap = iou(gt["bboxes"][0], pred["bboxes"][0])
            if overlap >= iou_threshold:
                candidates.append((gt, pred, overlap))

    candidates.sort(key=lambda c: (-c[2], c[0]["id"], c[1]["id"]))

    matched = []
    used_gt = set()
    used_pred = set()
    for gt, pred, overlap in candidates:
        if id(gt) in used_gt or id(pred) in used_pred:
            continue
        used_gt.add(id(gt))
        used_pred.add(id(pred))
        matched.append({"gt": gt, "pred": pred, "iou": overlap})

    missed_gt = [gt for gt in gt_passages if id(gt) not in used_gt]
    unmatched_pred = [pred for pred in pred_passages if id(pred) not in used_pred]

    duplicates = []
    duplicate_pred_ids = set()
    for gt, pred, overlap in candidates:
        if id(pred) in used_pred:
            continue
        for m in matched:
            if id(m["gt"]) == id(gt):
                duplicates.append({"gt": gt, "pred": pred, "iou": overlap})
                duplicate_pred_ids.add(id(pred))
                break

    unmatched_pred = [p for p in unmatched_pred if id(p) not in duplicate_pred_ids]

    return {
        "matched": matched,
        "missed_gt": missed_gt,
        "duplicates": duplicates,
        "unmatched_pred": unmatched_pred,
    }


def evaluate(data, iou_threshold=0.5, score_threshold=0.0, time_gap_ms=2000, passage_iou_threshold=None):
    samples = validate(data)
    if not 0 < number(iou_threshold, "iou_threshold") <= 1:
        raise ValueError("iou_threshold must be in (0, 1]")
    if not 0 <= number(score_threshold, "score_threshold") <= 1:
        raise ValueError("score_threshold must be in [0, 1]")
    if passage_iou_threshold is None:
        passage_iou_threshold = iou_threshold
    if not 0 < number(passage_iou_threshold, "passage_iou_threshold") <= 1:
        raise ValueError("passage_iou_threshold must be in (0, 1]")
    if not isinstance(time_gap_ms, (int, float)) or not math.isfinite(time_gap_ms) or time_gap_ms < 0:
        raise ValueError("time_gap_ms must be a non-negative number")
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

    # Passage-level evaluation: group continuous appearances across frames
    passage_results = {}
    for kind in CLASSES:
        gt_passages = extract_passages(samples, kind, time_gap_ms, passage_iou_threshold, score_threshold, use_ground_truth=True)
        pred_passages = extract_passages(samples, kind, time_gap_ms, passage_iou_threshold, score_threshold, use_ground_truth=False)
        matching = match_passages(gt_passages, pred_passages, passage_iou_threshold)
        review_count = 0
        if kind == "plate":
            for m in matching["matched"]:
                gt_text = normalize(m["gt"]["objects"][-1]["text"])
                pred_text = normalize(m["pred"]["objects"][-1]["text"])
                if gt_text != pred_text:
                    review_count += 1
        passage_results[kind] = {
            "gt_passages": len(gt_passages),
            "pred_passages": len(pred_passages),
            "matched_passages": len(matching["matched"]),
            "missed_passages": len(matching["missed_gt"]),
            "duplicate_passages": len(matching["duplicates"]),
            "unmatched_passages": len(matching["unmatched_pred"]),
            "review_count": review_count,
        }

    result = {
        "schema_version": 1,
        "sample_count": len(samples),
        "iou_threshold": iou_threshold,
        "score_threshold": score_threshold,
        "time_gap_ms": time_gap_ms,
        "passage_iou_threshold": passage_iou_threshold,
        "detection": results,
        "ocr_end_to_end": {
            "ground_truth_plates": results["plate"]["tp"] + results["plate"]["fn"],
            "reference_characters": chars,
            "edit_distance": edits,
            "character_accuracy": 1 - edits / chars if chars else None,
            "exact_plates": exact,
            "exact_plate_accuracy": ratio(exact, results["plate"]["tp"] + results["plate"]["fn"]),
        },
        "passages": passage_results,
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
    parser.add_argument("--time-gap-ms", type=float, default=2000)
    parser.add_argument("--passage-iou", type=float, default=None)
    args = parser.parse_args(argv)
    try:
        raw = args.input.read_bytes()
        data = json.loads(raw.decode("utf-8-sig"))
        result = evaluate(data, args.iou, args.score, args.time_gap_ms, args.passage_iou)
        result["input_sha256"] = hashlib.sha256(raw).hexdigest()
        print(json.dumps(result, ensure_ascii=False, indent=2, allow_nan=False))
    except (OSError, UnicodeError, json.JSONDecodeError, ValueError, OverflowError) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
