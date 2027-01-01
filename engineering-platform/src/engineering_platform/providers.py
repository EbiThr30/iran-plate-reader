"""Provider interfaces and safe HTTP adapters for local and cloud models."""

from __future__ import annotations

import ipaddress
import json
import math
import os
from dataclasses import dataclass, field
from http.client import HTTPException
from typing import Mapping, Protocol
from urllib.error import HTTPError, URLError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener


class ProviderError(Exception):
    """Base error for provider operations; messages never include request data."""


class ProviderConfigurationError(ProviderError):
    """Raised when a provider is configured with invalid or missing settings."""


class ProviderRequestError(ProviderError):
    """Raised when a provider request fails."""


class ProviderResponseError(ProviderError):
    """Raised when a provider returns an unusable response."""


class ProviderConsentError(ProviderError):
    """Raised when a cloud request has not been explicitly authorized."""


class ProviderNotFoundError(ProviderError):
    """Raised when a provider registry has no provider with the requested name."""


@dataclass(frozen=True, slots=True)
class GenerationResult:
    provider: str
    model: str = field(repr=False)
    text: str = field(repr=False)


@dataclass(frozen=True, slots=True)
class HttpResponse:
    status_code: int
    body: bytes = field(repr=False)


class JsonTransport(Protocol):
    def request(
        self,
        method: str,
        url: str,
        headers: Mapping[str, str],
        body: bytes | None,
        timeout: float,
    ) -> HttpResponse: ...


class Provider(Protocol):
    name: str

    def health(self, *, allow_cloud: bool = False) -> bool: ...

    def list_models(self, *, allow_cloud: bool = False) -> tuple[str, ...]: ...

    def generate(
        self,
        prompt: str,
        model: str,
        *,
        system_prompt: str | None = None,
        allow_cloud: bool = False,
    ) -> GenerationResult: ...


class ProviderRegistry:
    """A small in-memory registry keyed by each provider's stable name."""

    def __init__(self) -> None:
        self._providers: dict[str, Provider] = {}

    def register(self, provider: Provider, *, replace: bool = False) -> None:
        name = getattr(provider, "name", None)
        if not isinstance(name, str) or not name.strip():
            raise ProviderConfigurationError("Provider must have a non-empty name")
        if name in self._providers and not replace:
            raise ProviderConfigurationError("Provider is already registered")
        self._providers[name] = provider

    def get(self, name: str) -> Provider:
        try:
            return self._providers[name]
        except KeyError:
            raise ProviderNotFoundError("Provider is not registered") from None

    @property
    def names(self) -> tuple[str, ...]:
        return tuple(sorted(self._providers))


class _NoRedirectHandler(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):  # type: ignore[no-untyped-def]
        return None


class UrllibJsonTransport:
    """Stdlib HTTP transport that refuses redirects and bounds response size."""

    _MAX_RESPONSE_BYTES = 10 * 1024 * 1024

    def __init__(self) -> None:
        self._opener = build_opener(ProxyHandler({}), _NoRedirectHandler())

    def request(
        self,
        method: str,
        url: str,
        headers: Mapping[str, str],
        body: bytes | None,
        timeout: float,
    ) -> HttpResponse:
        request = Request(url, data=body, headers=dict(headers), method=method)
        try:
            with self._opener.open(request, timeout=timeout) as response:
                status_code = response.status
                response_body = response.read(self._MAX_RESPONSE_BYTES + 1)
        except HTTPError as error:
            if 300 <= error.code < 400:
                raise ProviderRequestError("Provider redirects are not allowed") from None
            raise ProviderRequestError(
                f"Provider returned HTTP status {error.code}"
            ) from None
        except (URLError, TimeoutError, HTTPException, OSError, ValueError):
            raise ProviderRequestError("Provider request failed") from None
        if len(response_body) > self._MAX_RESPONSE_BYTES:
            raise ProviderResponseError("Provider response is too large")
        return HttpResponse(status_code=status_code, body=response_body)


def _validate_timeout(timeout: float) -> float:
    if isinstance(timeout, bool) or not isinstance(timeout, (int, float)):
        raise ProviderConfigurationError("Timeout must be a positive finite number")
    value = float(timeout)
    if not math.isfinite(value) or value <= 0:
        raise ProviderConfigurationError("Timeout must be a positive finite number")
    return value


