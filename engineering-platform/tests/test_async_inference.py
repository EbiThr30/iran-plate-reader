import asyncio
import json
import unittest

import httpx

from engineering_platform.agents import AgentFramework, AgentRequest, AgentRole, AgentSuccess
from engineering_platform.async_inference import (
    AsyncInferenceConfigurationError,
    AsyncInferencePolicyError,
    AsyncInferenceRequestError,
    AsyncInferenceResponseError,
    AsyncInferenceTimeoutError,
    OllamaAsyncInference,
)
from engineering_platform.router import Model


LOCAL_MODEL = Model(
    "ollama", "local-test", True, True, 4096,
    frozenset({"text"}), frozenset({"coding"}),
)
CLOUD_MODEL = Model(
    "cloud", "remote-test", False, True, 4096,
    frozenset({"text"}), frozenset({"coding"}),
)


async def infer(adapter, *, model=LOCAL_MODEL, allow_cloud=False):
    return await adapter.infer(
        prompt="private task",
        system_prompt="Static system policy.",
        model=model,
        allowed_tools=frozenset({"read_issue"}),
        allow_cloud=allow_cloud,
    )


class AsyncOllamaInferenceTest(unittest.IsolatedAsyncioTestCase):
    async def test_two_agents_use_adapter_concurrently(self):
        started = 0
        both_started = asyncio.Event()

        async def handler(_request):
            nonlocal started
            started += 1
            if started == 2:
                both_started.set()
            await asyncio.wait_for(both_started.wait(), timeout=1)
            return httpx.Response(200, json={"message": {"content": "unverified"}})

        roles = {
            name: AgentRole(name, f"Policy for {name}", frozenset({"coding"}))
            for name in ("writer", "reviewer")
        }
        framework = AgentFramework(
            roles, [LOCAL_MODEL], OllamaAsyncInference(transport=httpx.MockTransport(handler))
        )
        results = await asyncio.wait_for(
            asyncio.gather(*(
                framework.run(name, AgentRequest("coding", "synthetic input"))
                for name in roles
            )),
            timeout=3,
        )
        self.assertEqual(started, 2)
        self.assertTrue(all(isinstance(result, AgentSuccess) for result in results))

    async def test_mock_transport_preserves_system_prompt_and_disables_tools(self):
        requests = []

        async def handler(request):
            requests.append(request)
            return httpx.Response(
                200,
                json={"message": {"content": "local answer"}},
            )

        adapter = OllamaAsyncInference(transport=httpx.MockTransport(handler))

        answer = await infer(adapter)

        payload = json.loads(requests[0].content)
        self.assertEqual("http://127.0.0.1:11434/api/chat", str(requests[0].url))
        self.assertEqual(
            [
                {"role": "system", "content": "Static system policy."},
                {"role": "user", "content": "private task"},
            ],
            payload["messages"],
        )
        self.assertEqual("local-test", payload["model"])
        self.assertFalse(payload["stream"])
        self.assertNotIn("tools", payload)
        self.assertEqual("local answer", answer)

    async def test_local_server_receives_only_fake_chat_request(self):
        received = []
        response_body = json.dumps(
            {"message": {"content": "fake local response"}}
        ).encode("utf-8")

        async def handle(reader, writer):
            try:
                headers = await reader.readuntil(b"\r\n\r\n")
                header_lines = headers.decode("ascii").split("\r\n")
                content_length = next(
                    int(line.split(":", 1)[1])
                    for line in header_lines
                    if line.lower().startswith("content-length:")
                )
                received.append(json.loads(await reader.readexactly(content_length)))
                writer.write(
                    b"HTTP/1.1 200 OK\r\n"
                    b"Content-Type: application/json\r\n"
                    + f"Content-Length: {len(response_body)}\r\n".encode("ascii")
                    + b"Connection: close\r\n\r\n"
                    + response_body
                )
                await writer.drain()
            finally:
                writer.close()
                await writer.wait_closed()

        server = await asyncio.start_server(handle, "127.0.0.1", 0)
        port = server.sockets[0].getsockname()[1]
        try:
            adapter = OllamaAsyncInference(
                f"http://127.0.0.1:{port}",
                timeout_seconds=1,
            )
            result = await infer(adapter)
        finally:
            server.close()
            await server.wait_closed()

        self.assertEqual("fake local response", result)
        self.assertEqual("Static system policy.", received[0]["messages"][0]["content"])

    async def test_rejects_non_loopback_endpoints_and_bad_limits(self):
        for endpoint in (
            "http://localhost:11434",
            "https://127.0.0.1:11434",
            "http://192.0.2.1:11434",
            "http://[::1]:11434/path",
            "http://user@127.0.0.1:11434",
            "http://127.0.0.1:11434?",
            "http://127.0.0.1:11434#",
        ):
            with self.subTest(endpoint=endpoint):
                with self.assertRaises(AsyncInferenceConfigurationError):
                    OllamaAsyncInference(endpoint)
        with self.assertRaises(AsyncInferenceConfigurationError):
            OllamaAsyncInference(timeout_seconds=True)
        with self.assertRaises(AsyncInferenceConfigurationError):
            OllamaAsyncInference(max_response_bytes=0)

    async def test_ipv6_loopback_endpoint_is_accepted(self):
        requests = []

        async def handler(request):
            requests.append(request)
            return httpx.Response(200, json={"message": {"content": "ok"}})

        adapter = OllamaAsyncInference(
            "http://[::1]:11434", transport=httpx.MockTransport(handler)
        )

        self.assertEqual("ok", await infer(adapter))
        self.assertEqual("http://[::1]:11434/api/chat", str(requests[0].url))

    async def test_cloud_model_and_non_boolean_or_true_consent_are_rejected(self):
        adapter = OllamaAsyncInference(transport=httpx.MockTransport(
            lambda _request: self.fail("Policy rejection must happen before transport")
        ))

        with self.assertRaises(AsyncInferencePolicyError):
            await infer(adapter, model=CLOUD_MODEL)
        for model in (
            Model("cloud", "remote", True, True, 4096, frozenset(), frozenset()),
            Model("ollama", "model:cloud", True, True, 4096, frozenset(), frozenset()),
            Model("ollama", "model:latest-cloud", True, True, 4096, frozenset(), frozenset()),
        ):
            with self.assertRaises(AsyncInferencePolicyError):
                await infer(adapter, model=model)
        for consent in (True, "false", 1, None):
            with self.subTest(consent=consent):
                with self.assertRaises(AsyncInferencePolicyError):
                    await infer(adapter, allow_cloud=consent)

    async def test_redirects_and_transport_errors_are_sanitized(self):
        calls = []

        async def redirect(_request):
            calls.append("redirect")
            return httpx.Response(302, headers={"Location": "https://example.invalid"})

        with self.assertRaises(AsyncInferenceRequestError) as raised:
            await infer(OllamaAsyncInference(transport=httpx.MockTransport(redirect)))
        self.assertEqual(["redirect"], calls)
        self.assertNotIn("example.invalid", str(raised.exception))

        secret = "request body or credential detail"

        async def broken(_request):
            raise RuntimeError(secret)

        with self.assertRaises(AsyncInferenceRequestError) as raised:
            await infer(OllamaAsyncInference(transport=httpx.MockTransport(broken)))
        self.assertNotIn(secret, str(raised.exception))

    async def test_response_size_and_shape_are_bounded(self):
        oversized = OllamaAsyncInference(
            max_response_bytes=16,
            transport=httpx.MockTransport(
                lambda _request: httpx.Response(200, content=b"x" * 17)
            ),
        )
        with self.assertRaises(AsyncInferenceResponseError):
            await infer(oversized)

        malformed = OllamaAsyncInference(
            transport=httpx.MockTransport(
                lambda _request: httpx.Response(200, content=b'{"message":')
            )
        )
        with self.assertRaises(AsyncInferenceResponseError):
            await infer(malformed)

        wrong_shape = OllamaAsyncInference(
            transport=httpx.MockTransport(
                lambda _request: httpx.Response(200, json={"response": "wrong API"})
            )
        )
        with self.assertRaises(AsyncInferenceResponseError):
            await infer(wrong_shape)

    async def test_slow_transport_obeys_total_deadline(self):
        async def slow(_request):
            await asyncio.sleep(1)
            return httpx.Response(200, json={"message": {"content": "late"}})

        adapter = OllamaAsyncInference(
            timeout_seconds=0.01,
            transport=httpx.MockTransport(slow),
        )
        with self.assertRaises(AsyncInferenceTimeoutError):
            await infer(adapter)

    async def test_cancellation_closes_response_stream(self):
        started = asyncio.Event()
        closed = asyncio.Event()
        transport_closed = asyncio.Event()

        class HangingStream(httpx.AsyncByteStream):
            async def __aiter__(self):
                started.set()
                await asyncio.Event().wait()
                yield b"unreachable"

            async def aclose(self):
                closed.set()

        class TrackingTransport(httpx.AsyncBaseTransport):
            async def handle_async_request(self, _request):
                return httpx.Response(200, stream=HangingStream())

            async def aclose(self):
                transport_closed.set()

        adapter = OllamaAsyncInference(
            transport=TrackingTransport()
        )
        task = asyncio.create_task(infer(adapter))
        await asyncio.wait_for(started.wait(), timeout=1)
        task.cancel()
        with self.assertRaises(asyncio.CancelledError):
            await task
        await asyncio.wait_for(closed.wait(), timeout=1)
        await asyncio.wait_for(transport_closed.wait(), timeout=1)


if __name__ == "__main__":
    unittest.main()
