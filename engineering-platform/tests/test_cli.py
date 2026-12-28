import json
import os
import subprocess
import sys
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from unittest.mock import patch

from engineering_platform.__main__ import main

class DiscoveryCliTest(unittest.TestCase):
    def test_discovers_models_via_configured_loopback_endpoint(self):
        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                if self.path == "/api/version":
                    body = b'{"version":"test"}'
                elif self.path == "/api/tags":
                    body = b'{"models":[{"name":"local-model"}]}'
                else:
                    self.send_error(404)
                    return
                self.send_response(200)
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, format, *args):
                return

        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        thread = threading.Thread(target=server.serve_forever)
        thread.start()
        try:
            result = subprocess.run(
                [sys.executable, "-m", "engineering_platform", "--ollama-url",
                 f"http://127.0.0.1:{server.server_port}"],
                capture_output=True,
                text=True,
                timeout=10,
                env=os.environ.copy(),
            )
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=3)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(json.loads(result.stdout), {"available": True, "models": ["local-model"]})

    def test_rejects_nonlocal_endpoint_without_request(self):
        result = subprocess.run(
            [sys.executable, "-m", "engineering_platform", "--ollama-url", "http://example.test"],
            capture_output=True,
            text=True,
            timeout=10,
            env=os.environ.copy(),
        )
        self.assertEqual(result.returncode, 1)
        self.assertIn("loopback", result.stderr)

    def test_dashboard_cli_closes_server_after_interruption(self):
        with patch("sys.argv", ["engineering_platform", "--dashboard", "--port", "0"]):
            with patch("engineering_platform.dashboard.ThreadingHTTPServer.serve_forever", side_effect=KeyboardInterrupt):
                self.assertEqual(main(), 0)


if __name__ == "__main__":
    unittest.main()
