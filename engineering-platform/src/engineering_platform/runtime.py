"""Connect the routing policy to the built-in provider adapters."""

from .providers import (
    GenerationResult,
    OllamaProvider,
    OpenAICompatibleProvider,
    ProviderConfigurationError,
    ProviderRegistry,
)
from .router import Mode, Model, TaskRequirements, select_model


def generate(
    registry: ProviderRegistry,
    models: list[Model],
    task: TaskRequirements,
    prompt: str,
    *,
    mode: Mode = Mode.LOCAL_ONLY,
    override: tuple[str, str] | None = None,
) -> GenerationResult:
    """Route one request without retry or implicit cloud fallback."""
    model = select_model(models, task, mode, override)
    provider = registry.get(model.provider)
    if type(provider) is OllamaProvider:
        if not model.local:
            raise ProviderConfigurationError("Provider locality does not match model configuration")
    elif type(provider) is OpenAICompatibleProvider:
        if model.local:
            raise ProviderConfigurationError("Provider locality does not match model configuration")
    else:
        raise ProviderConfigurationError("Provider is not approved for routing")
    return provider.generate(
        prompt,
        model.name,
        allow_cloud=mode is Mode.HYBRID and task.allow_cloud is True,
    )
