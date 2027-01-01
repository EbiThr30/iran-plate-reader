"""Persisted human approval workflow for agent tasks."""

from __future__ import annotations

import json
import os
from dataclasses import dataclass
from enum import Enum
from pathlib import Path


class ApprovalError(Exception):
    """A task approval transition is invalid."""


class ApprovalState(str, Enum):
    DRAFT = "DRAFT"
    WORKER_DONE = "WORKER_DONE"
    REVIEWER_PASSED = "REVIEWER_PASSED"
    AWAITING_HUMAN = "AWAITING_HUMAN"
    APPROVED = "APPROVED"
    REJECTED = "REJECTED"
    MERGED = "MERGED"


@dataclass(frozen=True, slots=True)
class ApprovalRecord:
    task_id: str
    state: ApprovalState
    worker_report: bool = False
    reviewer_verdict: str | None = None
    note: str = ""
    identity: str = ""
    reason: str = ""


class ApprovalWorkflow:
    def __init__(self, state_path: str | os.PathLike[str]) -> None:
        path = Path(state_path)
        if not path.is_absolute():
            raise ApprovalError("Approval state path must be absolute")
        self._path = path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._records: dict[str, ApprovalRecord] = {}
        self._load()

    def _load(self) -> None:
        if not self._path.exists():
            return
        try:
            payload = json.loads(self._path.read_text(encoding="utf-8"))
            if not isinstance(payload, dict):
                raise ValueError
            for task_id, data in payload.items():
                if not isinstance(task_id, str) or not isinstance(data, dict):
                    raise ValueError
                self._records[task_id] = ApprovalRecord(
                    task_id=task_id,
                    state=ApprovalState(data["state"]),
                    worker_report=type(data.get("worker_report")) is bool and data["worker_report"],
                    reviewer_verdict=data.get("reviewer_verdict"),
                    note=data.get("note", ""),
                    identity=data.get("identity", ""),
                    reason=data.get("reason", ""),
                )
        except (OSError, json.JSONDecodeError, KeyError, TypeError, ValueError):
            raise ApprovalError("Approval state could not be loaded") from None

    def _save(self) -> None:
        payload = {
            task_id: {
                "state": record.state.value,
                "worker_report": record.worker_report,
                "reviewer_verdict": record.reviewer_verdict,
                "note": record.note,
                "identity": record.identity,
                "reason": record.reason,
            }
            for task_id, record in self._records.items()
        }
        try:
            temporary = self._path.with_suffix(self._path.suffix + ".tmp")
            temporary.write_text(
                json.dumps(payload, ensure_ascii=False, sort_keys=True),
                encoding="utf-8",
            )
            temporary.replace(self._path)
        except OSError:
            raise ApprovalError("Approval state could not be persisted") from None

    def create(self, task_id: str) -> ApprovalRecord:
        self._validate_id(task_id)
        if task_id in self._records:
            raise ApprovalError("Task approval record already exists")
        record = ApprovalRecord(task_id, ApprovalState.DRAFT)
        self._records[task_id] = record
        self._save()
        return record

    def status(self, task_id: str) -> ApprovalRecord:
        self._validate_id(task_id)
        try:
            return self._records[task_id]
        except KeyError:
            raise ApprovalError("Task approval record is not present") from None

    def mark_worker_done(self, task_id: str, *, report_exists: bool) -> ApprovalRecord:
        record = self.status(task_id)
        if type(report_exists) is not bool or not report_exists:
            raise ApprovalError("Worker done requires a worker report")
        if record.state is not ApprovalState.DRAFT:
            raise ApprovalError("Worker report can only advance a DRAFT task")
        updated = ApprovalRecord(
            task_id, ApprovalState.WORKER_DONE, worker_report=True,
            reviewer_verdict=record.reviewer_verdict,
        )
        self._records[task_id] = updated
        self._save()
        return updated

    def mark_reviewer_passed(self, task_id: str, verdict: str) -> ApprovalRecord:
        record = self.status(task_id)
        if verdict != "APPROVE":
            raise ApprovalError("Reviewer verdict must be APPROVE")
        if record.state is not ApprovalState.WORKER_DONE:
            raise ApprovalError("Reviewer pass requires WORKER_DONE")
        updated = ApprovalRecord(
            task_id,
            ApprovalState.REVIEWER_PASSED,
            worker_report=record.worker_report,
            reviewer_verdict=verdict,
        )
        self._records[task_id] = updated
        self._save()
        return updated

    def request_approval(self, task_id: str, summary: str) -> ApprovalRecord:
        record = self.status(task_id)
        if not isinstance(summary, str) or not summary.strip():
            raise ApprovalError("Approval summary must not be empty")
        if record.state is not ApprovalState.REVIEWER_PASSED:
            raise ApprovalError("Human approval requires an approved review")
        updated = ApprovalRecord(
            task_id,
            ApprovalState.AWAITING_HUMAN,
            worker_report=record.worker_report,
            reviewer_verdict=record.reviewer_verdict,
            note=summary,
        )
        self._records[task_id] = updated
        self._save()
        return updated

    def approve(self, task_id: str, user_note: str) -> ApprovalRecord:
        record = self.status(task_id)
        if record.state is not ApprovalState.AWAITING_HUMAN:
            raise ApprovalError("Approval is only allowed while awaiting human action")
        identity = os.environ.get("COPILOT_APPROVER", "").strip() or "interactive-user"
        updated = ApprovalRecord(
            task_id,
            ApprovalState.APPROVED,
            worker_report=True,
            reviewer_verdict=record.reviewer_verdict,
            note=user_note,
            identity=identity,
        )
        self._records[task_id] = updated
        self._save()
        return updated

    def reject(self, task_id: str, reason: str) -> ApprovalRecord:
        record = self.status(task_id)
        if record.state not in (
            ApprovalState.AWAITING_HUMAN,
            ApprovalState.REVIEWER_PASSED,
        ):
            raise ApprovalError("Task cannot be rejected in its current state")
        updated = ApprovalRecord(
            task_id,
            ApprovalState.REJECTED,
            worker_report=record.worker_report,
            reviewer_verdict=record.reviewer_verdict,
            reason=reason,
        )
        self._records[task_id] = updated
        self._save()
        return updated

    def is_approved(self, task_id: str) -> bool:
        return self.status(task_id).state is ApprovalState.APPROVED

    @staticmethod
    def _validate_id(task_id: str) -> None:
        if not isinstance(task_id, str) or not task_id.strip():
            raise ApprovalError("Task ID must not be empty")
