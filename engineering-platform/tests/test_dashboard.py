import http.client
import json
import threading
import unittest

from engineering_platform.dashboard import DashboardState, Health, Snapshot, create_dashboard, snapshot_from_tasks
from engineering_platform.tasks import TaskGraph


class DashboardTest(unittest.TestCase):
    def setUp(self):
        self.state = DashboardState()
        self.server = create_dashboard(self.state)
        self.port = self.server.server_address[1]
        self.thread = threading.Thread(target=self.server.serve_forever)
        self.thread.start()
        self.addCleanup(self.stop_server)

    def stop_server(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=3)

    def request(self, method, path, headers=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=3)
        try:
            connection.request(method, path, headers=headers or {})
            response = connection.getresponse()
            return response.status, response.read(), dict(response.getheaders())
        finally:
            connection.close()

    def test_dashboard_returns_only_validated_snapshot(self):
        self.state.update(Snapshot(Health.AVAILABLE, 2, 1, 2, 0, True, True))
        status, body, headers = self.request("GET", "/api/status")
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(body), {
            "provider_health": "available",
            "active_agents": 2,
            "pending_tasks": 1,
            "running_tasks": 2,
            "failed_tasks": 0,
            "task_data_available": True,
            "agent_data_available": True,
        })
        self.assertEqual(headers["Cache-Control"], "no-store")
        self.assertEqual(self.request("GET", "/")[0], 200)

    def test_rejects_foreign_host_origin_and_mutation(self):
        self.assertEqual(self.request("GET", "/", {"Host": "attacker.example"})[0], 403)
        self.assertEqual(self.request("GET", "/", {"Origin": "https://attacker.example"})[0], 403)
        self.assertEqual(self.request("POST", "/")[0], 405)
        self.assertEqual(self.request("GET", "/missing")[0], 404)

    def test_invalid_snapshots_are_rejected(self):
        with self.assertRaises(ValueError):
            Snapshot(active_agents=-1)
        with self.assertRaises(ValueError):
            Snapshot(provider_health="available")
        with self.assertRaises(ValueError):
            Snapshot(pending_tasks=1)
        with self.assertRaises(ValueError):
            self.state.update("private content")

    def test_graph_snapshot_does_not_expose_task_ids(self):
        with TaskGraph(":memory:") as graph:
            graph.add_task("private identifier", "handler")
            self.state.update(snapshot_from_tasks(graph.list_tasks()))
        status, body, _ = self.request("GET", "/api/status")
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(body)["pending_tasks"], 1)
        self.assertNotIn(b"private identifier", body)


if __name__ == "__main__":
    unittest.main()
