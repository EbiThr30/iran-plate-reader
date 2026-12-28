import json
import unittest
from unittest.mock import patch

from engineering_platform.providers import (
    HttpResponse,
    OllamaProvider,
    OpenAICompatibleProvider,
    ProviderConfigurationError,
    ProviderRegistry,
)
from engineering_platform.router import Mode, Model, RoutingError, TaskRequirements
from engineering_platform.runtime import generate


class FakeTransport:
    def __init__(self, response):
        self.response = response
        self.calls = 0

    def request(self, method, url, headers, body, timeout):
        self.calls += 1
        return HttpResponse(200, json.dumps(self.response).encode("utf-8"))


class RuntimeTest(unittest.TestCase):
    def test_routes_local_request_to_registered_adapter(self):
        transport = FakeTransport({"response": "answer"})
        registry = ProviderRegistry()
        registry.register(OllamaProvider(transport=transport))
        model = Model("ollama", "local", True, True, 4096, frozenset(), frozenset({"coding"}))
        result = generate(registry, [model], TaskRequirements("coding", 1), "question")
        self.assertEqual(result.text, "answer")
        self.assertEqual(transport.calls, 1)

    def test_cloud_request_needs_explicit_hybrid_permission(self):
        transport = FakeTransport({"choices": [{"message": {"content": "answer"}}]})
        registry = ProviderRegistry()
        registry.register(OpenAICompatibleProvider(enabled=True, api_key_env="FAKE_KEY", transport=transport))
        model = Model("openai-compatible", "remote", False, True, 4096, frozenset(), frozenset({"coding"}))
        with patch.dict("os.environ", {"FAKE_KEY": "test-key"}):
            with self.assertRaises(RoutingError):
                generate(registry, [model], TaskRequirements("coding", 1), "private", mode=Mode.HYBRID)
            self.assertEqual(transport.calls, 0)
            result = generate(
                registry, [model], TaskRequirements("coding", 1, allow_cloud=True),
                "question", mode=Mode.HYBRID,
            )
        self.assertEqual(result.text, "answer")
        self.assertEqual(transport.calls, 1)

    def test_cloud_provider_cannot_be_misrepresented_as_local(self):
        transport = FakeTransport({})
        registry = ProviderRegistry()
        registry.register(OpenAICompatibleProvider(enabled=True, transport=transport))
        model = Model("openai-compatible", "remote", True, True, 4096, frozenset(), frozenset({"coding"}))
        with self.assertRaises(ProviderConfigurationError):
            generate(registry, [model], TaskRequirements("coding", 1), "private")
        self.assertEqual(transport.calls, 0)


if __name__ == "__main__":
    unittest.main()
