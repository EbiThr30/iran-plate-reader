"""Score independently attributed, pre-edit Android cards against a pinned test partition."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import statistics
import sys

from field_acceptance import unique_object

ROOT = Path(__file__).resolve().parents[2]


def require(condition):
    if not condition:
        raise ValueError("Invalid evidence")


def score(rows, run, pin):
    require(isinstance(run, dict) and set(run) == {"lock_sha256", "apk_sha256", "passages", "unmatched_cards"})
    require(run["lock_sha256"] == pin and re.fullmatch("[a-f0-9]{64}", pin))
    require(re.fullmatch("[a-f0-9]{64}", run["apk_sha256"]))
    require(type(run["unmatched_cards"]) is int and run["unmatched_cards"] >= 0)
    truth = {}
    for row in rows:
        key = row["passage_id"]
        info = (row["vehicle_id"], row["lighting"], row["moving"], row["text"])
        require(row["lighting"] in ("day", "night") and type(row["moving"]) is bool)
        require(row["text"] and truth.setdefault(key, info) == info)
    require(truth and isinstance(run["passages"], list))
    outcomes = {}
    for result in run["passages"]:
        require(isinstance(result, dict) and set(result) == {"passage_id", "cards", "usable_frames"})
        key, cards, usable = result["passage_id"], result["cards"], result["usable_frames"]
        require(key in truth and key not in outcomes)
        require(isinstance(cards, list) and all(c is None or (isinstance(c, str) and c) for c in cards))
        require(type(usable) is int and usable >= 0 and (cards or usable == 0))
        require(usable > 0 or all(card is None for card in cards))
        outcomes[key] = (cards, usable)
    # Require explicit zero-card rows. A truncated run must never silently pass.
    require(outcomes.keys() == truth.keys())
    groups = {}
    for group in ("day", "night", "moving"):
        ids = [k for k, (_, light, moving, _) in truth.items() if light == group or (group == "moving" and moving)]
        n = len(ids)
        exact = sum(outcomes[k][0] == [truth[k][3]] for k in ids)
        misses = sum(not outcomes[k][0] for k in ids)
        duplicate = sum(len(outcomes[k][0]) > 1 for k in ids)
        counts = [outcomes[k][1] for k in ids]
        vehicles = {truth[k][0] for k in ids}
        seen = {truth[k][0] for k in ids if outcomes[k][0]}
        missed_vehicles = len(vehicles - seen)
        meets = (100 * exact >= 95 * n and 100 * misses <= 5 * n
                 and 100 * missed_vehicles <= 5 * len(vehicles))
        groups[group] = dict(passages=n, distinct_vehicles=len(vehicles),
                             missed_vehicles=missed_vehicles,
                             missed_vehicle_rate=missed_vehicles/len(vehicles) if vehicles else None,
                             exact=exact, missed=misses, duplicate_passages=duplicate,
                             single_inexact=n-exact-misses-duplicate,
                             exact_rate=exact/n if n else None, miss_rate=misses/n if n else None,
                             zero_usable=counts.count(0), median_usable=statistics.median(counts) if n else None,
                             status=("PASS" if meets else "FAIL") if n else "BLOCKED")
    states = {v["status"] for v in groups.values()}
    overall = ("FAIL" if run["unmatched_cards"] or "FAIL" in states else
               "BLOCKED" if "BLOCKED" in states else "PASS")
    return dict(observed_targets=overall, lock_sha256=pin, apk_sha256=run["apk_sha256"],
                unmatched_cards=run["unmatched_cards"], groups=groups,
                scope="Empirical only. Verify rights, independence, sample size and device evidence separately.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("pin")
    parser.add_argument("outcomes", type=Path)
    args = parser.parse_args()
    sys.path.insert(0, str(ROOT / "data-collection"))
    from pelak_data import load_split, private_root
    try:
        private_root(args.outcomes.resolve().parent)
        require(not args.outcomes.resolve().is_relative_to(ROOT))
        with args.outcomes.open("rb") as f:
            raw = f.read(16_000_001)
        require(len(raw) <= 16_000_000)
        result = score(load_split(args.root, "test", args.pin),
                       json.loads(raw.decode("utf-8-sig"), object_pairs_hook=unique_object), args.pin)
        result["outcomes_sha256"] = hashlib.sha256(raw).hexdigest()
    except Exception:
        parser.exit(2, "BLOCKED: missing, inconsistent or invalid private evidence\n")
    print(json.dumps(result, indent=2, allow_nan=False))
    return {"PASS": 0, "FAIL": 1, "BLOCKED": 2}[result["observed_targets"]]


if __name__ == "__main__":
    raise SystemExit(main())
