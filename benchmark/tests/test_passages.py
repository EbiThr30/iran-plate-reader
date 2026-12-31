import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("evaluate_passages", ROOT/"scripts"/"evaluate_passages.py")
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class PassageTests(unittest.TestCase):
    def fixture(self):
        return json.loads((ROOT/"fixtures"/"synthetic-passages.json").read_text())

    def test_strict_counts_missing_duplicate_and_wrong(self):
        result = module.evaluate_passages(self.fixture())
        total = result["total"]
        self.assertEqual(total["expected"], 4)
        self.assertEqual(total["detected"], 3)
        self.assertEqual(total["missing"], 1)
        self.assertEqual(total["duplicate_cards"], 1)
        self.assertEqual(total["single_inexact"], 1)
        self.assertEqual(total["single_exact"], 1)
        self.assertEqual(total["strict_single_exact_rate"], .25)
        self.assertEqual(result["unmatched_cards"], 1)
        self.assertEqual(result["by_condition"]["dim"]["strict_single_exact_rate"], 0)

    def test_perfect_and_empty_card_sets(self):
        data = self.fixture()
        data["cards"] = [{"passage_id": p["id"], "exact_match": True} for p in data["passages"]]
        self.assertEqual(module.evaluate_passages(data)["total"]["strict_single_exact_rate"], 1)
        data["cards"] = []
        self.assertEqual(module.evaluate_passages(data)["total"]["missing"], 4)

    def test_rejects_unexpected_and_nonopaque_data(self):
        data = self.fixture()
        data["passages"][0]["id"] = "not-opaque"
        with self.assertRaises(ValueError):
            module.evaluate_passages(data)
        data = self.fixture()
        data["cards"][0]["text"] = "not allowed"
        with self.assertRaises(ValueError):
            module.evaluate_passages(data)
        data = self.fixture()
        data["cards"][0]["passage_id"] = "p999"
        with self.assertRaises(ValueError):
            module.evaluate_passages(data)

    def test_unmatched_cannot_be_exact(self):
        data = self.fixture()
        data["cards"] = [{"passage_id": None, "exact_match": True}]
        with self.assertRaises(ValueError):
            module.evaluate_passages(data)


if __name__ == "__main__":
    unittest.main()
