import unittest

from engineering_platform.router import Mode, Model, RoutingError, TaskRequirements, select_model


class RouterTest(unittest.TestCase):
    def setUp(self):
        self.local = Model("ollama", "local", True, True, 4096, frozenset({"text"}), frozenset({"coding"}))
        self.cloud = Model("cloud", "remote", False, True, 16000, frozenset({"text"}), frozenset({"coding"}))

    def test_local_is_preferred_even_in_hybrid(self):
        task = TaskRequirements("coding", 1024, frozenset({"text"}), allow_cloud=True)
        self.assertEqual(self.local, select_model([self.cloud, self.local], task, Mode.HYBRID))

    def test_cloud_requires_both_hybrid_mode_and_explicit_task_consent(self):
        no_consent = TaskRequirements("coding", 1024)
        consent = TaskRequirements("coding", 1024, allow_cloud=True)
        for task, mode in [(no_consent, Mode.HYBRID), (consent, Mode.LOCAL_ONLY)]:
            with self.assertRaises(RoutingError):
                select_model([self.cloud], task, mode)
        self.assertEqual(self.cloud, select_model([self.cloud], consent, Mode.HYBRID))

    def test_requirements_and_override_do_not_bypass_gates(self):
        with self.assertRaises(RoutingError):
            select_model([self.local], TaskRequirements("coding", 4097))
        with self.assertRaises(RoutingError):
            select_model([self.local], TaskRequirements("coding", 1, frozenset({"vision"})))
        with self.assertRaises(RoutingError):
            select_model([self.cloud], TaskRequirements("coding", 1), override=("cloud", "remote"))
        with self.assertRaises(RoutingError):
            select_model([self.local], TaskRequirements("review", 1))

    def test_unavailable_models_are_not_selected(self):
        unavailable = Model("ollama", "down", True, False, 4096, frozenset(), frozenset({"coding"}))
        with self.assertRaises(RoutingError):
            select_model([unavailable], TaskRequirements("coding", 1))

    def test_string_flags_cannot_grant_cloud_access(self):
        with self.assertRaises(ValueError):
            TaskRequirements("coding", 1, allow_cloud="false")
        with self.assertRaises(ValueError):
            Model("cloud", "remote", "false", True, 4096, frozenset(), frozenset({"coding"}))
        with self.assertRaises(ValueError):
            select_model([self.cloud], TaskRequirements("coding", 1, allow_cloud=True), "hybrid")


if __name__ == "__main__":
    unittest.main()
