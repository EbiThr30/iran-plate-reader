from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from frozen_release import score

PIN = "a" * 64


class FrozenReleaseTest(unittest.TestCase):
    def setUp(self):
        day = [dict(passage_id=str(i), vehicle_id=str(i), lighting="day" if i < 20 else "night",
                    moving=i % 2 == 0, text="correct") for i in range(40)]
        self.rows = day + day
        self.records = [dict(passage_id=r["passage_id"], cards=["correct"], usable_frames=3) for r in day]
        self.run = dict(lock_sha256=PIN, apk_sha256="b" * 64, unmatched_cards=0, passages=self.records)

    def test_exact_boundary_and_overlapping_motion(self):
        for i in (0, 20):
            self.records[i].update(cards=[], usable_frames=0)
        groups = score(self.rows, self.run, PIN)["groups"]
        for key in ("day", "night"):
            self.assertEqual(groups[key]["status"], "PASS")
            self.assertEqual(groups[key]["passages"], 20)
        self.assertEqual(groups["moving"]["status"], "FAIL")
        self.assertEqual(groups["moving"]["missed"], 2)

    def test_no_omissions_duplicates_or_mixups(self):
        for records in (self.records[:-1], self.records + self.records[:1]):
            with self.assertRaises(ValueError):
                score(self.rows, dict(self.run, passages=records), PIN)
        with self.assertRaises(ValueError):
            score(self.rows, self.run, "c"*64)
        self.rows[-1] = dict(self.rows[-1], text="different")
        with self.assertRaises(ValueError):
            score(self.rows, self.run, PIN)

    def test_reject_optimistic_outcomes(self):
        self.records[0]["cards"] = ["correct"] * 2
        self.records[1]["cards"] = [None]
        group = score(self.rows, self.run, PIN)["groups"]["day"]
        self.assertEqual((group["status"], group["missed"], group["exact"]), ("FAIL", 0, 18))
        self.assertEqual(group["duplicate_passages"], 1)

    def test_empty_condition_and_false_positives(self):
        self.assertEqual(score(self.rows, dict(self.run, unmatched_cards=1), PIN)["observed_targets"], "FAIL")
        self.assertEqual(score([dict(r, moving=False) for r in self.rows], self.run, PIN)["observed_targets"], "BLOCKED")

    def test_returning_vehicle_cannot_mask_missed_vehicle(self):
        self.rows[1]["vehicle_id"] = self.rows[0]["vehicle_id"]
        self.records[3].update(cards=[], usable_frames=0)
        day = score(self.rows, self.run, PIN)["groups"]["day"]
        self.assertEqual((day["distinct_vehicles"], day["miss_rate"]), (19, 0.05))
        self.assertEqual((day["missed_vehicle_rate"], day["status"]), (1 / 19, "FAIL"))
        self.records[3].update(cards=["correct"], usable_frames=3)
        self.records[1].update(cards=[], usable_frames=0)
        day = score(self.rows, self.run, PIN)["groups"]["day"]
        self.assertEqual((day["missed_vehicles"], day["missed"], day["status"]), (0, 1, "PASS"))

    def test_proposed_text_without_a_usable_instant_is_inconsistent(self):
        self.records[0].update(cards=[None, "correct"], usable_frames=0)
        with self.assertRaises(ValueError):
            score(self.rows, self.run, PIN)
        self.records[0]["cards"] = [None]
        self.assertEqual(score(self.rows, self.run, PIN)["groups"]["day"]["zero_usable"], 1)