def _validate_base_url(url: str, *, local_only: bool) -> str:
    if not isinstance(url, str) or not url or any(ord(char) < 32 for char in url):
        raise ProviderConfigurationError("Provider endpoint is invalid")
    try:
        parsed = urlsplit(url)
        hostname = parsed.hostname
        port = parsed.port
    except ValueError:
        raise ProviderConfigurationError("Provider endpoint is invalid") from None

    expected_scheme = "http" if local_only else "https"
    if (
        parsed.scheme.lower() != expected_scheme
        or not hostname
        or parsed.username is not None
        or parsed.password is not None
        or parsed.query
        or parsed.fragment
        or (port is not None and not 1 <= port <= 65535)
    ):
        scheme_error = "Ollama endpoint must be HTTP on loopback" if local_only else (
            "Cloud endpoint must use HTTPS"
        )
        raise ProviderConfigurationError(scheme_error)

    if local_only:
        is_loopback = hostname.lower() == "localhost"
        if not is_loopback:
            try:
                is_loopback = ipaddress.ip_address(hostname).is_loopback
            except ValueError:
                is_loopback = False
        if not is_loopback:
            raise ProviderConfigurationError(
                "Ollama endpoint must be HTTP on loopback"
            )

    path = parsed.path.rstrip("/")
    netloc = parsed.netloc
    return f"{expected_scheme}://{netloc}{path}"


def _validate_text(value: str, label: str) -> str:
    if not isinstance(value, str) or not value.strip():
        raise ProviderConfigurationError(f"{label} must not be empty")
    return value


class _HttpJsonProvider:
    def __init__(
        self,
        base_url: str,
        *,
        timeout: float,
        transport: JsonTransport | None,
        local_only: bool,
    ) -> None:
        self._base_url = _validate_base_url(base_url, local_only=local_only)
        self.timeout = _validate_timeout(timeout)
        self._transport = transport if transport is not None else UrllibJsonTransport()

    def _request_json(
        self,
        method: str,
        path: str,
        *,
        payload: Mapping[str, object] | None = None,
        headers: Mapping[str, str] | None = None,
    ) -> object:
        request_headers = {"Accept": "application/json"}
        request_headers.update(headers or {})
        body = None
        if payload is not None:
            request_headers["Content-Type"] = "application/json"
            body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        try:
            response = self._transport.request(
                method,
                f"{self._base_url}{path}",
                request_headers,
                body,
                self.timeout,
            )
        except ProviderResponseError:
            raise ProviderResponseError("Provider response is invalid") from None
        except ProviderError:
            raise ProviderRequestError("Provider request failed") from None
        except Exception:
            # Transport implementations may include request bodies or headers in exceptions.
            raise ProviderRequestError("Provider request failed") from None
        if not 200 <= response.status_code < 300:
            raise ProviderRequestError(
                f"Provider returned HTTP status {response.status_code}"
            )
        try:
            return json.loads(response.body)
        except (UnicodeDecodeError, json.JSONDecodeError, TypeError):
            raise ProviderResponseError("Provider returned invalid JSON") from None


class OllamaProvider(_HttpJsonProvider):
    """Ollama native API adapter restricted to an HTTP loopback endpoint."""

    name = "ollama"

    def __init__(
        self,
        base_url: str = "http://127.0.0.1:11434",
        *,
        timeout: float = 10.0,
        transport: JsonTransport | None = None,
    ) -> None:
        super().__init__(
            base_url, timeout=timeout, transport=transport, local_only=True
        )

    def health(self, *, allow_cloud: bool = False) -> bool:
        del allow_cloud
        self._request_json("GET", "/api/version")
        return True

    def list_models(self, *, allow_cloud: bool = False) -> tuple[str, ...]:
        del allow_cloud
        response = self._request_json("GET", "/api/tags")
        if not isinstance(response, dict) or not isinstance(response.get("models"), list):
            raise ProviderResponseError("Ollama returned an invalid model list")
        models: list[str] = []
        for item in response["models"]:
            if not isinstance(item, dict) or not isinstance(item.get("name"), str):
                raise ProviderResponseError("Ollama returned an invalid model list")
            models.append(item["name"])
        return tuple(models)

    def generate(
        self,
        prompt: str,
        model: str,
        *,
        system_prompt: str | None = None,
        allow_cloud: bool = False,
    ) -> GenerationResult:
        del allow_cloud
        prompt = _validate_text(prompt, "Prompt")
        model = _validate_text(model, "Model")
        payload: dict[str, object] = {
            "model": model,
            "prompt": prompt,
            "stream": False,
        }
        if system_prompt is not None:
            payload["system"] = _validate_text(system_prompt, "System prompt")
        response = self._request_json("POST", "/api/generate", payload=payload)
        if (
            not isinstance(response, dict)
            or not isinstance(response.get("response"), str)
        ):
            raise ProviderResponseError("Ollama returned an invalid generation response")
        return GenerationResult(self.name, model, response["response"])


