"""Explicit, bounded execution and isolated Git worktrees."""

from __future__ import annotations

import os
import shutil
import subprocess
from dataclasses import dataclass
from pathlib import Path
from typing import Callable


class ExecutionError(Exception):
    """A safe execution request could not be completed."""


class ApprovalDeniedError(ExecutionError):
    """An operation was not approved by the human approval gate."""


@dataclass(frozen=True, slots=True)
class ApprovalDecision:
    action: str
    approved: bool
    reason: str = ""


class HumanApprovalGate:
    """Explicit decision gate; no operation is approved by default."""

    def __init__(self, *, approve_callback: Callable[[str], ApprovalDecision]) -> None:
        if not callable(approve_callback):
            raise TypeError("Approval callback must be callable")
        self._approve_callback = approve_callback

    def decide(self, action: str) -> ApprovalDecision:
        if not isinstance(action, str) or not action.strip():
            raise ExecutionError("Approval action must not be empty")
        decision = self._approve_callback(action)
        if not isinstance(decision, ApprovalDecision):
            raise ExecutionError("Approval callback returned an invalid decision")
        if decision.action != action or type(decision.approved) is not bool:
            raise ExecutionError("Approval callback returned an invalid decision")
        if not decision.approved:
            raise ApprovalDeniedError(decision.reason or "Operation was not approved")
        return decision


@dataclass(frozen=True, slots=True)
class ToolResult:
    returncode: int
    stdout: str
    stderr: str


class SafeToolExecutor:
    """Run allowlisted executables without a shell inside an approved root."""

    def __init__(
        self,
        *,
        root: str | os.PathLike[str],
        allowed_executables: tuple[str, ...] = (
            "git",
            "python",
            "python.exe",
            "gradlew.bat",
        ),
        timeout_seconds: float = 120.0,
    ) -> None:
        root_path = Path(root).resolve()
        if not root_path.is_dir():
            raise ExecutionError("Tool root must be an existing directory")
        if (
            isinstance(timeout_seconds, bool)
            or not isinstance(timeout_seconds, (int, float))
            or timeout_seconds <= 0
        ):
            raise ExecutionError("Timeout must be a positive number")
        names = tuple(allowed_executables)
        if any(not isinstance(name, str) or not name.strip() for name in names):
            raise ExecutionError("Allowed executable names must be non-empty")
        self._root = root_path
        self._allowed = frozenset(name.lower() for name in names)
        self._timeout = float(timeout_seconds)

    def run(
        self,
        executable: str,
        arguments: tuple[str, ...],
        *,
        cwd: str | os.PathLike[str] | None = None,
    ) -> ToolResult:
        if not isinstance(executable, str) or not executable.strip():
            raise ExecutionError("Executable must not be empty")
        if not isinstance(arguments, tuple) or any(
            not isinstance(argument, str) or "\x00" in argument
            for argument in arguments
        ):
            raise ExecutionError("Arguments must be strings without NUL characters")
        executable_name = Path(executable).name.lower()
        if executable_name not in self._allowed:
            raise ExecutionError("Executable is not allowlisted")
        resolved = shutil.which(executable)
        if resolved is None:
            raise ExecutionError("Executable is unavailable")

        cwd_path = self._root if cwd is None else (Path(cwd).resolve())
        if not cwd_path.is_dir() or not self._is_within_root(cwd_path):
            raise ExecutionError("Working directory is outside the tool root")
        try:
            completed = subprocess.run(
                [resolved, *arguments],
                cwd=str(cwd_path),
                capture_output=True,
                text=True,
                timeout=self._timeout,
                check=False,
                shell=False,
                env=os.environ.copy(),
            )
        except subprocess.TimeoutExpired:
            raise ExecutionError("Tool execution timed out") from None
        except (OSError, ValueError):
            raise ExecutionError("Tool execution failed") from None
        return ToolResult(completed.returncode, completed.stdout, completed.stderr)

    def _is_within_root(self, path: Path) -> bool:
        try:
            path.relative_to(self._root)
            return True
        except ValueError:
            return False


class GitWorktreeManager:
    """Create and remove isolated Git worktrees through the safe executor."""

    def __init__(
        self,
        executor: SafeToolExecutor,
        repository_root: str | os.PathLike[str],
        approval_gate: HumanApprovalGate,
    ) -> None:
        if not isinstance(executor, SafeToolExecutor):
            raise ExecutionError("A SafeToolExecutor is required")
        if not isinstance(approval_gate, HumanApprovalGate):
            raise ExecutionError("A HumanApprovalGate is required")
        root = Path(repository_root).resolve()
        if not root.is_dir():
            raise ExecutionError("Repository root must be an existing directory")
        self._executor = executor
        self._root = root
        self._approval = approval_gate

    def create(self, name: str, branch: str, destination: str | os.PathLike[str]) -> Path:
        if not isinstance(name, str) or not name.strip():
            raise ExecutionError("Worktree name must not be empty")
        if not isinstance(branch, str) or not branch.strip():
            raise ExecutionError("Branch must not be empty")
        destination_path = Path(destination).resolve()
        try:
            destination_path.relative_to(self._executor._root)
        except ValueError:
            raise ExecutionError("Worktree destination is outside the tool root") from None
        action = f"create isolated worktree '{name}' at '{destination_path}'"
        self._approval.decide(action)
        result = self._executor.run(
            "git",
            ("-C", str(self._root), "worktree", "add", "-b", branch, str(destination_path)),
            cwd=self._root,
        )
        if result.returncode != 0:
            raise ExecutionError("Git worktree creation failed")
        return destination_path

    def remove(self, destination: str | os.PathLike[str]) -> None:
        destination_path = Path(destination).resolve()
        action = f"remove isolated worktree '{destination_path}'"
        self._approval.decide(action)
        result = self._executor.run(
            "git",
            ("-C", str(self._root), "worktree", "remove", str(destination_path)),
            cwd=self._root,
        )
        if result.returncode != 0:
            raise ExecutionError("Git worktree removal failed")
