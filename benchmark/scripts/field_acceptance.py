#!/usr/bin/env python3
"""Compute an empirical day/night strict passage-error gate from opaque local outcomes.

No images, plate strings, device data, model or inference are read. This does
not certify independence, annotation quality, rights, or production readiness.
"""
import argparse
import json
from pathlib import Path

from evaluate_passages import evaluate_passages


def evaluate_field_gate(data, minimum_per_condition=20):
    if type(minimum_per_condition) is not int or minimum_per_condition < 20:
        raise ValueError("minimum_per_condition must be an integer >= 20")
    summary = evaluate_passages(data)
    groups = {}
    for condition in ("day", "night"):
        counted = summary["by_condition"].get(condition, {})
        n = counted.get("expected", 0)
        exact = counted.get("single_exact", 0)
        errors = n - exact
        # The user's target is strictly less than 3%, not rounded and not <=.
        below = 100 * errors < 3 * n if n else None
        status = "INSUFFICIENT" if n < minimum_per_condition else (
            "PASS_EMPIRICAL" if below else "FAIL_EMPIRICAL"
        )
        groups[condition] = {
            "declared_independent_passages": n,
            "single_exact": exact, "errors": errors,
            "strict_error_rate": errors / n if n else None,
            "strictly_below_three_percent": below,
            "status": status,
        }
    statuses = {g["status"] for g in groups.values()}
    # Unmatched cards have no defensible day/night attribution in schema v1.
    # Do not silently hide them or certify a pass.
    if summary["unmatched_cards"] or "FAIL_EMPIRICAL" in statuses:
        overall = "FAIL_EMPIRICAL"
    elif "INSUFFICIENT" in statuses:
        overall = "INSUFFICIENT"
    else:
        overall = "PASS_EMPIRICAL"
    return {
        "scope": "provided opaque manual outcomes only; not independent validation or field certification",
        "minimum_per_condition": minimum_per_condition,
        "error_target_strictly_less_than": 0.03,
        "unmatched_cards": summary["unmatched_cards"],
        "groups": groups,
        "gate": overall,
    }


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("duplicate key")
        result[key] = value
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixture", type=Path)
    parser.add_argument("--minimum-per-condition", type=int, default=20)
    args = parser.parse_args()
    try:
        # Keep records private, and bound a local aggregate evaluator's input.
        with args.fixture.open("rb") as f:
            raw = f.read(16_000_001)
        if len(raw) > 16_000_000:
            raise ValueError("too large")
        result = evaluate_field_gate(json.loads(raw.decode("utf-8-sig"), object_pairs_hook=unique_object), args.minimum_per_condition)
    except (OSError, ValueError, TypeError, RecursionError):
        parser.exit(2, "Invalid or unreadable opaque field outcomes\n")
    print(json.dumps(result, indent=2, allow_nan=False))
    return 0 if result["gate"] == "PASS_EMPIRICAL" else 1


if __name__ == "__main__":
    raise SystemExit(main())