class OpenAICompatibleProvider(_HttpJsonProvider):
    """OpenAI-compatible cloud API adapter; opt-in is required for every call."""

    name = "openai-compatible"

    def __init__(
        self,
        base_url: str = "https://api.openai.com/v1",
        *,
        enabled: bool = False,
        timeout: float = 20.0,
        api_key_env: str = "OPENAI_API_KEY",
        transport: JsonTransport | None = None,
    ) -> None:
        if not isinstance(enabled, bool):
            raise ProviderConfigurationError("Enabled must be a boolean")
        if not isinstance(api_key_env, str) or not api_key_env.strip():
            raise ProviderConfigurationError("API key environment name is invalid")
        self.enabled = enabled
        self._api_key_env = api_key_env
        super().__init__(
            base_url, timeout=timeout, transport=transport, local_only=False
        )

    def _authorized_headers(self, allow_cloud: bool) -> dict[str, str]:
        if self.enabled is not True or allow_cloud is not True:
            raise ProviderConsentError(
                "Cloud access requires enabling the provider and explicit consent"
            )
        api_key = os.environ.get(self._api_key_env)
        if not api_key or not api_key.strip() or "\r" in api_key or "\n" in api_key:
            raise ProviderConfigurationError("Cloud API key is not configured")
        return {"Authorization": f"Bearer {api_key}"}

    def health(self, *, allow_cloud: bool = False) -> bool:
        headers = self._authorized_headers(allow_cloud)
        self._request_json("GET", "/models", headers=headers)
        return True

    def list_models(self, *, allow_cloud: bool = False) -> tuple[str, ...]:
        headers = self._authorized_headers(allow_cloud)
        response = self._request_json("GET", "/models", headers=headers)
        if not isinstance(response, dict) or not isinstance(response.get("data"), list):
            raise ProviderResponseError("Cloud provider returned an invalid model list")
        models: list[str] = []
        for item in response["data"]:
            if not isinstance(item, dict) or not isinstance(item.get("id"), str):
                raise ProviderResponseError("Cloud provider returned an invalid model list")
            models.append(item["id"])
        return tuple(models)

    def generate(
        self,
        prompt: str,
        model: str,
        *,
        system_prompt: str | None = None,
        allow_cloud: bool = False,
    ) -> GenerationResult:
        headers = self._authorized_headers(allow_cloud)
        prompt = _validate_text(prompt, "Prompt")
        model = _validate_text(model, "Model")

        messages: list[dict[str, str]] = []
        if system_prompt is not None:
            messages.append(
                {"role": "system", "content": _validate_text(system_prompt, "System prompt")}
            )
        messages.append({"role": "user", "content": prompt})
        response = self._request_json(
            "POST",
            "/chat/completions",
            payload={"model": model, "messages": messages},
            headers=headers,
        )
        if not isinstance(response, dict):
            raise ProviderResponseError("Cloud provider returned an invalid response")
        try:
            text = response["choices"][0]["message"]["content"]
        except (KeyError, IndexError, TypeError):
            raise ProviderResponseError("Cloud provider returned an invalid response") from None
        if not isinstance(text, str):
            raise ProviderResponseError("Cloud provider returned an invalid response")
        return GenerationResult(self.name, model, text)
