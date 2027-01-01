import json
import tempfile
import unittest
from pathlib import Path

from engineering_platform.approval import ApprovalWorkflow
from engineering_platform.execution import SafeToolExecutor
from engineering_platform.worker import Worker


class FakeProvider:
    def __init__(self, payload):
        self.payload = payload

    async def generate(self, prompt):
        return json.dumps(self.payload)


class WorkerTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.worktree = self.root / "worktree"
        self.worktree.mkdir()
        self.approval = ApprovalWorkflow(self.root / "approval.json")
        self.approval.create("task-1")
        self.approval.mark_worker_done("task-1", report_exists=True)
        self.approval.mark_reviewer_passed("task-1", "APPROVE")
        self.approval.request_approval("task-1", "ready")
        self.approval.approve("task-1", "approved")
        self.executor = SafeToolExecutor(root=self.root)

    def tearDown(self):
        self.temp.cleanup()

    async def test_happy_path_writes_inside_worktree(self):
        worker = Worker(
            provider=FakeProvider({"edits":[{"path":"src/a.txt","content":"hello"}],"summary":"done"}),
            executor=self.executor,
            approval=self.approval,
        )
        report = await worker.run(
            task_id="task-1", worktree=self.worktree,
            project_context="small task", test_commands=(),
        )
        self.assertEqual("DONE", report.outcome)
        self.assertEqual("hello", (self.worktree / "src/a.txt").read_text())

    async def test_path_escape_rejected(self):
        worker = Worker(
            provider=FakeProvider({"edits":[{"path":"../outside.txt","content":"bad"}],"summary":"done"}),
            executor=self.executor,
            approval=self.approval,
        )
        report = await worker.run(
            task_id="task-1", worktree=self.worktree,
            project_context="small task", test_commands=(),
        )
        self.assertEqual("FAILED", report.outcome)
        self.assertFalse((self.root / "outside.txt").exists())

    async def test_approval_missing_refuses_to_start(self):
        workflow = ApprovalWorkflow(self.root / "approval2.json")
        workflow.create("task-2")
        worker = Worker(
            provider=FakeProvider({"edits":[],"summary":"done"}),
            executor=self.executor,
            approval=workflow,
        )
        with self.assertRaises(Exception):
            await worker.run(
                task_id="task-2", worktree=self.worktree,
                project_context="small task", test_commands=(),
            )

    async def test_idempotent_rerun(self):
        worker = Worker(
            provider=FakeProvider({"edits":[{"path":"a.txt","content":"same"}],"summary":"done"}),
            executor=self.executor,
            approval=self.approval,
        )
        first = await worker.run(task_id="task-1", worktree=self.worktree, project_context="", test_commands=())
        second = await worker.run(task_id="task-1", worktree=self.worktree, project_context="", test_commands=())
        self.assertEqual(first.outcome, second.outcome)
        self.assertEqual("same", (self.worktree / "a.txt").read_text())
