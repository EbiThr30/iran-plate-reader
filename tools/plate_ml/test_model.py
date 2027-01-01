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
        rows = [dict(passage_id="a", lighting="day", moving=True, text=label(), bbox=[0, 0, 1, 1]),
                dict(passage_id="b", lighting="night", moving=False, text=label(), bbox=[0, 0, 1, 1])]
        with patch.object(ml, "image", return_value=Image.new("RGB", (4, 4))), \
                patch.object(ml, "detect", side_effect=[[], [(0, 0, 4, 4)]]), \
                patch.object(ml, "read", return_value=label()):
            groups = ml.score(None, rows, None, None)
        self.assertEqual(groups["moving"]["missed_passages"], 1)
        self.assertIsNone(groups["day"]["reader_match_exact_rate"])
        self.assertEqual(groups["day"]["reader_gt_exact_rate"], 1)
        self.assertEqual(groups["night"]["reader_match_exact_rate"], 1)

    def test_baseline_required_and_training_never_loads_test(self):
        import pelak_data
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root/"font.ttf").write_bytes(b"fixture")
            receipt = dict(purpose="current-pair-host-diagnostics", split="test", lock_sha256="pin",
                           pair=ml.PINS, evaluator=ml.digest(Path(ml.__file__).read_bytes()), runtime="1.22.0",
                           diagnostics={k: {"passages": 1} for k in ml.CONDITIONS})
            raw = json.dumps(receipt).encode()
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
