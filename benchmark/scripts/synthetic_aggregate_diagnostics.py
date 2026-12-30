#!/usr/bin/env python3
"""Invented aggregate metric arithmetic only; no external report or media input."""

import json
import sys

from evaluate_synthetic_frames import synthetic_error_diagnostic

# Fixed labels from the supplied protocol, used only for independent invented
# count buckets. Do not pool across buckets: preset strata may overlap.
GROUPS = ("daytime", "nighttime", "motion-blur", "small-plate", "reflection",
          "angled", "multiple-vehicles", "low-light")
PROVENANCE = "invented_aggregate_fixture"
COUNTS = ("target_correct", "target_wrong", "target_missed", "target_unresolved",
          "output_correct", "output_wrong", "output_extra", "output_duplicate",
          "negative_segments", "negative_segments_with_extra")
MAX_INVENTED_COUNT = 10_000


def invented_fixture():
    """Deterministic invented counts; these are not observed device outcomes."""
    row = dict.fromkeys(COUNTS, 0)
    row.update(target_correct=300, output_correct=300, negative_segments=150)
    return {"schema_version": 1, "provenance": PROVENANCE,
            "groups": {name: dict(row) for name in GROUPS}}


def _metric(errors, total, minimum):
    result = synthetic_error_diagnostic(errors, total, minimum)
    diagnostic = result["threshold_diagnostic"]
    status = ("FAIL" if diagnostic == "AT_OR_ABOVE_3_PERCENT"
              else "BELOW_INVENTED_ONLY" if diagnostic == "BELOW_3_PERCENT_INVENTED_COUNTS_ONLY"
              else "BLOCKED")
    return {"errors": errors, "total": total, "minimum": minimum,
            "arithmetic_status": status, **result}


def _group(row):
    if (type(row) is not dict or set(row) != set(COUNTS)
            or any(type(v) is not int or not 0 <= v <= MAX_INVENTED_COUNT for v in row.values())):
        raise ValueError("Invalid invented aggregate counts")
    if row["target_correct"] != row["output_correct"] or row["target_wrong"] != row["output_wrong"]:
        raise ValueError("Invented primary counts do not reconcile")
    if row["output_duplicate"] and not row["output_correct"] + row["output_wrong"]:
        raise ValueError("Invented duplicate without any primary output")
    if row["negative_segments_with_extra"] > min(row["negative_segments"], row["output_extra"]):
        raise ValueError("Invented negative-segment count exceeds its possible denominator")
    target_total = sum(row[field] for field in COUNTS[:4])
    output_total = sum(row[field] for field in COUNTS[4:8])
    return {
        "target_error": _metric(target_total - row["target_correct"], target_total, 300),
        "output_error": _metric(output_total - row["output_correct"], output_total, 150),
        "negative_segment_error": _metric(row["negative_segments_with_extra"], row["negative_segments"], 150),
        "duplicate_rate": _metric(row["output_duplicate"], output_total, 150),
    }


def diagnose_fixture(data):
    """Pure synthetic fixture arithmetic, not an attribution or real-quality gate."""
    if (type(data) is not dict or set(data) != {"schema_version", "provenance", "groups"}
            or type(data["schema_version"]) is not int or data["schema_version"] != 1
            or data["provenance"] != PROVENANCE or type(data["groups"]) is not dict
            or set(data["groups"]) != set(GROUPS)):
        raise ValueError("Invalid or incomplete invented aggregate fixture")
    return {
        "schema_version": 1,
        "scope": "invented aggregate counting exercise; groups not pooled",
        "provenance": PROVENANCE,
        "groups": {name: _group(data["groups"][name]) for name in GROUPS},
        "acceptance_decision": "BLOCKED",
        "acceptance_reason": "SYNTHETIC_NOT_REAL_EVIDENCE",
        "actual_app_accuracy": "NOT MEASURED",
        "actual_app_inference_latency": "NOT MEASURED",
        "actual_phone_peak_ram": "NOT MEASURED",
    }


if __name__ == "__main__":
    if len(sys.argv) != 1:
        sys.exit("This smoke test accepts no input files or arguments")
    print(json.dumps(diagnose_fixture(invented_fixture()), indent=2, allow_nan=False))
