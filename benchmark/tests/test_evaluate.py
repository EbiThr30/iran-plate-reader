import copy
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "scripts" / "evaluate.py"
FIXTURE = ROOT / "fixtures" / "synthetic.json"
spec = importlib.util.spec_from_file_location("evaluate", SCRIPT)
ev = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ev)


class EvaluationTests(unittest.TestCase):
    def setUp(self):
        self.data = json.loads(FIXTURE.read_text(encoding="utf-8"))

    def test_synthetic_end_to_end_and_latency(self):
        result = ev.evaluate(self.data)
        self.assertEqual(result["detection"]["vehicle"], {"tp": 1, "fp": 0, "fn": 0, "precision": 1, "recall": 1})
        self.assertEqual(result["detection"]["plate"], {"tp": 1, "fp": 1, "fn": 1, "precision": 0.5, "recall": 0.5})
        ocr = result["ocr_end_to_end"]
        self.assertEqual((ocr["reference_characters"], ocr["edit_distance"], ocr["exact_plates"]), (7, 2, 1))
        self.assertAlmostEqual(ocr["character_accuracy"], 5 / 7)
        self.assertEqual(ocr["exact_plate_accuracy"], 0.5)
        self.assertEqual(result["latency_ms"], {"count": 2, "mean": 15, "p50": 10, "p95": 20})

    def test_duplicate_predictions_and_threshold(self):
        sample = self.data["samples"][0]
        duplicate = copy.deepcopy(sample["predictions"][1])
        duplicate["score"] = 0.95
        duplicate["text"] = "wrong"
        sample["predictions"].append(duplicate)
        result = ev.evaluate(self.data, score_threshold=0.8)
        self.assertEqual(result["detection"]["plate"]["tp"], 1)
        self.assertEqual(result["detection"]["plate"]["fp"], 1)
        self.assertEqual(result["ocr_end_to_end"]["exact_plates"], 0)

    def test_iou_boundaries_and_stable_tie(self):
        self.assertEqual(ev.iou([0, 0, 2, 2], [1, 0, 3, 2]), 1 / 3)
        sample = self.data["samples"][0]
        sample["ground_truth"].append({"class": "plate", "bbox": [10, 10, 30, 20], "text": "ZZ"})
        result = ev.evaluate(self.data, iou_threshold=1)
        self.assertEqual(result["ocr_end_to_end"]["exact_plates"], 1)

    def test_empty_classes_and_insertions(self):
        self.data["samples"] = [self.data["samples"][1]]
        result = ev.evaluate(self.data)
        self.assertIsNone(result["detection"]["vehicle"]["precision"])
        self.assertIsNone(result["detection"]["vehicle"]["recall"])
        self.assertIsNone(result["detection"]["plate"]["precision"])
        self.assertEqual(result["ocr_end_to_end"]["character_accuracy"], 0)
        self.data["samples"][0]["predictions"] = [
            {"class": "plate", "bbox": [1, 1, 11, 6], "score": 1, "text": "ABCDE"}
        ]
        self.assertEqual(ev.evaluate(self.data)["ocr_end_to_end"]["character_accuracy"], -0.5)

    def test_no_reference_plates(self):
        sample = self.data["samples"][0]
        sample["ground_truth"] = []
        self.data["samples"] = [sample]
        result = ev.evaluate(self.data)
        self.assertEqual(result["detection"]["plate"]["fp"], 2)
        self.assertIsNone(result["detection"]["plate"]["recall"])
        self.assertIsNone(result["ocr_end_to_end"]["character_accuracy"])
        self.assertIsNone(result["ocr_end_to_end"]["exact_plate_accuracy"])

    def test_one_to_one_vehicle_matching_multiple_boxes(self):
        data = copy.deepcopy(self.data)
        data["samples"] = [
            {
                "id": "one-to-one-vehicles",
                "latency_ms": 5,
                "ground_truth": [
                    {"class": "vehicle", "bbox": [0, 0, 50, 50]},
                    {"class": "vehicle", "bbox": [60, 60, 110, 110]},
                    {"class": "vehicle", "bbox": [120, 120, 170, 170]},
                ],
                "predictions": [
                    {"class": "vehicle", "bbox": [0, 0, 50, 50], "score": 0.9, "text": ""},
                    {"class": "vehicle", "bbox": [60, 60, 110, 110], "score": 0.8, "text": ""},
                    {"class": "vehicle", "bbox": [120, 120, 170, 170], "score": 0.7, "text": ""},
                ],
            }
        ]
        result = ev.evaluate(data)
        self.assertEqual(result["detection"]["vehicle"], {"tp": 3, "fp": 0, "fn": 0, "precision": 1.0, "recall": 1.0})
        self.assertEqual(result["detection"]["plate"], {"tp": 0, "fp": 0, "fn": 0, "precision": None, "recall": None})

    def test_missed_plate_fn_ocr_denominator_contribution(self):
        data = copy.deepcopy(self.data)
        data["samples"] = [
            {
                "id": "missed-plate-fn",
                "latency_ms": 8,
                "ground_truth": [
                    {"class": "plate", "bbox": [0, 0, 20, 10], "text": "آ۱۲ب"},
                ],
                "predictions": [],
            }
        ]
        result = ev.evaluate(data)
        self.assertEqual(result["detection"]["plate"], {"tp": 0, "fp": 0, "fn": 1, "precision": None, "recall": 0.0})
        ocr = result["ocr_end_to_end"]
        self.assertEqual(ocr["ground_truth_plates"], 1)
        self.assertEqual(ocr["reference_characters"], 4)
        self.assertEqual(ocr["edit_distance"], 4)
        self.assertEqual(ocr["character_accuracy"], 0.0)
        self.assertEqual(ocr["exact_plates"], 0)
        self.assertEqual(ocr["exact_plate_accuracy"], 0.0)

    def test_unmatched_fp_plate_text_excluded_from_ocr_denominators(self):
        data = copy.deepcopy(self.data)
        data["samples"] = [
            {
                "id": "fp-plate-excluded-ocr",
                "latency_ms": 6,
                "ground_truth": [],
                "predictions": [
                    {"class": "plate", "bbox": [0, 0, 10, 5], "score": 0.9, "text": "ABCDE"},
                    {"class": "plate", "bbox": [11, 0, 21, 5], "score": 0.8, "text": "ف synthetic"},
                ],
            }
        ]
        result = ev.evaluate(data)
        self.assertEqual(result["detection"]["plate"], {"tp": 0, "fp": 2, "fn": 0, "precision": 0.0, "recall": None})
        ocr = result["ocr_end_to_end"]
        self.assertEqual(ocr["ground_truth_plates"], 0)
        self.assertEqual(ocr["reference_characters"], 0)
        self.assertEqual(ocr["edit_distance"], 0)
        self.assertIsNone(ocr["character_accuracy"])
        self.assertEqual(ocr["exact_plates"], 0)
        self.assertIsNone(ocr["exact_plate_accuracy"])

    def test_zero_denominators_yield_null_for_empty_ground_truth(self):
        data = copy.deepcopy(self.data)
        data["samples"] = [
            {
                "id": "zero-denominator",
                "latency_ms": 3,
                "ground_truth": [],
                "predictions": [
                    {"class": "vehicle", "bbox": [0, 0, 10, 10], "score": 0.5, "text": ""},
                    {"class": "plate", "bbox": [0, 0, 10, 10], "score": 0.5, "text": "XY"},
                ],
            }
        ]
        result = ev.evaluate(data)
        self.assertEqual(result["detection"]["vehicle"], {"tp": 0, "fp": 1, "fn": 0, "precision": 0.0, "recall": None})
        self.assertEqual(result["detection"]["plate"], {"tp": 0, "fp": 1, "fn": 0, "precision": 0.0, "recall": None})
        self.assertIsNone(result["ocr_end_to_end"]["character_accuracy"])
        self.assertIsNone(result["ocr_end_to_end"]["exact_plate_accuracy"])

    def test_tp_fp_fn_review_counts_across_multiple_samples(self):
        data = copy.deepcopy(self.data)
        data["samples"] = [
            {
                "id": "review-sample-1",
                "latency_ms": 4,
                "ground_truth": [
                    {"class": "plate", "bbox": [0, 0, 10, 10], "text": "آ۱۲ب"},
                ],
                "predictions": [
                    {"class": "plate", "bbox": [0, 0, 10, 10], "score": 0.9, "text": "آ۱۲ب"},
                ],
            },
            {
                "id": "review-sample-2",
                "latency_ms": 4,
                "ground_truth": [
                    {"class": "plate", "bbox": [0, 0, 10, 10], "text": "۱۲ب۳۴"},
                ],
                "predictions": [],
            },
            {
                "id": "review-sample-3",
                "latency_ms": 4,
                "ground_truth": [],
                "predictions": [
                    {"class": "plate", "bbox": [0, 0, 10, 10], "score": 0.9, "text": "XYZ"},
                ],
            },
        ]
        result = ev.evaluate(data)
        plate = result["detection"]["plate"]
        self.assertEqual(plate["tp"], 1)
        self.assertEqual(plate["fp"], 1)
        self.assertEqual(plate["fn"], 1)
        self.assertEqual(plate["precision"], 0.5)
        self.assertEqual(plate["recall"], 0.5)
        ocr = result["ocr_end_to_end"]
        self.assertEqual(ocr["ground_truth_plates"], 2)
        self.assertEqual(ocr["reference_characters"], 9)
        self.assertEqual(ocr["edit_distance"], 5)
        self.assertAlmostEqual(ocr["character_accuracy"], 1 - 5 / 9)
        self.assertEqual(ocr["exact_plates"], 1)
        self.assertEqual(ocr["exact_plate_accuracy"], 0.5)

    def test_normalization_and_edit_distance(self):
        self.assertEqual(ev.normalize(" ١۲ي ك "), "12ی ک")
        self.assertEqual(ev.distance("ABC", "AXCD"), 2)

    def test_invalid_inputs_fail_closed(self):
        for mutate in (
            lambda d: d["samples"].append(copy.deepcopy(d["samples"][0])),
            lambda d: d["samples"][0].pop("predictions"),
            lambda d: d["samples"][0].update(latency_ms=float("nan")),
            lambda d: d["samples"][0]["ground_truth"][0].update(bbox=[0, 0, 0, 1]),
            lambda d: d["samples"][0]["ground_truth"][1].update(text=" "),
            lambda d: d["samples"][0]["predictions"][0].update(score=True),
        ):
            data = copy.deepcopy(self.data)
            mutate(data)
            with self.assertRaises(ValueError):
                ev.evaluate(data)
        for threshold in (0, -0.1, 1.1, float("nan")):
            with self.assertRaises(ValueError):
                ev.evaluate(self.data, iou_threshold=threshold)

    def test_normalization_and_edit_distance(self):
        self.assertEqual(ev.normalize(" ١۲ي ك "), "12ی ک")
        self.assertEqual(ev.distance("ABC", "AXCD"), 2)

    def test_cli_is_deterministic_and_reports_input_hash(self):
        command = [sys.executable, str(SCRIPT), str(FIXTURE)]
        first = subprocess.check_output(command)
        self.assertEqual(first, subprocess.check_output(command))
        self.assertEqual(len(json.loads(first)["input_sha256"]), 64)
        failed = subprocess.run(command + ["--iou", "0"], capture_output=True)
        self.assertEqual(failed.returncode, 2)
        self.assertEqual(failed.stdout, b"")
        self.assertIn(b"iou_threshold", failed.stderr)

    def test_external_memory_measurement_is_reported_with_provenance(self):
        memory = {
            "peak_bytes": 123456,
            "metric": "peak_pss",
            "measurement_method": "device profiler",
            "scope": "full pipeline",
        }
        self.assertNotIn("memory", ev.evaluate(self.data))
        self.data["memory"] = memory
        self.assertEqual(ev.evaluate(self.data)["memory"], memory)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "samples.json"
            path.write_text(json.dumps(self.data), encoding="utf-8")
            output = subprocess.check_output([sys.executable, str(SCRIPT), str(path)])
            self.assertEqual(json.loads(output)["memory"], memory)
        for field, invalid in (
            ("peak_bytes", True),
            ("peak_bytes", -1),
            ("metric", ""),
            ("measurement_method", None),
            ("scope", " "),
        ):
            data = copy.deepcopy(self.data)
            data["memory"][field] = invalid
            with self.assertRaises(ValueError):
                ev.evaluate(data)

    def test_passage_continuous_appearance_across_frames(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
                {
                    "id": "frame-2",
                    "timestamp_ms": 500,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [5, 5, 55, 35], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [5, 5, 55, 35], "score": 0.85, "text": "12ب34"},
                    ],
                },
                {
                    "id": "frame-3",
                    "timestamp_ms": 1000,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [10, 10, 60, 40], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [10, 10, 60, 40], "score": 0.8, "text": "12ب34"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 1)
        self.assertEqual(passages["pred_passages"], 1)
        self.assertEqual(passages["matched_passages"], 1)
        self.assertEqual(passages["missed_passages"], 0)
        self.assertEqual(passages["duplicate_passages"], 0)
        self.assertEqual(passages["unmatched_passages"], 0)

    def test_passage_missed_when_no_prediction(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [],
                },
            ],
        }
        result = ev.evaluate(data)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 1)
        self.assertEqual(passages["pred_passages"], 0)
        self.assertEqual(passages["matched_passages"], 0)
        self.assertEqual(passages["missed_passages"], 1)
        self.assertEqual(passages["duplicate_passages"], 0)
        self.assertEqual(passages["unmatched_passages"], 0)

    def test_passage_duplicate_prediction_extra_record(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.8, "text": "wrong"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 1)
        self.assertEqual(passages["pred_passages"], 2)
        self.assertEqual(passages["matched_passages"], 1)
        self.assertEqual(passages["missed_passages"], 0)
        self.assertEqual(passages["duplicate_passages"], 1)
        self.assertEqual(passages["unmatched_passages"], 0)

    def test_passage_unmatched_prediction_no_gt(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "XYZ"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 0)
        self.assertEqual(passages["pred_passages"], 1)
        self.assertEqual(passages["matched_passages"], 0)
        self.assertEqual(passages["missed_passages"], 0)
        self.assertEqual(passages["duplicate_passages"], 0)
        self.assertEqual(passages["unmatched_passages"], 1)

    def test_passage_split_when_time_gap_exceeds_threshold(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
                {
                    "id": "frame-2",
                    "timestamp_ms": 5000,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data, time_gap_ms=2000)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 2)
        self.assertEqual(passages["pred_passages"], 2)
        self.assertEqual(passages["matched_passages"], 2)

    def test_passage_invalid_time_gap_fails(self):
        with self.assertRaises(ValueError):
            ev.evaluate(self.data, time_gap_ms=-1)
        with self.assertRaises(ValueError):
            ev.evaluate(self.data, time_gap_ms=float("nan"))

    def test_passage_invalid_iou_threshold_fails(self):
        with self.assertRaises(ValueError):
            ev.evaluate(self.data, passage_iou_threshold=0)
        with self.assertRaises(ValueError):
            ev.evaluate(self.data, passage_iou_threshold=1.1)

    def test_passage_output_includes_all_fields(self):
        result = ev.evaluate(self.data)
        self.assertIn("time_gap_ms", result)
        self.assertIn("passage_iou_threshold", result)
        self.assertIn("passages", result)
        self.assertIn("vehicle", result["passages"])
        self.assertIn("plate", result["passages"])
        for kind in ("vehicle", "plate"):
            p = result["passages"][kind]
            self.assertIn("gt_passages", p)
            self.assertIn("pred_passages", p)
            self.assertIn("matched_passages", p)
            self.assertIn("missed_passages", p)
            self.assertIn("duplicate_passages", p)
            self.assertIn("unmatched_passages", p)
            self.assertIn("review_count", p)

    def test_passage_no_timestamps_uses_input_order(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
                {
                    "id": "frame-2",
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        passages = result["passages"]["plate"]
        self.assertEqual(passages["gt_passages"], 1)
        self.assertEqual(passages["pred_passages"], 1)
        self.assertEqual(passages["matched_passages"], 1)

    def test_passage_review_count_for_text_mismatch(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "wrong"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        self.assertEqual(result["passages"]["plate"]["review_count"], 1)

    def test_passage_review_count_zero_for_match(self):
        data = {
            "schema_version": 1,
            "samples": [
                {
                    "id": "frame-1",
                    "timestamp_ms": 0,
                    "latency_ms": 5,
                    "ground_truth": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "text": "۱۲ب۳۴"},
                    ],
                    "predictions": [
                        {"class": "plate", "bbox": [0, 0, 50, 30], "score": 0.9, "text": "12ب34"},
                    ],
                },
            ],
        }
        result = ev.evaluate(data)
        self.assertEqual(result["passages"]["plate"]["review_count"], 0)
        self.assertEqual(result["passages"]["vehicle"]["review_count"], 0)


if __name__ == "__main__":
    unittest.main()
