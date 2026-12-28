import unittest

from engineering_platform.agents import (
    AgentFramework, AgentRequest, AgentRole, VerificationStatus,
)
from engineering_platform.router import Model
from engineering_platform.tasks import TaskGraph, TaskStatus
from engineering_platform.workflow import AgentTask


class Inference:
    async def infer(self, **kwargs):
        return "synthetic unreviewed output"


class WorkflowTest(unittest.IsolatedAsyncioTestCase):
    async def test_successful_agent_execution_is_unverified_and_not_persisted(self):
        model = Model("ollama", "local", True, True, 4096, frozenset(), frozenset({"coding"}))
        role = AgentRole("writer", "Synthetic instructions", frozenset({"coding"}))
        framework = AgentFramework({"writer": role}, [model], Inference())
        binding = AgentTask("task-id", framework, "writer", AgentRequest("coding", "private prompt"))
        with TaskGraph(":memory:") as graph:
            graph.register_handler("agent", binding)
            graph.add_task("task-id", "agent")
            await graph.run()
            self.assertEqual(graph.get_task("task-id").status, TaskStatus.SUCCEEDED)
        self.assertEqual(binding.result.output.verification, VerificationStatus.NOT_VERIFIED)
        self.assertNotIn("private prompt", repr(binding))

    async def test_agent_failure_fails_task_and_blocks_dependents(self):
        framework = AgentFramework({}, [], Inference())
        binding = AgentTask("task-id", framework, "missing", AgentRequest("coding", "private prompt"))
        with TaskGraph(":memory:") as graph:
            graph.register_handler("agent", binding)
            graph.add_task("task-id", "agent")
            graph.add_task("dependent", "agent", dependencies=("task-id",))
            await graph.run()
            self.assertEqual(graph.get_task("task-id").status, TaskStatus.FAILED)
            self.assertEqual(graph.get_task("dependent").status, TaskStatus.BLOCKED)
        self.assertIsNone(binding.result)
