#!/usr/bin/env python3
"""Summarize manually reviewed passage outcomes, without plate text or images.

Input uses opaque fixture IDs only; this tool does not detect, match, track,
operate a camera, process footage, or infer recognition. One card per passage
is scored strictly. This is separate from the per-image detection benchmark.
"""
from collections import Counter
import argparse
import json
from pathlib import Path
import re

OPAQUE = re.compile(r"^p[0-9]{1,10}$")
CONDITIONS = {"day", "night", "dim", "occluded", "other"}


def evaluate_passages(data):
    if not isinstance(data, dict) or set(data) != {"schema_version", "passages", "cards"} or type(data["schema_version"]) is not int or data["schema_version"] != 1:
        raise ValueError("Invalid passage fixture schema")
    passages, cards = data["passages"], data["cards"]
    if not isinstance(passages, list) or not passages or not isinstance(cards, list):
        raise ValueError("Expected passage list and card list")
    truth = {}
    for p in passages:
        if not isinstance(p, dict) or set(p) != {"id", "condition"} or not isinstance(p["id"], str) or not OPAQUE.fullmatch(p["id"]) or p["id"] in truth or not isinstance(p["condition"], str) or p["condition"] not in CONDITIONS:
            raise ValueError("Invalid or duplicate opaque passage")
        truth[p["id"]] = p["condition"]
    matched = {key: [] for key in truth}
    unmatched = 0
    for card in cards:
        if not isinstance(card, dict) or set(card) != {"passage_id", "exact_match"} or not isinstance(card["exact_match"], bool):
            raise ValueError("Invalid card outcome")
        key = card["passage_id"]
        if key is None:
            if card["exact_match"]:
                raise ValueError("An unmatched card cannot be an exact match")
            unmatched += 1
        elif not isinstance(key, str) or key not in truth:
            raise ValueError("Unknown passage ID")
        else:
            matched[key].append(card["exact_match"])

    def counts(keys):
        out = Counter(expected=len(keys), detected=0, missing=0, duplicate_cards=0,
                      single_exact=0, single_inexact=0, multiple_passages=0)
        for key in keys:
            outcomes = matched[key]
            if not outcomes:
                out["missing"] += 1
            else:
                out["detected"] += 1
                if len(outcomes) == 1:
                    out["single_exact" if outcomes[0] else "single_inexact"] += 1
                else:
                    out["multiple_passages"] += 1
                    out["duplicate_cards"] += len(outcomes)-1
        out = dict(out)
        out["capture_rate"] = out["detected"] / out["expected"]
        out["strict_single_exact_rate"] = out["single_exact"] / out["expected"]
        return out

    return {"scope": "manually attributed opaque outcomes; no inference",
            "total": counts(list(truth)), "unmatched_cards": unmatched,
            "by_condition": {condition: counts([k for k in truth if truth[k] == condition])
                             for condition in sorted(set(truth.values()))}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixture", type=Path)
    args = parser.parse_args()
    try:
        data = json.loads(args.fixture.read_text(encoding="utf-8"))
        print(json.dumps(evaluate_passages(data), indent=2))
    except (OSError, ValueError, TypeError) as exc:
        # Never echo supplied contents in logs.
        parser.exit(2, "Invalid or unreadable passage fixture\n")


if __name__ == "__main__":
    main()
