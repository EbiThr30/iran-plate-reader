#!/usr/bin/env python3
"""Exercise the evaluator on invented marker boxes and mock timing inputs only."""

import argparse
import hashlib
import json
import math
import re
import sys
from pathlib import Path

from evaluate import evaluate

CONDITIONS = ("clear", "motion_blur", "low_light", "steep_angle")
ID = re.compile(r"s[0-9]{1,6}")
MARKER = re.compile(r"MARKER_[A-Z]{1,8}")
SAMPLE_KEYS = {"id", "condition", "latency_ms", "ground_truth", "predictions"}
PROVENANCE = {"source": "invented_fixture", "timing_source": "invented_fixture",
              "preprocessing": "NOT MEASURED", "inference": "NOT MEASURED",
              "device": "none"}


def strict_json(raw):
    def pairs(items):
        result = {}
        for key, value in items:
            if key in result:
                raise ValueError("Duplicate fixture key")
            result[key] = value
        return result
    return json.loads(raw.decode("utf-8-sig"), object_pairs_hook=pairs)


def synthetic_error_diagnostic(errors, count, minimum=300):
    """Illustrative threshold arithmetic on fixture counts, never acceptance."""
    if (type(errors) is not int or type(count) is not int or type(minimum) is not int
            or not 0 <= errors <= count or minimum < 1):
        raise ValueError("Invalid fixture counters")
    if count == 0:
        return {"error_rate": None, "wilson95": None, "threshold_diagnostic": "EMPTY"}
    rate = errors / count
    z = 1.959963984540054
    denom = 1 + z * z / count
    center = (rate + z * z / (2 * count)) / denom
    radius = z * math.sqrt(rate * (1 - rate) / count + z * z / (4 * count * count)) / denom
    ci = [max(0., center - radius), min(1., center + radius)]
    diagnostic = ("AT_OR_ABOVE_3_PERCENT" if 100 * errors >= 3 * count
                  else "INSUFFICIENT_FIXTURE_COUNT_OR_INTERVAL" if count < minimum or ci[1] >= .03
                  else "BELOW_3_PERCENT_INVENTED_COUNTS_ONLY")
    return {"error_rate": rate, "wilson95": ci, "threshold_diagnostic": diagnostic}


def validate_fixture(data):
    """Reject real labels and extra identifying fields; fixture data are not measurements."""
    if (type(data) is not dict or set(data) != {"schema_version", "provenance", "samples"}
            or type(data["schema_version"]) is not int or data["schema_version"] != 1
            or data["provenance"] != PROVENANCE):
        raise ValueError("Invalid synthetic fixture/provenance")
    samples = data["samples"]
    if not isinstance(samples, list) or not samples:
        raise ValueError("Expected non-empty synthetic samples")
    for sample in samples:
        if (type(sample) is not dict or set(sample) != SAMPLE_KEYS
                or not isinstance(sample["id"], str) or not ID.fullmatch(sample["id"])
                or sample["condition"] not in CONDITIONS):
            raise ValueError("Invalid synthetic sample")
        for field in ("ground_truth", "predictions"):
            if not isinstance(sample[field], list):
                raise ValueError("Expected synthetic marker list")
            for marker in sample[field]:
                keys = {"class", "bbox", "text"}
                if field == "predictions":
                    keys.add("score")
                if (type(marker) is not dict or set(marker) != keys
                        or marker["class"] != "plate" or not isinstance(marker["text"], str)
                        or not (MARKER.fullmatch(marker["text"])
                                or field == "predictions" and marker["text"] == "")):
                    raise ValueError("Only invented marker strings are accepted")
    return samples


def summarize(samples, iou_threshold, score_threshold):
    # The legacy evaluator validates coordinates, score, timing, duplicate IDs
    # and counts misses in both detection and OCR denominators.
    if not samples:
        return {"sample_count": 0, "marker_recall": None, "exact_marker_rate": None,
                "marker_character_error_rate": None, "input_latency_ms": None,
                "counts": None, "invented_target_error": synthetic_error_diagnostic(0, 0)}
    result = evaluate({"schema_version": 1, "samples": samples}, iou_threshold, score_threshold)
    plate, ocr = result["detection"]["plate"], result["ocr_end_to_end"]
    return {
        "sample_count": result["sample_count"],
        "marker_recall": plate["recall"],
        "exact_marker_rate": ocr["exact_plate_accuracy"],
        "marker_character_error_rate": (ocr["edit_distance"] / ocr["reference_characters"]
                                         if ocr["reference_characters"] else None),
        "input_latency_ms": result["latency_ms"],
        "invented_target_error": synthetic_error_diagnostic(
            ocr["ground_truth_plates"] - ocr["exact_plates"], ocr["ground_truth_plates"]),
        "counts": {"tp": plate["tp"], "fp": plate["fp"], "fn": plate["fn"],
                   "exact_markers": ocr["exact_plates"],
                   "reference_characters": ocr["reference_characters"],
                   "edit_distance": ocr["edit_distance"]},
    }


def evaluate_synthetic_frames(data, iou_threshold=0.5, score_threshold=0.0):
    samples = validate_fixture(data)
    # Overall validation also rejects duplicate IDs spanning different buckets.
    total = summarize(samples, iou_threshold, score_threshold)
    return {
        "schema_version": 1,
        "scope": "invented marker metric smoke test; no media or model processed",
        "provenance": dict(PROVENANCE),
        "thresholds": {"iou": iou_threshold, "score": score_threshold},
        "total": total,
        "by_condition": {condition: summarize([sample for sample in samples
                                                if sample["condition"] == condition],
                                               iou_threshold, score_threshold)
                         for condition in CONDITIONS},
        "acceptance_decision": "BLOCKED",
        "acceptance_reason": "SYNTHETIC_NOT_REAL_EVIDENCE",
        "actual_app_accuracy": "NOT MEASURED",
        "actual_app_preprocessing": "NOT MEASURED",
        "actual_app_inference_latency": "NOT MEASURED",
        "actual_phone_peak_ram": "NOT MEASURED",
    }


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixture", type=Path)
    parser.add_argument("--iou", type=float, default=0.5)
    parser.add_argument("--score", type=float, default=0.0)
    args = parser.parse_args(argv)
    try:
        # Keep fixture size bounded; no unbounded reading of arbitrary data.
        with args.fixture.open("rb") as stream:
            raw = stream.read(1024 * 1024 + 1)
        if len(raw) > 1024 * 1024:
            raise ValueError("Fixture too large")
        result = evaluate_synthetic_frames(strict_json(raw), args.iou, args.score)
        result["input_sha256"] = hashlib.sha256(raw).hexdigest()
        print(json.dumps(result, indent=2, allow_nan=False))
    except (OSError, UnicodeError, ValueError, TypeError, OverflowError):
        parser.exit(2, "Invalid or unreadable synthetic fixture\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
