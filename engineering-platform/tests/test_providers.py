from __future__ import annotations

import json
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from unittest.mock import patch

from engineering_platform.providers import (
    GenerationResult,
    HttpResponse,
    OllamaProvider,
    OpenAICompatibleProvider,
    ProviderConfigurationError,
    ProviderConsentError,
    ProviderNotFoundError,
    ProviderRegistry,
    ProviderRequestError,
    ProviderResponseError,
)


class FakeTransport:
    def __init__(self, *responses: HttpResponse) -> None:
        self.responses = list(responses)
        self.calls: list[tuple[str, str, dict[str, str], bytes | None, float]] = []

    def request(self, method, url, headers, body, timeout):
        self.calls.append((method, url, dict(headers), body, timeout))
        if not self.responses:
            raise AssertionError("Unexpected provider request")
        return self.responses.pop(0)


class ExplodingTransport:
    def request(self, method, url, headers, body, timeout):
        raise RuntimeError(f"{url} {body!r} {headers!r}")


def json_response(data: object, status: int = 200) -> HttpResponse:
    return HttpResponse(status, json.dumps(data).encode("utf-8"))


class ProviderTests(unittest.TestCase):
    def test_ollama_health_discovery_and_generation(self) -> None:
        transport = FakeTransport(
            json_response({"version": "0.5.0"}),
            json_response({"models": [{"name": "local:latest"}]}),
            json_response({"response": "ready"}),
        )
        provider = OllamaProvider(
            "http://127.0.0.1:11434", timeout=2.5, transport=transport
        )

        self.assertTrue(provider.health())
        self.assertEqual(provider.list_models(), ("local:latest",))
        result = provider.generate("private prompt", "local:latest", system_prompt="system")

        self.assertEqual(result, GenerationResult("ollama", "local:latest", "ready"))
        method, url, _, body, timeout = transport.calls[0]
        self.assertEqual((method, url, timeout), ("GET", "http://127.0.0.1:11434/api/version", 2.5))
        self.assertIsNone(body)
        request = transport.calls[2]
        self.assertEqual(request[0], "POST")
        self.assertEqual(
            json.loads(request[3]),
            {
                "model": "local:latest",
                "prompt": "private prompt",
                "stream": False,
                "system": "system",
            },
        )

    def test_ollama_rejects_non_loopback_and_invalid_timeout(self) -> None:
        for endpoint in (
            "https://127.0.0.1:11434",
            "http://example.com:11434",
            "http://127.0.0.1:11434@attacker.example",
            "http://user:password@127.0.0.1:11434",
        ):
            with self.subTest(endpoint=endpoint):
                with self.assertRaises(ProviderConfigurationError):
                    OllamaProvider(endpoint)

        for timeout in (0, -1, float("inf"), float("nan"), True):
            with self.subTest(timeout=timeout):
                with self.assertRaises(ProviderConfigurationError):
                    OllamaProvider(timeout=timeout)

    def test_ollama_validates_inputs_and_model_response(self) -> None:
        transport = FakeTransport(json_response({"models": [{"name": 4}]}))
        provider = OllamaProvider(transport=transport)
        with self.assertRaises(ProviderResponseError):
            provider.list_models()

        for prompt, model in (("", "model"), ("hello", "  ")):
            with self.subTest(prompt=prompt, model=model):
                with self.assertRaises(ProviderConfigurationError):
                    provider.generate(prompt, model)

    def test_http_errors_do_not_include_prompt_or_endpoint(self) -> None:
        secret_uri = "http://127.0.0.1:11434/private-path"
        private_prompt = "prompt-must-not-leak"
        provider = OllamaProvider(
            secret_uri,
            transport=FakeTransport(HttpResponse(503, private_prompt.encode())),
        )
        with self.assertRaises(ProviderRequestError) as raised:
            provider.generate(private_prompt, "local")
        message = str(raised.exception)
        self.assertNotIn(secret_uri, message)
        self.assertNotIn(private_prompt, message)

    def test_transport_exceptions_are_sanitized(self) -> None:
        private_uri = "http://127.0.0.1:11434/private"
        private_prompt = "private prompt"
        provider = OllamaProvider(private_uri, transport=ExplodingTransport())
        with self.assertRaises(ProviderRequestError) as raised:
            provider.generate(private_prompt, "local")
        self.assertNotIn(private_uri, str(raised.exception))
        self.assertNotIn(private_prompt, str(raised.exception))

    def test_cloud_adapter_requires_both_opt_ins_before_request(self) -> None:
        transport = FakeTransport(json_response({}))
        provider = OpenAICompatibleProvider(
            "https://api.example.test/v1", transport=transport
        )
        with patch.dict("os.environ", {"TEST_CLOUD_KEY": "not-used"}):
            with self.assertRaises(ProviderConsentError):
                provider.generate("private", "model", allow_cloud=True)
            with self.assertRaises(ProviderConsentError):
                provider.health(allow_cloud=True)
            with self.assertRaises(ProviderConsentError):
                provider.list_models(allow_cloud=True)
            self.assertEqual(transport.calls, [])

        enabled = OpenAICompatibleProvider(
            "https://api.example.test/v1",
            enabled=True,
            api_key_env="TEST_CLOUD_KEY",
            transport=transport,
        )
        with patch.dict("os.environ", {"TEST_CLOUD_KEY": "secret-value"}):
            with self.assertRaises(ProviderConsentError):
                enabled.generate("private", "model")
            with self.assertRaises(ProviderConsentError):
                enabled.generate("private", "model", allow_cloud="false")
        self.assertEqual(transport.calls, [])

    def test_provider_result_repr_does_not_expose_payload(self) -> None:
        self.assertNotIn("sensitive", repr(GenerationResult("local", "sensitive-model", "sensitive")))
        self.assertNotIn("sensitive", repr(HttpResponse(200, b"sensitive")))

    def test_injected_provider_errors_are_sanitized(self) -> None:
        class UnsafeTransport:
            def request(self, method, url, headers, body, timeout):
                raise ProviderRequestError(f"private request: {body!r}")

        with self.assertRaises(ProviderRequestError) as raised:
            OllamaProvider(transport=UnsafeTransport()).generate("sensitive", "model")
        self.assertNotIn("sensitive", str(raised.exception))

    def test_cloud_health_and_discovery_require_explicit_consent(self) -> None:
        transport = FakeTransport(
            json_response({"data": [{"id": "cloud-model"}]}),
            json_response({"data": [{"id": "cloud-model"}]}),
        )
        provider = OpenAICompatibleProvider(
            "https://api.example.test/v1",
            enabled=True,
            api_key_env="TEST_CLOUD_KEY",
            transport=transport,
        )
        with patch.dict("os.environ", {"TEST_CLOUD_KEY": "secret-value"}):
            self.assertTrue(provider.health(allow_cloud=True))
            self.assertEqual(
                provider.list_models(allow_cloud=True), ("cloud-model",)
            )
        self.assertEqual([call[0] for call in transport.calls], ["GET", "GET"])
        self.assertTrue(
            all(call[2]["Authorization"] == "Bearer secret-value" for call in transport.calls)
        )

    def test_cloud_generation_reads_key_only_for_opted_in_request(self) -> None:
        transport = FakeTransport(
            json_response({"choices": [{"message": {"content": "answer"}}]})
        )
        provider = OpenAICompatibleProvider(
            "https://api.example.test/v1",
            enabled=True,
            api_key_env="TEST_CLOUD_KEY",
            transport=transport,
        )
        with patch.dict("os.environ", {"TEST_CLOUD_KEY": "secret-value"}):
            result = provider.generate("question", "cloud-model", allow_cloud=True)

        self.assertEqual(
            result, GenerationResult("openai-compatible", "cloud-model", "answer")
        )
        method, url, headers, body, _ = transport.calls[0]
        self.assertEqual((method, url), ("POST", "https://api.example.test/v1/chat/completions"))
        self.assertEqual(headers["Authorization"], "Bearer secret-value")
        self.assertEqual(json.loads(body), {
            "model": "cloud-model",
            "messages": [{"role": "user", "content": "question"}],
        })

    def test_cloud_endpoint_requires_https_and_secret_is_not_in_errors(self) -> None:
        with self.assertRaises(ProviderConfigurationError):
            OpenAICompatibleProvider("http://api.example.test/v1", enabled=True)
        with self.assertRaises(ProviderConfigurationError):
            OpenAICompatibleProvider(
                "https://secret@api.example.test/v1", enabled=True
            )

        transport = FakeTransport(
            HttpResponse(401, b"secret-value private-prompt https://api.example.test")
        )
        provider = OpenAICompatibleProvider(
            "https://api.example.test/v1",
            enabled=True,
            api_key_env="TEST_CLOUD_KEY",
            transport=transport,
        )
        with patch.dict("os.environ", {"TEST_CLOUD_KEY": "secret-value"}):
            with self.assertRaises(ProviderRequestError) as raised:
                provider.generate("private-prompt", "model", allow_cloud=True)
        message = str(raised.exception)
        for value in ("secret-value", "private-prompt", "api.example.test"):
            self.assertNotIn(value, message)

    def test_registry_rejects_duplicate_and_unknown_names(self) -> None:
        provider = OllamaProvider(transport=FakeTransport())
        registry = ProviderRegistry()
        registry.register(provider)
        self.assertEqual(registry.names, ("ollama",))
        self.assertIs(registry.get("ollama"), provider)
        with self.assertRaises(ProviderConfigurationError):
            registry.register(provider)
        with self.assertRaises(ProviderNotFoundError):
            registry.get("missing")


class RedirectTests(unittest.TestCase):
    def test_urllib_transport_does_not_follow_redirects(self) -> None:
        hits: list[str] = []

        class RedirectHandler(BaseHTTPRequestHandler):
            def do_GET(self):
                hits.append(self.path)
                self.send_response(302)
                self.send_header("Location", "http://example.invalid/should-not-be-requested")
                self.end_headers()

            def log_message(self, format, *args):
                return

        server = ThreadingHTTPServer(("127.0.0.1", 0), RedirectHandler)
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            provider = OllamaProvider(
                f"http://127.0.0.1:{server.server_port}", timeout=1
            )
            with self.assertRaises(ProviderRequestError):
                provider.health()
            self.assertEqual(hits, ["/api/version"])
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=2)


if __name__ == "__main__":
    unittest.main()
