"""Independent, read-only review of worker changes."""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Protocol


class ReviewError(Exception):
    """A review request or result is invalid."""


class ReviewProvider(Protocol):
    async def review(self, prompt: str) -> str: ...


@dataclass(frozen=True, slots=True)
class ReviewVerdict:
    verdict: str
    reasons: tuple[str, ...]
    required_fixes: tuple[str, ...]
    checked_criteria: tuple[str, ...]


class IndependentReviewer:
    def __init__(self, provider: ReviewProvider) -> None:
        if not hasattr(provider, "review"):
            raise ReviewError("A review provider is required")
        self._provider = provider

    async def review(
        self,
        *,
        task_id: str,
        worktree: str | Path,
        allowed_files: tuple[str, ...],
        acceptance_criteria: tuple[str, ...],
        diff: str,
        test_evidence: str,
    ) -> ReviewVerdict:
        if not isinstance(task_id, str) or not task_id.strip():
            raise ReviewError("Task ID must not be empty")
        root = Path(worktree).resolve()
        if not root.is_dir():
            raise ReviewError("Worktree must be an existing directory")
        if not isinstance(diff, str) or not isinstance(test_evidence, str):
            raise ReviewError("Diff and test evidence must be text")

        allowed = {path.replace("\\", "/").lstrip("./") for path in allowed_files}
        diff_paths: set[str] = set()
        for line in diff.splitlines():
            if line.startswith(("+++ ", "--- ")):
                path = line[4:].strip()
                if path != "/dev/null":
                    normalized = path.replace("\\", "/")
                    normalized = normalized.removeprefix("a/").removeprefix("b/")
                    diff_paths.add(normalized)
        outside = [
            path for path in diff_paths
            if path not in allowed
        ]
        prompt = (
            "Independent read-only code review. "
            f"Task: {task_id}. "
            f"Acceptance criteria: {json.dumps(list(acceptance_criteria))}. "
            f"Diff: {diff[:100000]}. "
            f"Test evidence: {test_evidence[:100000]}."
        )
        try:
            raw = await self._provider.review(prompt)
        except Exception:
            raise ReviewError("Reviewer provider failed") from None
        try:
            payload = json.loads(raw)
        except (json.JSONDecodeError, TypeError):
            raise ReviewError("Reviewer returned invalid JSON") from None
        if not isinstance(payload, dict):
            raise ReviewError("Reviewer returned invalid JSON")
        verdict = payload.get("verdict")
        if verdict not in {"APPROVE", "REQUEST_CHANGES", "REJECT"}:
            raise ReviewError("Reviewer verdict is invalid")
        reasons = tuple(payload.get("reasons", []))
        fixes = tuple(payload.get("required_fixes", []))
        checked = tuple(payload.get("checked_criteria", []))
        if any(not isinstance(value, tuple) for value in (reasons, fixes, checked)):
            raise ReviewError("Reviewer fields are invalid")

        if outside:
            verdict = "REJECT"
            reasons = reasons + ("Allowed-file list contains an unmodified or outside path",)
        if "[VERIFY]" in diff or "[VERIFY]" in test_evidence:
            verdict = "REJECT"
            reasons = reasons + ("Touched output contains unresolved [VERIFY] markers",)
        for secret_marker in ("API_KEY=", "Bearer ", "PRIVATE KEY"):
            if secret_marker.lower() in diff.lower():
                verdict = "REJECT"
                reasons = reasons + ("Potential secret or credential detected",)

        return ReviewVerdict(verdict, reasons, fixes, checked)
