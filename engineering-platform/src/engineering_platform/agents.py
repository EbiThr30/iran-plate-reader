"""Configurable, in-memory agent execution over an injected async inference API."""

from __future__ import annotations

import asyncio
import math
from dataclasses import dataclass, field
from enum import Enum
from typing import Mapping, Protocol, TypeAlias

from .router import Mode, Model, RoutingError, TaskRequirements, select_model


def _name_set(value: object, label: str, *, required: bool = False) -> frozenset[str]:
    if isinstance(value, str):
        raise ValueError(f"{label} must be a collection of non-empty strings")
    try:
        names = frozenset(value)  # type: ignore[arg-type]
    except TypeError:
        raise ValueError(f"{label} must be a collection of non-empty strings") from None
    if (
        any(not isinstance(name, str) or not name.strip() for name in names)
        or (required and not names)
    ):
        raise ValueError(f"{label} must contain non-empty strings")
    return names


@dataclass(frozen=True, slots=True)
class AgentInputContract:
    """Bounds the request shape accepted by one role."""

    max_prompt_characters: int = 100_000
    max_context_tokens: int | None = None

    def __post_init__(self) -> None:
        if type(self.max_prompt_characters) is not int or self.max_prompt_characters < 1:
            raise ValueError("Maximum prompt length must be a positive integer")
        if self.max_context_tokens is not None and (
            type(self.max_context_tokens) is not int or self.max_context_tokens < 1
        ):
            raise ValueError("Maximum context must be a positive integer")


@dataclass(frozen=True, slots=True)
class AgentOutputContract:
    """Bounds generated text accepted as an agent result."""

    max_text_characters: int = 1_000_000
    allow_empty: bool = False

    def __post_init__(self) -> None:
        if type(self.max_text_characters) is not int or self.max_text_characters < 1:
            raise ValueError("Maximum output length must be a positive integer")
        if type(self.allow_empty) is not bool:
            raise ValueError("allow_empty must be a boolean")


@dataclass(frozen=True, slots=True)
class AgentRole:
    """Static policy and contracts for one independently configurable role."""

    name: str
    system_instructions: str = field(repr=False)
    task_types: frozenset[str]
    capabilities: frozenset[str] = frozenset()
    tool_permissions: frozenset[str] = frozenset()
    model_override: tuple[str, str] | None = None
    timeout_seconds: float = 30.0
    input_contract: AgentInputContract = AgentInputContract()
    output_contract: AgentOutputContract = AgentOutputContract()

    def __post_init__(self) -> None:
        if not isinstance(self.name, str) or not self.name.strip():
            raise ValueError("Role name must not be empty")
        if not isinstance(self.system_instructions, str) or not self.system_instructions.strip():
            raise ValueError("System instructions must not be empty")
        object.__setattr__(
            self, "task_types", _name_set(self.task_types, "Task types", required=True)
        )
        object.__setattr__(self, "capabilities", _name_set(self.capabilities, "Capabilities"))
        object.__setattr__(
            self, "tool_permissions", _name_set(self.tool_permissions, "Tool permissions")
        )
        timeout = self.timeout_seconds
        if isinstance(timeout, bool) or not isinstance(timeout, (int, float)):
            raise ValueError("Timeout must be a positive finite number")
        try:
            timeout = float(timeout)
        except (OverflowError, ValueError):
            raise ValueError("Timeout must be a positive finite number") from None
        if not math.isfinite(timeout) or timeout <= 0:
            raise ValueError("Timeout must be a positive finite number")
        object.__setattr__(self, "timeout_seconds", timeout)
        if self.model_override is not None and (
            not isinstance(self.model_override, tuple)
            or len(self.model_override) != 2
            or any(not isinstance(item, str) or not item.strip() for item in self.model_override)
        ):
            raise ValueError("Model override must be a provider/model pair")
        if not isinstance(self.input_contract, AgentInputContract):
            raise ValueError("input_contract must be an AgentInputContract")
        if not isinstance(self.output_contract, AgentOutputContract):
            raise ValueError("output_contract must be an AgentOutputContract")


@dataclass(frozen=True, slots=True)
class AgentRequest:
    """Validated request data; prompt contents are excluded from representations."""

    task_type: str
    prompt: str = field(repr=False)
    context_tokens: int = 1
    mode: Mode = Mode.LOCAL_ONLY
    allow_cloud: bool = False

    def __post_init__(self) -> None:
        if not isinstance(self.task_type, str) or not self.task_type.strip():
            raise ValueError("Task type must not be empty")
        if not isinstance(self.prompt, str) or not self.prompt.strip():
            raise ValueError("Prompt must not be empty")
        if type(self.context_tokens) is not int or self.context_tokens < 1:
            raise ValueError("Context token count must be a positive integer")
        if not isinstance(self.mode, Mode):
            raise ValueError("Routing mode must be explicit")
        if type(self.allow_cloud) is not bool:
            raise ValueError("Cloud consent must be a boolean")


