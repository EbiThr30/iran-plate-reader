"""Aggregate reviewer-attributed calibration observations without plate text."""
import argparse
from collections import Counter
import json
from pathlib import Path


def require(condition):
    if not condition:
        raise ValueError("Invalid or unresolved calibration evidence")


def unique_keys(items):
    result = {}
    for key, value in items:
        require(key not in result)
        result[key] = value
    return result


def summarize(data):
    require(type(data) is dict and set(data) == {"passages", "tracks", "card_count"})
    passages, tracks = data["passages"], data["tracks"]
    require(type(passages) is dict and passages and type(tracks) is dict)
    require(type(data["card_count"]) is int and data["card_count"] == len(tracks))
    counts = {}
    for passage, conditions in passages.items():
        require(isinstance(passage, str) and passage.strip())
        require(type(conditions) is list and len(conditions) == 2)
        light, moving = conditions
        require(light in ("day", "night") and type(moving) is bool)
        counts[passage] = set()
    for track, row in tracks.items():
        require(isinstance(track, str) and track.strip())
        require(type(row) is dict and set(row) == {"passage", "usable_ns"})
        passage, timestamps = row["passage"], row["usable_ns"]
        require(type(passage) is str and passage in counts)
        require(type(timestamps) is list and all(type(t) is int and t >= 0 for t in timestamps))
        counts[passage].update(timestamps)
    result = {}
    for group in ("day", "night", "moving"):
        histogram = Counter(len(counts[key]) for key, (light, moving) in passages.items()
                            if light == group or (group == "moving" and moving))
        result[group] = dict(passages=sum(histogram.values()), zero=histogram[0],
                             usable_histogram=dict(sorted(histogram.items())))
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("calibration", type=Path)
    args = parser.parse_args()
    try:
        report = summarize(json.loads(args.calibration.read_text(encoding="utf-8"),
                                      object_pairs_hook=unique_keys))
    except (ValueError, OSError, RecursionError):
        parser.exit(2, "BLOCKED: unreadable, incomplete or unresolved calibration records\n")
    print(json.dumps(report, indent=2))
    if any(not row["passages"] for row in report.values()):
        parser.exit(2, "BLOCKED: missing cohort\n")


if __name__ == "__main__":
    main()
