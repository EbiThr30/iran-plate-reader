"""Connect agent outcomes to durable execution without persisting prompts or output."""

from .agents import AgentFailure, AgentFramework, AgentRequest, AgentSuccess
from .tasks import TaskContext


class AgentTaskError(Exception):
    """The agent invocation did not produce an unverified result."""


class AgentTask:
    """A single task binding; its result remains in memory and needs review."""

    def __init__(
        self,
        task_id: str,
        framework: AgentFramework,
        role_name: str,
        request: AgentRequest,
    ) -> None:
        if not isinstance(task_id, str) or not task_id.strip():
            raise ValueError("Task ID must not be empty")
        if not isinstance(role_name, str) or not role_name.strip():
            raise ValueError("Role name must not be empty")
        if not isinstance(framework, AgentFramework) or not isinstance(request, AgentRequest):
            raise ValueError("An agent framework and request are required")
        self._task_id = task_id
        self._framework = framework
        self._role_name = role_name
        self._request = request
        self._result: AgentSuccess | None = None

    @property
    def result(self) -> AgentSuccess | None:
        return self._result

    async def __call__(self, context: TaskContext) -> None:
        if context.task_id != self._task_id or self._result is not None:
            raise AgentTaskError("Agent task binding is invalid")
        outcome = await self._framework.run(self._role_name, self._request)
        if isinstance(outcome, AgentFailure):
            raise AgentTaskError("Agent invocation failed")
        self._result = outcome
