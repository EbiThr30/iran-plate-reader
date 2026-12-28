import asyncio
import tempfile
import unittest
from pathlib import Path

from engineering_platform.reviewer import IndependentReviewer


class FakeProvider:
    def __init__(self, response):
        self.response = response

    async def review(self, prompt):
        return self.response


class ReviewerTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)

    def tearDown(self):
        self.temp.cleanup()

    async def review(self, response, diff="--- a/src/a.py\n+++ b/src/a.py\n"):
        reviewer = IndependentReviewer(FakeProvider(response))
        return await reviewer.review(
            task_id="task-1",
            worktree=self.root,
            allowed_files=("src/a.py",),
            acceptance_criteria=("tests pass",),
            diff=diff,
            test_evidence="77 tests passed",
        )

    async def test_approve_case(self):
        result = await self.review(
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],"checked_criteria":["tests pass"]}'
        )
        self.assertEqual("APPROVE", result.verdict)

    async def test_missing_test_evidence_requests_changes(self):
        reviewer = IndependentReviewer(FakeProvider(
            '{"verdict":"REQUEST_CHANGES","reasons":["Missing test evidence"],'
            '"required_fixes":["Add evidence"],"checked_criteria":[]}'
        ))
        result = await reviewer.review(
            task_id="task-1", worktree=self.root, allowed_files=("src/a.py",),
            acceptance_criteria=("tests pass",), diff="",
            test_evidence="NO TESTS",
        )
        self.assertEqual("REQUEST_CHANGES", result.verdict)

    async def test_reject_file_outside_allowed_list(self):
        result = await self.review(
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],"checked_criteria":[]}',
            diff="--- a/secret.py\n+++ b/secret.py\n",
        )
        self.assertEqual("REJECT", result.verdict)

    async def test_reject_secret_detected(self):
        result = await self.review(
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],"checked_criteria":[]}',
            diff="--- a/src/a.py\n+++ b/src/a.py\nAPI_KEY=secret",
        )
        self.assertEqual("REJECT", result.verdict)

    async def test_reject_verify_marker(self):
        reviewer = IndependentReviewer(FakeProvider(
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],"checked_criteria":[]}'
        ))
        result = await reviewer.review(
            task_id="task-1", worktree=self.root, allowed_files=("src/a.py",),
            acceptance_criteria=("tests pass",),
            diff="--- a/src/a.py\n+++ b/src/a.py\n[VERIFY]",
            test_evidence="",
        )
        self.assertEqual("REJECT", result.verdict)

    async def test_reviewer_does_not_write_worktree(self):
        before = {str(path.relative_to(self.root)) for path in self.root.rglob("*")}
        await self.review(
            '{"verdict":"APPROVE","reasons":[],"required_fixes":[],"checked_criteria":[]}'
        )
        after = {str(path.relative_to(self.root)) for path in self.root.rglob("*")}
        self.assertEqual(before, after)
