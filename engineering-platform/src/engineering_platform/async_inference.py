"""Local-only asynchronous Ollama inference over bounded HTTP responses."""

from __future__ import annotations

import asyncio
import json
import math
from urllib.parse import urlsplit

import httpx

from .router import Model


class AsyncInferenceError(Exception):
    """Base for sanitized local inference failures."""


class AsyncInferenceConfigurationError(AsyncInferenceError):
    """The local Ollama adapter has an invalid configuration."""


class AsyncInferencePolicyError(AsyncInferenceError):
    """The request violates the adapter's local-only policy."""


class AsyncInferenceRequestError(AsyncInferenceError):
    """The local Ollama request failed."""


class AsyncInferenceTimeoutError(AsyncInferenceError, TimeoutError):
    """The local Ollama request exceeded its configured deadline."""


class AsyncInferenceResponseError(AsyncInferenceError):
    """Ollama returned an unusable or oversized response."""


def _validate_endpoint(endpoint: str) -> str:
    if not isinstance(endpoint, str) or not endpoint or any(
        ord(character) < 32 for character in endpoint
    ):
        raise AsyncInferenceConfigurationError("Ollama endpoint is invalid")
    try:
        parsed = urlsplit(endpoint)
        hostname = parsed.hostname
        port = parsed.port
    except ValueError:
        raise AsyncInferenceConfigurationError("Ollama endpoint is invalid") from None
    if (
        parsed.scheme.lower() != "http"
        or hostname not in {"127.0.0.1", "::1"}
        or parsed.username is not None
        or parsed.password is not None
        or parsed.path not in {"", "/"}
        or parsed.query
        or parsed.fragment
        or "?" in endpoint
        or "#" in endpoint
        or (port is not None and not 1 <= port <= 65535)
    ):
        raise AsyncInferenceConfigurationError(
            "Ollama endpoint must be HTTP on literal loopback"
        )
    return endpoint.rstrip("/") + "/api/chat"


def _validate_positive_finite(value: object, label: str) -> float:
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise AsyncInferenceConfigurationError(
            f"{label} must be a positive finite number"
        )
    try:
        number = float(value)
    except (OverflowError, ValueError):
        raise AsyncInferenceConfigurationError(
            f"{label} must be a positive finite number"
        ) from None
    if not math.isfinite(number) or number <= 0:
        raise AsyncInferenceConfigurationError(
            f"{label} must be a positive finite number"
        )
    return number


class OllamaAsyncInference:
    """Call only Ollama's non-streaming chat API on an explicit loopback endpoint.

    Cancellation closes the local HTTP response and client. Ollama may nevertheless
    continue processing the request server-side after the client disconnects.
    """

    _READ_CHUNK_BYTES = 64 * 1024

    def __init__(
        self,
        endpoint: str = "http://127.0.0.1:11434",
        *,
        timeout_seconds: float = 30.0,
        max_response_bytes: int = 1_048_576,
        transport: httpx.AsyncBaseTransport | None = None,
    ) -> None:
        self._url = _validate_endpoint(endpoint)
        self._timeout_seconds = _validate_positive_finite(
            timeout_seconds, "Timeout"
        )
        if type(max_response_bytes) is not int or max_response_bytes < 1:
            raise AsyncInferenceConfigurationError(
                "Maximum response size must be a positive integer"
            )
        self._max_response_bytes = max_response_bytes
        self._transport = transport

    async def infer(
        self,
        *,
        prompt: str,
        system_prompt: str,
        model: Model,
        allowed_tools: frozenset[str],
        allow_cloud: bool,
    ) -> str:
        """Return response text without exposing tool execution or cloud routing."""
        del allowed_tools
        if type(allow_cloud) is not bool or allow_cloud is not False:
            raise AsyncInferencePolicyError(
                "Ollama inference requires explicit local-only consent"
            )
        if (
            not isinstance(model, Model)
            or model.local is not True
            or model.provider != "ollama"
            or model.name.lower().endswith((":cloud", "-cloud"))
        ):
            raise AsyncInferencePolicyError("Ollama requires a locally selected model")
        if (
            not isinstance(prompt, str)
            or not prompt.strip()
            or not isinstance(system_prompt, str)
            or not system_prompt.strip()
        ):
            raise AsyncInferencePolicyError("Inference prompts must not be empty")

        payload = {
            "model": model.name,
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": prompt},
            ],
            "stream": False,
        }
        try:
            async with asyncio.timeout(self._timeout_seconds):
                async with httpx.AsyncClient(
                    transport=self._transport,
                    timeout=self._timeout_seconds,
                    trust_env=False,
                    follow_redirects=False,
                ) as client:
                    async with client.stream(
                        "POST", self._url, json=payload, follow_redirects=False
                    ) as response:
                        if 300 <= response.status_code < 400:
                            raise AsyncInferenceRequestError(
                                "Ollama redirects are not allowed"
                            )
                        if not 200 <= response.status_code < 300:
                            raise AsyncInferenceRequestError(
                                "Ollama returned an unsuccessful status"
                            )
                        content_length = response.headers.get("content-length")
                        if content_length is not None:
                            try:
                                if int(content_length) > self._max_response_bytes:
                                    raise AsyncInferenceResponseError(
                                        "Ollama response exceeds the configured limit"
                                    )
                            except ValueError:
                                pass
                        chunks: list[bytes] = []
                        size = 0
                        async for chunk in response.aiter_bytes(
                            chunk_size=self._READ_CHUNK_BYTES
                        ):
                            size += len(chunk)
                            if size > self._max_response_bytes:
                                raise AsyncInferenceResponseError(
                                    "Ollama response exceeds the configured limit"
                                )
                            chunks.append(chunk)
        except asyncio.CancelledError:
            raise
        except (TimeoutError, httpx.TimeoutException):
            raise AsyncInferenceTimeoutError(
                "Ollama request timed out"
            ) from None
        except AsyncInferenceError:
            raise
        except Exception:
            raise AsyncInferenceRequestError("Ollama request failed") from None

        try:
            body = json.loads(b"".join(chunks).decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError, RecursionError):
            raise AsyncInferenceResponseError(
                "Ollama returned invalid JSON"
            ) from None
        if (
            not isinstance(body, dict)
            or not isinstance(body.get("message"), dict)
            or not isinstance(body["message"].get("content"), str)
        ):
            raise AsyncInferenceResponseError(
                "Ollama returned an invalid chat response"
            )
        return body["message"]["content"]
