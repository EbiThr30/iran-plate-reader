import asyncio
import unittest

from engineering_platform.agents import (
    AgentFailure,
    AgentFailureCode,
    AgentFramework,
    AgentInputContract,
    AgentOutputContract,
    AgentRequest,
    AgentRole,
    AgentSuccess,
    VerificationStatus,
)
from engineering_platform.router import Mode, Model
from engineering_platform.async_inference import AsyncInferenceTimeoutError


LOCAL = Model(
    "local-provider", "local-model", True, True, 4096,
    frozenset({"text", "reasoning"}), frozenset({"coding", "review"}),
)
CLOUD = Model(
    "cloud-provider", "cloud-model", False, True, 8192,
    frozenset({"text", "reasoning"}), frozenset({"coding", "review"}),
)


class FakeInference:
    def __init__(self, result="generated answer", error=None):
        self.result = result
        self.error = error
        self.calls = []

    async def infer(self, **kwargs):
        self.calls.append(kwargs)
        if self.error is not None:
            raise self.error
        return self.result


def role(name="writer", **overrides):
    values = {
        "name": name,
        "system_instructions": "Follow the static engineering policy.",
        "task_types": frozenset({"coding"}),
        "capabilities": frozenset({"text"}),
        "tool_permissions": frozenset(),
        "timeout_seconds": 1.0,
    }
    values.update(overrides)
    return AgentRole(**values)


def request(**overrides):
    values = {"task_type": "coding", "prompt": "private request"}
    values.update(overrides)
    return AgentRequest(**values)