class AsyncInference(Protocol):
    """Injected async model interface; implementations own any provider integration."""

    async def infer(
        self,
        *,
        prompt: str,
        system_prompt: str,
        model: Model,
        allowed_tools: frozenset[str],
        allow_cloud: bool,
    ) -> str: ...


class AgentFailureCode(Enum):
    ROLE_NOT_FOUND = "role_not_found"
    INPUT_REJECTED = "input_rejected"
    TASK_NOT_ALLOWED = "task_not_allowed"
    ROUTING_DENIED = "routing_denied"
    TIMED_OUT = "timed_out"
    INFERENCE_FAILED = "inference_failed"
    INVALID_OUTPUT = "invalid_output"


class VerificationStatus(Enum):
    NOT_VERIFIED = "not_verified"


@dataclass(frozen=True, slots=True)
class AgentOutput:
    text: str = field(repr=False)
    verification: VerificationStatus = field(
        default=VerificationStatus.NOT_VERIFIED, init=False
    )

    def __post_init__(self) -> None:
        if not isinstance(self.text, str):
            raise ValueError("Agent output must be text")


@dataclass(frozen=True, slots=True)
class AgentSuccess:
    role_name: str = field(repr=False)
    task_type: str = field(repr=False)
    model: Model = field(repr=False)
    output: AgentOutput


@dataclass(frozen=True, slots=True)
class AgentFailure:
    role_name: str = field(repr=False)
    code: AgentFailureCode


AgentOutcome: TypeAlias = AgentSuccess | AgentFailure


class AgentFramework:
    """Run role-scoped inference without persistence, logging, or tool execution."""

    def __init__(
        self,
        roles: Mapping[str, AgentRole],
        models: list[Model] | tuple[Model, ...],
        inference: AsyncInference,
    ) -> None:
        self._roles = dict(roles)
        if any(
            not isinstance(name, str)
            or not isinstance(role, AgentRole)
            or name != role.name
            for name, role in self._roles.items()
        ):
            raise ValueError("Role mappings must use each role's name")
        self._models = tuple(models)
        if any(not isinstance(model, Model) for model in self._models):
            raise ValueError("Models must contain router Model definitions")
        self._inference = inference

    async def run(self, role_name: str, request: AgentRequest) -> AgentOutcome:
        """Return a sanitized typed outcome; no provider exception details are retained."""
        role = self._roles.get(role_name)
        if role is None:
            return AgentFailure(role_name, AgentFailureCode.ROLE_NOT_FOUND)
        if not isinstance(request, AgentRequest):
            return AgentFailure(role_name, AgentFailureCode.INPUT_REJECTED)
        if (
            len(request.prompt) > role.input_contract.max_prompt_characters
            or (
                role.input_contract.max_context_tokens is not None
                and request.context_tokens > role.input_contract.max_context_tokens
            )
        ):
            return AgentFailure(role_name, AgentFailureCode.INPUT_REJECTED)
        if request.task_type not in role.task_types:
            return AgentFailure(role_name, AgentFailureCode.TASK_NOT_ALLOWED)

        requirements = TaskRequirements(
            task_type=request.task_type,
            context_tokens=request.context_tokens,
            capabilities=role.capabilities,
            allow_cloud=request.allow_cloud,
        )
        try:
            model = select_model(
                list(self._models),
                requirements,
                mode=request.mode,
                override=role.model_override,
            )
        except RoutingError:
            return AgentFailure(role_name, AgentFailureCode.ROUTING_DENIED)

        try:
            generated = await asyncio.wait_for(
                self._inference.infer(
                    prompt=request.prompt,
                    system_prompt=role.system_instructions,
                    model=model,
                    allowed_tools=role.tool_permissions,
                    allow_cloud=(
                        not model.local
                        and request.mode is Mode.HYBRID
                        and request.allow_cloud is True
                    ),
                ),
                timeout=role.timeout_seconds,
            )
        except asyncio.TimeoutError:
            return AgentFailure(role_name, AgentFailureCode.TIMED_OUT)
        except Exception:
            return AgentFailure(role_name, AgentFailureCode.INFERENCE_FAILED)

        contract = role.output_contract
        if (
            not isinstance(generated, str)
            or (not contract.allow_empty and not generated.strip())
            or len(generated) > contract.max_text_characters
        ):
            return AgentFailure(role_name, AgentFailureCode.INVALID_OUTPUT)
        return AgentSuccess(
            role_name=role.name,
            task_type=request.task_type,
            model=model,
            output=AgentOutput(generated),
        )
