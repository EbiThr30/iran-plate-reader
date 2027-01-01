"""Bounded worker loop for approved, isolated engineering tasks."""

from __future__ import annotations

import asyncio
import json
import re
from dataclasses import dataclass
from pathlib import Path
from typing import Protocol

from .approval import ApprovalWorkflow
from .execution import SafeToolExecutor


class WorkerError(Exception):
    """A worker task cannot be executed safely."""


class WorkerProvider(Protocol):
    async def generate(self, prompt: str) -> str: ...


@dataclass(frozen=True, slots=True)
class WorkerReport:
    task_id: str
    outcome: str
    files_touched: tuple[str, ...]
    summary: str


class Worker:
    def __init__(
        self,
        *,
        provider: WorkerProvider,
        executor: SafeToolExecutor,
        approval: ApprovalWorkflow,
        timeout_seconds: float = 600.0,
    ) -> None:
        if not hasattr(provider, "generate"):
            raise WorkerError("A worker provider is required")
        if not isinstance(executor, SafeToolExecutor):
            raise WorkerError("A safe tool executor is required")
        if not isinstance(approval, ApprovalWorkflow):
            raise WorkerError("An approval workflow is required")
        if (
            isinstance(timeout_seconds, bool)
            or not isinstance(timeout_seconds, (int, float))
            or timeout_seconds <= 0
        ):
            raise WorkerError("Timeout must be positive")
        self._provider = provider
        self._executor = executor
        self._approval = approval
        self._timeout = float(timeout_seconds)

    async def run(
        self,
        *,
        task_id: str,
        worktree: str | Path,
        project_context: str,
        test_commands: tuple[tuple[str, tuple[str, ...]], ...],
    ) -> WorkerReport:
        if not isinstance(task_id, str) or not task_id.strip():
            raise WorkerError("Task ID must not be empty")
        if not self._approval.is_approved(task_id):
            raise WorkerError("Task has not received human approval")
        root = Path(worktree).resolve()
        if not root.is_dir():
            raise WorkerError("Worktree must be an existing directory")

        prompt = (
            "Produce a JSON object with {\"edits\":[{\"path\":\"relative/path\",\"content\":\"...\"}],"
            "\"summary\":\"...\"}. Only edit files inside the worktree."
            f" Project context: {project_context[:20000]}"
        )
        try:
            raw = await asyncio.wait_for(
                self._provider.generate(prompt),
                timeout=self._timeout,
            )
        except asyncio.TimeoutError:
            return WorkerReport(task_id, "FAILED", (), "Provider timeout")
        except Exception:
            return WorkerReport(task_id, "FAILED", (), "Provider failure")

        try:
            payload = json.loads(raw)
            edits = payload["edits"]
            summary = payload["summary"]
            if not isinstance(edits, list) or not isinstance(summary, str):
                raise ValueError
        except (json.JSONDecodeError, KeyError, TypeError, ValueError):
            return WorkerReport(task_id, "FAILED", (), "Invalid provider edit format")

        touched: list[str] = []
        try:
            for edit in edits:
                if not isinstance(edit, dict):
                    raise WorkerError("Invalid edit")
                relative = edit.get("path")
                content = edit.get("content")
                if not isinstance(relative, str) or not isinstance(content, str):
                    raise WorkerError("Invalid edit")
                if "\x00" in relative or relative.startswith(("/", "\\")):
                    raise WorkerError("Path escape rejected")
                target = (root / relative).resolve()
                target.relative_to(root)
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(content, encoding="utf-8")
                touched.append(relative.replace("\\", "/"))
        except (WorkerError, ValueError, OSError):
            return WorkerReport(task_id, "FAILED", tuple(touched), "Path escape or edit failure")

        for executable, arguments in test_commands:
            try:
                result = self._executor.run(executable, arguments, cwd=root)
            except Exception:
                return WorkerReport(task_id, "FAILED", tuple(touched), "Test command could not run")
            if result.returncode != 0:
                return WorkerReport(task_id, "FAILED", tuple(touched), "Test command failed")
        return WorkerReport(task_id, "DONE", tuple(touched), summary)
