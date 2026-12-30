import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from synthetic_aggregate_diagnostics import COUNTS, GROUPS, diagnose_fixture, invented_fixture


class SyntheticAggregateDiagnosticsTest(unittest.TestCase):
    def test_four_denominators_are_independent(self):
        fixture = invented_fixture()
        fixture["groups"]["nighttime"].update(
            target_correct=3, target_wrong=1, target_missed=2, target_unresolved=1,
            output_correct=3, output_wrong=1, output_extra=3, output_duplicate=2,
            negative_segments=4, negative_segments_with_extra=2,
        )
        group = diagnose_fixture(fixture)["groups"]["nighttime"]
        self.assertEqual((group["target_error"]["errors"], group["target_error"]["total"]), (4, 7))
        self.assertEqual((group["output_error"]["errors"], group["output_error"]["total"]), (6, 9))
        self.assertEqual((group["negative_segment_error"]["errors"], group["negative_segment_error"]["total"]), (2, 4))
        self.assertEqual((group["duplicate_rate"]["errors"], group["duplicate_rate"]["total"]), (2, 9))
        self.assertEqual(group["target_error"]["error_rate"], 4 / 7)

    def test_exact_three_percent_night_fails_separately(self):
        fixture = invented_fixture()
        fixture["groups"]["nighttime"].update(
            target_correct=291, target_wrong=9, output_correct=291, output_wrong=9,
        )
        report = diagnose_fixture(fixture)
        self.assertEqual(report["groups"]["nighttime"]["target_error"]["arithmetic_status"], "FAIL")
        self.assertEqual(report["groups"]["nighttime"]["output_error"]["arithmetic_status"], "FAIL")
        self.assertEqual(report["groups"]["daytime"]["target_error"]["arithmetic_status"], "BELOW_INVENTED_ONLY")
        self.assertEqual(report["acceptance_decision"], "BLOCKED")

    def test_zero_and_insufficient_buckets_block(self):
        fixture = invented_fixture()
        fixture["groups"]["motion-blur"] = dict.fromkeys(COUNTS, 0)
        fixture["groups"]["low-light"].update(
            target_correct=1, output_correct=1, negative_segments=1)
        report = diagnose_fixture(fixture)["groups"]
        for metric in report["motion-blur"].values():
            self.assertEqual(metric["arithmetic_status"], "BLOCKED")
            self.assertIsNone(metric["error_rate"])
            self.assertIsNone(metric["wilson95"])
        self.assertEqual(report["low-light"]["target_error"]["arithmetic_status"], "BLOCKED")
        self.assertEqual(report["low-light"]["target_error"]["minimum"], 300)
        self.assertEqual(report["low-light"]["negative_segment_error"]["minimum"], 150)

    def test_ideal_counts_never_accept_and_groups_not_pooled(self):
        report = diagnose_fixture(invented_fixture())
        self.assertEqual(set(report["groups"]), set(GROUPS))
        self.assertNotIn("total", report)
        self.assertEqual(report["acceptance_decision"], "BLOCKED")
        self.assertEqual(report["actual_app_accuracy"], "NOT MEASURED")
        self.assertLess(report["groups"]["daytime"]["target_error"]["wilson95"][1], .03)

    def test_missing_stratum_and_inconsistent_counts_rejected(self):
        for mutate in (
            lambda x: x["groups"].pop("reflection"),
            lambda x: x.update(provenance="real"),
            lambda x: x["groups"]["daytime"].update(output_correct=299),
            lambda x: x["groups"]["daytime"].update(target_missed=True),
            lambda x: x["groups"]["daytime"].update(negative_segments_with_extra=1),
            lambda x: x["groups"]["daytime"].update(output_duplicate=1, output_correct=0, target_correct=0),
        ):
            fixture = invented_fixture()
            mutate(fixture)
            with self.assertRaises(ValueError):
                diagnose_fixture(fixture)


if __name__ == "__main__":
    unittest.main()