class AgentFrameworkTest(unittest.IsolatedAsyncioTestCase):
    async def test_independent_agents_execute_concurrently(self):
        both_started = asyncio.Event()
        active = 0
        max_active = 0
        starts = 0

        class ConcurrentInference:
            async def infer(self, *, prompt, **_kwargs):
                nonlocal active, max_active, starts
                starts += 1
                active += 1
                max_active = max(max_active, active)
                if starts == 2:
                    both_started.set()
                await asyncio.wait_for(both_started.wait(), timeout=0.5)
                await asyncio.sleep(0)
                active -= 1
                return f"answer for {prompt}"

        framework = AgentFramework(
            {
                "writer": role("writer"),
                "reviewer": role(
                    "reviewer",
                    system_instructions="Review code without claiming verification.",
                    task_types=frozenset({"review"}),
                ),
            },
            [LOCAL],
            ConcurrentInference(),
        )
        writer, reviewer = await asyncio.wait_for(
            asyncio.gather(
                framework.run("writer", request()),
                framework.run(
                    "reviewer", request(task_type="review", prompt="another request")
                ),
            ),
            timeout=1,
        )

        self.assertIsInstance(writer, AgentSuccess)
        self.assertIsInstance(reviewer, AgentSuccess)
        self.assertEqual(2, starts)
        self.assertEqual(2, max_active)

    async def test_role_policy_and_contracts_are_passed_to_inference(self):
        inference = FakeInference()
        configured_role = role(
            system_instructions="Static instructions only.",
            tool_permissions=frozenset({"read_issue"}),
            input_contract=AgentInputContract(max_prompt_characters=30, max_context_tokens=20),
            output_contract=AgentOutputContract(max_text_characters=100),
        )
        framework = AgentFramework({"writer": configured_role}, [LOCAL], inference)

        result = await framework.run("writer", request())

        self.assertIsInstance(result, AgentSuccess)
        self.assertEqual("Static instructions only.", inference.calls[0]["system_prompt"])
        self.assertEqual(frozenset({"read_issue"}), inference.calls[0]["allowed_tools"])
        self.assertIs(inference.calls[0]["model"], LOCAL)
        self.assertFalse(inference.calls[0]["allow_cloud"])
        self.assertIs(VerificationStatus.NOT_VERIFIED, result.output.verification)
        self.assertNotIn("private request", repr(request()))
        self.assertNotIn("Static instructions only.", repr(configured_role))
        self.assertNotIn("generated answer", repr(result))

        too_long = await framework.run("writer", request(prompt="x" * 31))
        self.assertEqual(AgentFailureCode.INPUT_REJECTED, too_long.code)
        self.assertEqual(1, len(inference.calls))

    async def test_timeout_and_inference_error_are_typed_and_sanitized(self):
        class SlowInference:
            async def infer(self, **_kwargs):
                await asyncio.sleep(1)
                return "late"

        timeout_framework = AgentFramework(
            {"writer": role(timeout_seconds=0.01)}, [LOCAL], SlowInference()
        )
        timed_out = await timeout_framework.run("writer", request())
        self.assertEqual(AgentFailureCode.TIMED_OUT, timed_out.code)

        provider_timeout = AgentFramework(
            {"writer": role()}, [LOCAL], FakeInference(error=AsyncInferenceTimeoutError("timeout"))
        )
        self.assertEqual(
            AgentFailureCode.TIMED_OUT, (await provider_timeout.run("writer", request())).code
        )

        secret = "private provider exception"
        failed_framework = AgentFramework(
            {"writer": role()}, [LOCAL], FakeInference(error=RuntimeError(secret))
        )
        failed = await failed_framework.run("writer", request())
        self.assertEqual(AgentFailureCode.INFERENCE_FAILED, failed.code)
        self.assertNotIn(secret, repr(failed))

    async def test_bad_output_shapes_are_rejected(self):
        for invalid in ("", "  ", {"text": "not a string result"}, "x" * 5):
            with self.subTest(invalid=type(invalid).__name__):
                framework = AgentFramework(
                    {"writer": role(output_contract=AgentOutputContract(max_text_characters=4))},
                    [LOCAL],
                    FakeInference(result=invalid),
                )
                result = await framework.run("writer", request())
                self.assertEqual(AgentFailureCode.INVALID_OUTPUT, result.code)

    async def test_task_types_capabilities_and_overrides_use_fail_closed_router(self):
        no_capability = Model(
            "local-provider", "limited", True, True, 4096,
            frozenset(), frozenset({"coding"}),
        )
        inference = FakeInference()
        framework = AgentFramework({"writer": role()}, [no_capability, LOCAL, CLOUD], inference)

        wrong_task = await framework.run(
            "writer", request(task_type="review")
        )
        self.assertEqual(AgentFailureCode.TASK_NOT_ALLOWED, wrong_task.code)
        self.assertEqual(0, len(inference.calls))

        insufficient_capability = AgentFramework(
            {"writer": role()}, [no_capability], inference
        )
        denied_capability = await insufficient_capability.run("writer", request())
        self.assertEqual(AgentFailureCode.ROUTING_DENIED, denied_capability.code)
        self.assertEqual(0, len(inference.calls))

        with self.assertRaises(ValueError):
            role(model_override=("local-provider",))

        alternate = Model(
            "a-provider", "preferred-by-router", True, True, 4096,
            frozenset({"text"}), frozenset({"coding"}),
        )
        override_inference = FakeInference()
        overridden = AgentFramework(
            {
                "writer": role(
                    model_override=("local-provider", "local-model"),
                )
            },
            [alternate, LOCAL],
            override_inference,
        )
        selected = await overridden.run("writer", request())
        self.assertIsInstance(selected, AgentSuccess)
        self.assertIs(LOCAL, selected.model)

        remote_inference = FakeInference()
        remote_only = AgentFramework({"writer": role()}, [CLOUD], remote_inference)
        denied_cloud = await remote_only.run(
            "writer", request(mode=Mode.HYBRID, allow_cloud=False)
        )
        self.assertEqual(AgentFailureCode.ROUTING_DENIED, denied_cloud.code)
        consented = await remote_only.run(
            "writer", request(mode=Mode.HYBRID, allow_cloud=True)
        )
        self.assertIsInstance(consented, AgentSuccess)
        self.assertTrue(remote_inference.calls[0]["allow_cloud"])
        self.assertEqual(
            AgentFailureCode.ROUTING_DENIED,
            (await remote_only.run("writer", request(allow_cloud=True))).code,
        )

    async def test_cloud_consent_must_be_an_actual_boolean(self):
        for value in ("true", 1, None):
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    request(mode=Mode.HYBRID, allow_cloud=value)

    async def test_unknown_role_returns_failure_without_inference(self):
        inference = FakeInference()
        framework = AgentFramework({"writer": role()}, [LOCAL], inference)

        result = await framework.run("missing", request())

        self.assertEqual(
            AgentFailure("missing", AgentFailureCode.ROLE_NOT_FOUND), result
        )
        self.assertEqual([], inference.calls)
        sensitive_failure = await framework.run("private data", request())
        self.assertNotIn("private data", repr(sensitive_failure))

    async def test_role_configuration_rejects_unsafe_or_ambiguous_values(self):
        with self.assertRaises(ValueError):
            role(task_types=frozenset())
        with self.assertRaises(ValueError):
            role(timeout_seconds=True)
        with self.assertRaises(ValueError):
            role(model_override=("cloud-provider",))
        with self.assertRaises(ValueError):
            AgentRole(
                name="writer",
                system_instructions=" ",
                task_types=frozenset({"coding"}),
            )


if __name__ == "__main__":
    unittest.main()
