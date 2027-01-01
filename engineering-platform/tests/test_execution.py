import tempfile
import unittest
from pathlib import Path

from engineering_platform.execution import (
    ApprovalDeniedError,
    ApprovalDecision,
    ExecutionError,
    GitWorktreeManager,
    HumanApprovalGate,
    SafeToolExecutor,
)


class ExecutionTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)

    def tearDown(self):
        self.temp.cleanup()

    def test_allowlist_and_cwd_boundaries(self):
        executor = SafeToolExecutor(root=self.root)
        with self.assertRaises(ExecutionError):
            executor.run("cmd.exe", ("echo", "unsafe"), cwd=self.root)
        outside = self.root.parent / "outside-tool-root"
        with self.assertRaises(ExecutionError):
            executor.run("python", ("--version",), cwd=outside)

    def test_human_approval_is_explicit_and_no_default_grant(self):
        def approve(action):
            return ApprovalDecision(action, False, "Denied")

        gate = HumanApprovalGate(approve_callback=approve)
        with self.assertRaises(ApprovalDeniedError):
            gate.decide("create isolated worktree")

    def test_worktree_create_requires_approval(self):
        repository = self.root / "repository"
        repository.mkdir()
        executor = SafeToolExecutor(root=self.root)
        gate = HumanApprovalGate(
            approve_callback=lambda action: ApprovalDecision(action, False)
        )
        manager = GitWorktreeManager(executor, repository, gate)
        with self.assertRaises(ApprovalDeniedError):
            manager.create("agent", "agent/one", self.root / "worktree")
