import copy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "scripts" / "evaluate_synthetic_frames.py"
FIXTURE = ROOT / "fixtures" / "synthetic-frames-conditions.json"
sys.path.insert(0, str(SCRIPT.parent))
from evaluate_synthetic_frames import evaluate_synthetic_frames, strict_json, synthetic_error_diagnostic


class SyntheticFramesTest(unittest.TestCase):
    def setUp(self):
        self.data = json.loads(FIXTURE.read_text(encoding="utf-8"))

    def test_stratified_metrics_and_provenance(self):
        report = evaluate_synthetic_frames(self.data)
        total = report["total"]
        self.assertEqual(total["counts"], {"tp": 3, "fp": 1, "fn": 1,
                                           "exact_markers": 2, "reference_characters": 32,
                                           "edit_distance": 9})
        self.assertEqual(total["marker_recall"], .75)
        self.assertEqual(total["exact_marker_rate"], .5)
        self.assertEqual(total["marker_character_error_rate"], 9 / 32)
        self.assertEqual(total["input_latency_ms"], {"count": 5, "mean": 30, "p50": 30, "p95": 50})
        low_light = report["by_condition"]["low_light"]
        self.assertEqual(low_light["counts"]["fn"], 1)
        self.assertEqual(low_light["counts"]["fp"], 1)
        self.assertEqual(low_light["marker_character_error_rate"], 1.0)
        self.assertEqual(low_light["input_latency_ms"]["mean"], 40)
        self.assertEqual(report["by_condition"]["motion_blur"]["exact_marker_rate"], 0)
        self.assertEqual(report["by_condition"]["steep_angle"]["exact_marker_rate"], 1)
        self.assertEqual(report["provenance"]["timing_source"], "invented_fixture")
        self.assertEqual(report["acceptance_decision"], "BLOCKED")
        self.assertEqual(report["acceptance_reason"], "SYNTHETIC_NOT_REAL_EVIDENCE")
        self.assertEqual(total["invented_target_error"]["error_rate"], .5)
        for field in ("actual_app_accuracy", "actual_app_preprocessing",
                      "actual_app_inference_latency", "actual_phone_peak_ram"):
            self.assertEqual(report[field], "NOT MEASURED")

    def test_empty_bucket_is_not_zero_accuracy(self):
        self.data["samples"] = self.data["samples"][:1]
        missing = evaluate_synthetic_frames(self.data)["by_condition"]["motion_blur"]
        self.assertEqual(missing["sample_count"], 0)
        self.assertIsNone(missing["marker_recall"])
        self.assertIsNone(missing["exact_marker_rate"])
        self.assertIsNone(missing["marker_character_error_rate"])
        self.assertIsNone(missing["input_latency_ms"])

    def test_rejects_nonfixture_identifiers_and_claims(self):
        for mutate in (
            lambda data: data["samples"][0].update(id="a_name"),
            lambda data: data["samples"][0].update(condition="unknown"),
            lambda data: data["samples"][0].update(latency_ms=float("nan")),
            lambda data: data["samples"][0].update(extra="not permitted"),
            lambda data: data["samples"][0]["ground_truth"][0].update(text="arbitrary"),
            lambda data: data["samples"][0]["predictions"][0].update(text="arbitrary"),
            lambda data: data["samples"][0]["predictions"][0].update(score=True),
            lambda data: data["provenance"].update(timing_source="phone"),
            lambda data: data["samples"].append(copy.deepcopy(data["samples"][0])),
        ):
            invalid = copy.deepcopy(self.data)
            mutate(invalid)
            with self.assertRaises((ValueError, TypeError)):
                evaluate_synthetic_frames(invalid)

    def test_one_prediction_cannot_match_two_identical_annotated_boxes(self):
        self.data["samples"] = self.data["samples"][:1]
        sample = self.data["samples"][0]
        sample["ground_truth"].append(copy.deepcopy(sample["ground_truth"][0]))
        result = evaluate_synthetic_frames(self.data)["total"]
        # Independent expected counts: one primary prediction, two annotated targets.
        self.assertEqual(result["counts"], {"tp": 1, "fp": 0, "fn": 1,
                                             "exact_markers": 1, "reference_characters": 16,
                                             "edit_distance": 8})
        self.assertEqual(result["marker_recall"], .5)
        self.assertEqual(result["exact_marker_rate"], .5)

    def test_duplicate_predictions_count_false_positive_not_more_exact(self):
        self.data["samples"] = self.data["samples"][:1]
        sample = self.data["samples"][0]
        sample["predictions"].append(copy.deepcopy(sample["predictions"][0]))
        result = evaluate_synthetic_frames(self.data)["total"]
        self.assertEqual(result["counts"], {"tp": 1, "fp": 1, "fn": 0,
                                             "exact_markers": 1, "reference_characters": 8,
                                             "edit_distance": 0})
        self.assertEqual(result["exact_marker_rate"], 1.)
        self.assertEqual(evaluate_synthetic_frames(self.data)["acceptance_decision"], "BLOCKED")

    def test_strict_error_boundary_and_interval_fixture_arithmetic(self):
        self.assertEqual(synthetic_error_diagnostic(3, 100)["threshold_diagnostic"],
                         "AT_OR_ABOVE_3_PERCENT")
        self.assertEqual(synthetic_error_diagnostic(30, 1000)["threshold_diagnostic"],
                         "AT_OR_ABOVE_3_PERCENT")
        self.assertEqual(synthetic_error_diagnostic(2, 100)["threshold_diagnostic"],
                         "INSUFFICIENT_FIXTURE_COUNT_OR_INTERVAL")
        self.assertEqual(synthetic_error_diagnostic(0, 1000)["threshold_diagnostic"],
                         "BELOW_3_PERCENT_INVENTED_COUNTS_ONLY")
        self.assertAlmostEqual(synthetic_error_diagnostic(0, 100)["wilson95"][1], .0369935, places=6)
        self.assertIsNone(synthetic_error_diagnostic(0, 0)["wilson95"])
        for args in ((1, 0), (False, 1), (-1, 1), (0, 0, 0)):
            with self.assertRaises(ValueError):
                synthetic_error_diagnostic(*args)

    def test_duplicate_json_keys_rejected_before_metrics(self):
        with self.assertRaises(ValueError):
            strict_json(b'{"schema_version": 1, "schema_version": 1}')
        with self.assertRaises(ValueError):
            strict_json(b'{"samples": [{"id":"s1", "id":"s2"}]}')

    def test_cli_has_deterministic_digest_and_no_invalid_content_echo(self):
        command = [sys.executable, str(SCRIPT), str(FIXTURE)]
        output = subprocess.check_output(command)
        self.assertEqual(output, subprocess.check_output(command))
        self.assertEqual(len(json.loads(output)["input_sha256"]), 64)
        self.data["samples"][0]["id"] = "do_not_echo"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "invalid.json"
            path.write_text(json.dumps(self.data), encoding="utf-8")
            failed = subprocess.run([sys.executable, str(SCRIPT), str(path)], capture_output=True)
            self.assertEqual(failed.returncode, 2)
            self.assertEqual(failed.stdout, b"")
            self.assertNotIn(b"do_not_echo", failed.stderr)


if __name__ == "__main__":
    unittest.main()
