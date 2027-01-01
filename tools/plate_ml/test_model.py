"""Contract checks use synthetic arrays and never read real plates or private weights."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import numpy as np
from PIL import Image

import pelak_ml as ml


def label():
    return "".join(ml.LABELS[11] if i == 2 else ml.LABELS[0] for i in range(8))


class ModelTests(unittest.TestCase):
    def test_ctc_repeats_blank_and_low_confidence(self):
        rows = np.zeros((31, 33), dtype=np.float32)
        rows[:, 32] = 15
        for i, c in enumerate(label()):
            rows[2*i, 32] = 0
            rows[2*i, ml.LABELS.index(c)] = 15
        self.assertEqual(ml.decode(rows), label())
        rows[0] = 0
        self.assertIsNone(ml.decode(rows))

    def test_separate_condition_and_detector_miss(self):
        rows = [dict(vehicle_id="v", passage_id="a", lighting="day", moving=True, text=label(), bbox=[0, 0, 1, 1]),
                dict(vehicle_id="v", passage_id="b", lighting="night", moving=False, text=label(), bbox=[0, 0, 1, 1])]
        with patch.object(ml, "image", return_value=Image.new("RGB", (4, 4))), \
                patch.object(ml, "detect", side_effect=[[], [(0, 0, 4, 4)]]), \
                patch.object(ml, "read", return_value=label()):
            groups = ml.score(None, rows, None, None)
        self.assertEqual(groups["moving"]["missed_passages"], 1)
        self.assertIsNone(groups["day"]["reader_match_exact_rate"])
        self.assertEqual(groups["day"]["reader_gt_exact_rate"], 1)
        self.assertEqual(groups["night"]["reader_match_exact_rate"], 1)

    def test_repeat_visits_count_once_per_vehicle(self):
        rows = [dict(vehicle_id=v, passage_id=str(i), lighting="day", moving=True,
                     text=label(), bbox=[0, 0, 1, 1]) for i, v in enumerate(("v", "v", "w"))]
        with patch.object(ml, "image", return_value=Image.new("RGB", (4, 4))), \
                patch.object(ml, "detect", side_effect=[[], [(0, 0, 4, 4)], []]), \
                patch.object(ml, "read", return_value=label()):
            groups = ml.score(None, rows, None, None)
        for group in ("day", "moving"):
            self.assertEqual(groups[group]["missed_passages"], 2)
            self.assertEqual(groups[group]["vehicles"], 2)
            self.assertEqual(groups[group]["missed_vehicles"], 1)

    def test_training_receipt_hides_results_and_binds_evidence(self):
        report = dict(purpose="current-pair-host-diagnostics", split="test", lock_sha256="pin",
                      pair=ml.PINS, evaluator=ml.digest(Path(ml.__file__).read_bytes()), runtime="1.22.0",
                      diagnostics={c: {"passages": 2, "missed_passages": 1} for c in ml.CONDITIONS})
        receipt = ml.baseline_receipt(report)
        ml.check_baseline(receipt, "pin")
        self.assertEqual(receipt["diagnostics_sha256"], ml.digest(ml.encoded(report)))
        self.assertNotIn("missed_passages", json.dumps(receipt))
        receipt["diagnostics"]["day"]["missed_passages"] = 1
        with self.assertRaises(ValueError):
            ml.check_baseline(receipt, "pin")

    def test_custodian_root_rejected_before_training(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            for path in (root/"frozen/test.jsonl", root/"custodian-diagnostics.json"):
                path.parent.mkdir(exist_ok=True)
                path.touch()
                with self.assertRaisesRegex(ValueError, "separate training export"):
                    ml.training_inputs(root, "pin", "fixture")
                path.unlink()

    def test_incomplete_coverage_stops_before_inference(self):
        import pelak_data
        rows = [dict(lighting=c, moving=False) for c in ("day", "night")]
        with patch.object(ml, "approval", return_value="fixture"), \
                patch.object(pelak_data, "load_split", return_value=rows), \
                patch.object(ml, "verified") as weights:
            with self.assertRaisesRegex(ValueError, "Missing baseline group"):
                ml.baseline(None, "pin", Path("."))
            weights.assert_not_called()

    def test_baseline_required_and_training_never_loads_test(self):
        import pelak_data
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root/"font.ttf").write_bytes(b"fixture")
            receipt = dict(purpose="current-pair-host-diagnostics", split="test", lock_sha256="pin",
                           pair=ml.PINS, evaluator=ml.digest(Path(ml.__file__).read_bytes()), runtime="1.22.0",
                           diagnostics={k: {"passages": 1} for k in ml.CONDITIONS})
            raw = json.dumps(ml.baseline_receipt(receipt)).encode()
            (root/"baseline.json").write_bytes(raw)
            row = dict.fromkeys(("vehicle_id", "recording_id", "video_sha256", "passage_id", "frame_id",
                                "image_sha256"), "fixture")
            row.update(readable=True, text=label())
            with patch.object(ml, "approval", return_value="fixture"), \
                    patch.object(pelak_data, "load_split", return_value=[row]) as loader:
                with self.assertRaises(ValueError):
                    ml.training_inputs(root, "pin", "wrong")
                loader.assert_not_called()
                with self.assertRaisesRegex(ValueError, "Cross-split leakage"):
                    ml.training_inputs(root, "pin", ml.digest(raw))
                self.assertEqual([call.args[1] for call in loader.call_args_list], ["train", "val"])

    def test_grant_must_match_role_input_and_bytes(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root/"rights").mkdir()
            (root/"evidence").write_bytes(b"fixture")
            grant = dict(role="training", input_sha256="pin", approved=True, source="fixture",
                         license="fixture", reviewer="fixture", evidence="evidence",
                         evidence_sha256=ml.digest(b"fixture"))
            (root/"rights/training.json").write_text(json.dumps(grant))
            self.assertTrue(ml.approval(root, "training", "pin"))
            with self.assertRaises(ValueError):
                ml.approval(root, "training", "other")
            (root/"evidence").write_bytes(b"changed")
            with self.assertRaises(ValueError):
                ml.approval(root, "training", "pin")


if __name__ == "__main__":
    unittest.main()
