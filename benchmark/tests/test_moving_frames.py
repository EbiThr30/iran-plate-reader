from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from moving_frames import summarize, unique_keys


class CalibrationTest(unittest.TestCase):
    def setUp(self):
        self.data = {
            "passages": {"a": ["day", True], "b": ["night", True], "c": ["day", False]},
            "card_count": 3,
            "tracks": {"x": {"passage": "a", "usable_ns": [10, 20]},
                       "y": {"passage": "a", "usable_ns": [20, 30]},
                       "z": {"passage": "c", "usable_ns": []}},
        }

    def test_split_track_union_unreadable_and_missed(self):
        report = summarize(self.data)
        self.assertEqual(report["moving"], dict(passages=2, zero=1, usable_histogram={0: 1, 3: 1}))
        self.assertEqual(report["night"]["zero"], 1)
        self.assertEqual(report["day"]["zero"], 1)

    def test_unmatched_and_invalid(self):
        for field, value in (("passage", None), ("passage", "unknown"),
                             ("usable_ns", [True]), ("usable_ns", [-1])):
            with self.subTest(value=value), self.assertRaises(ValueError):
                summarize({**self.data, "tracks": {**self.data["tracks"],
                           "x": {**self.data["tracks"]["x"], field: value}}})

    def test_incomplete_or_duplicate_inventory(self):
        with self.assertRaises(ValueError):
            summarize({**self.data, "card_count": 4})
        with self.assertRaises(ValueError):
            unique_keys([("a", 1), ("a", 2)])
