import importlib.util
from pathlib import Path
import sys
import subprocess
from tempfile import TemporaryDirectory
import unittest

SCRIPTS = Path(__file__).resolve().parents[1] / "scripts"
sys.path.insert(0, str(SCRIPTS))
spec = importlib.util.spec_from_file_location("field_acceptance", SCRIPTS / "field_acceptance.py")
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)


def outcomes(day, night, day_errors=0, night_errors=0):
    # Invented opaque outcomes, never real identifiers or measurements.
    ps, cards = [], []
    for condition, count, errors in (("day", day, day_errors), ("night", night, night_errors)):
        for i in range(count):
            key = f"p{len(ps)+1}"
            ps.append({"id": key, "condition": condition})
            cards.append({"passage_id": key, "exact_match": i >= errors})
    return {"schema_version": 1, "passages": ps, "cards": cards}


class FieldAcceptanceTests(unittest.TestCase):
    def test_strict_boundary_and_independent_group(self):
        r = gate.evaluate_field_gate(outcomes(100, 100, 2, 3))
        self.assertEqual(r["groups"]["day"]["status"], "PASS_EMPIRICAL")
        self.assertEqual(r["groups"]["night"]["status"], "FAIL_EMPIRICAL")
        self.assertEqual(r["gate"], "FAIL_EMPIRICAL")

    def test_never_pools_or_certifies_absent_or_tiny_group(self):
        self.assertEqual(gate.evaluate_field_gate(outcomes(100, 0))["gate"], "INSUFFICIENT")
        self.assertEqual(gate.evaluate_field_gate(outcomes(100, 19))["gate"], "INSUFFICIENT")
        self.assertEqual(gate.evaluate_field_gate(outcomes(34, 34, 1, 1))["gate"], "PASS_EMPIRICAL")

    def test_missing_duplicate_wrong_all_count_as_error(self):
        d = outcomes(34, 34)
        d["cards"].pop(0)
        d["cards"].append({"passage_id": "p2", "exact_match": True})
        d["cards"][1]["exact_match"] = False
        r = gate.evaluate_field_gate(d)
        self.assertEqual(r["groups"]["day"]["errors"], 3)
        self.assertEqual(r["gate"], "FAIL_EMPIRICAL")

    def test_unmatched_cannot_be_ignored(self):
        d = outcomes(20, 20)
        d["cards"].append({"passage_id": None, "exact_match": False})
        self.assertEqual(gate.evaluate_field_gate(d)["gate"], "FAIL_EMPIRICAL")

    def test_duplicate_keys_cli_rejected_without_echo(self):
        with TemporaryDirectory() as td:
            path = Path(td) / "opaque.json"
            path.write_text('{ "schema_version": 1, "schema_version": "PRIVATE", "passages": [], "cards": [] }')
            result = subprocess.run([sys.executable, str(SCRIPTS / "field_acceptance.py"), str(path)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 2)
            self.assertNotIn("PRIVATE", result.stderr + result.stdout)

    def test_rejects_nonopaque_data_and_lower_minimum(self):
        d = outcomes(20, 20)
        d["cards"][0]["text"] = "not allowed"
        with self.assertRaises(ValueError):
            gate.evaluate_field_gate(d)
        with self.assertRaises(ValueError):
            gate.evaluate_field_gate(outcomes(20, 20), 19)


if __name__ == "__main__":
    unittest.main()
