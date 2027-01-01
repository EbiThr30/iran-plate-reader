"""Explicit, fail-closed routing decisions; this module never performs inference."""

from dataclasses import dataclass
from enum import Enum


class RoutingError(ValueError):
    """No permitted model satisfies the task's requirements."""


class Mode(Enum):
    LOCAL_ONLY = "local_only"
    HYBRID = "hybrid"


@dataclass(frozen=True)
class Model:
    provider: str
    name: str
    local: bool
    available: bool
    context_tokens: int
    capabilities: frozenset[str]
    task_types: frozenset[str]

    def __post_init__(self) -> None:
        if not self.provider.strip() or not self.name.strip():
            raise ValueError("Model provider and name must not be empty")
        if type(self.local) is not bool or type(self.available) is not bool:
            raise ValueError("Model locality and availability must be booleans")
        if type(self.context_tokens) is not int or self.context_tokens < 1:
            raise ValueError("Model context must be positive")


@dataclass(frozen=True)
class TaskRequirements:
    task_type: str
    context_tokens: int
    capabilities: frozenset[str] = frozenset()
    allow_cloud: bool = False

    def __post_init__(self) -> None:
        if (
            not self.task_type.strip()
            or type(self.context_tokens) is not int
            or self.context_tokens < 0
            or type(self.allow_cloud) is not bool
        ):
            raise ValueError("Task type and context must be valid")


def select_model(
    models: list[Model],
    task: TaskRequirements,
    mode: Mode = Mode.LOCAL_ONLY,
    override: tuple[str, str] | None = None,
) -> Model:
    """Return a known capable model, preferring local, without silent cloud fallback."""
    if not isinstance(mode, Mode):
        raise ValueError("Routing mode must be explicit")
    eligible = [
        model for model in models
        if model.available
        and model.context_tokens >= task.context_tokens
        and task.capabilities <= model.capabilities
        and task.task_type in model.task_types
        and (model.local or (mode is Mode.HYBRID and task.allow_cloud))
        and (override is None or (model.provider, model.name) == override)
    ]
    if not eligible:
        raise RoutingError("No available model satisfies the permitted task requirements")
    return min(eligible, key=lambda model: (not model.local, model.provider, model.name))
