import asyncio
import tempfile
import unittest
from pathlib import Path

from engineering_platform.approval import ApprovalWorkflow
from engineering_platform.execution import SafeToolExecutor
from engineering_platform.reviewer import IndependentReviewer
from engineering_platform.worker import Worker


class Provider:
    async def generate(self, prompt):
        return '{"edits":[{"path":"helper.txt","content":"verified"}],"summary":"demo edit"}'

    async def review(self, prompt):
        return (
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],' +
            '"checked_criteria":["worker report exists","tests passed"]}'
        )


class IntegrationTest(unittest.IsolatedAsyncioTestCase):
    async def test_worker_reviewer_human_flow_persists(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            worktree = root / "worktree"
            worktree.mkdir()
            approval = ApprovalWorkflow(root / "approval.json")
            approval.create("demo-task")
            approval.mark_worker_done("demo-task", report_exists=True)

            reviewer = IndependentReviewer(Provider())
            verdict = await reviewer.review(
                task_id="demo-task",
                worktree=worktree,
                allowed_files=("helper.txt",),
                acceptance_criteria=("tests passed",),
                diff="--- a/helper.txt\n+++ b/helper.txt\n",
                test_evidence="Tests: passed",
            )
            self.assertEqual("APPROVE", verdict.verdict)
            approval.mark_reviewer_passed("demo-task", verdict.verdict)
            approval.request_approval("demo-task", "demo ready")
            approval.approve("demo-task", "approved by integration test")

            approved = approval.status("demo-task")
            reopened = ApprovalWorkflow(root / "approval.json")
            self.assertEqual(approved, reopened.status("demo-task"))
