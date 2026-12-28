import tempfile
import unittest
from pathlib import Path

from engineering_platform.approval import ApprovalError, ApprovalState, ApprovalWorkflow


class ApprovalWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.path = Path(self.temp.name) / "approval.json"
        self.workflow = ApprovalWorkflow(self.path)
        self.workflow.create("task-1")

    def tearDown(self):
        self.temp.cleanup()

    def test_cannot_approve_from_draft(self):
        with self.assertRaises(ApprovalError):
            self.workflow.approve("task-1", "premature")

    def test_cannot_approve_from_worker_done(self):
        self.workflow.mark_worker_done("task-1", report_exists=True)
        with self.assertRaises(ApprovalError):
            self.workflow.approve("task-1", "premature")

    def test_full_human_transition(self):
        self.workflow.mark_worker_done("task-1", report_exists=True)
        self.workflow.mark_reviewer_passed("task-1", "APPROVE")
        self.workflow.request_approval("task-1", "ready")
        record = self.workflow.approve("task-1", "approved")
        self.assertEqual(ApprovalState.APPROVED, record.state)
        self.assertEqual("approved", record.note)

    def test_reject_records_reason(self):
        self.workflow.mark_worker_done("task-1", report_exists=True)
        self.workflow.mark_reviewer_passed("task-1", "APPROVE")
        record = self.workflow.reject("task-1", "needs more tests")
        self.assertEqual(ApprovalState.REJECTED, record.state)
        self.assertEqual("needs more tests", record.reason)

    def test_state_persists_across_restart(self):
        self.workflow.mark_worker_done("task-1", report_exists=True)
        reopened = ApprovalWorkflow(self.path)
        self.assertEqual(ApprovalState.WORKER_DONE, reopened.status("task-1").state)

    def test_deny_by_default(self):
        self.workflow.mark_worker_done("task-1", report_exists=True)
        self.workflow.mark_reviewer_passed("task-1", "APPROVE")
        reopened = ApprovalWorkflow(self.path)
        with self.assertRaises(ApprovalError):
            reopened.approve("task-1", "")

    def test_invalid_transition_is_rejected(self):
        with self.assertRaises(ApprovalError):
            self.workflow.mark_reviewer_passed("task-1", "APPROVE")

    def test_missing_worker_report_is_rejected(self):
        with self.assertRaises(ApprovalError):
            self.workflow.mark_worker_done("task-1", report_exists=False)
