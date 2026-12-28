"""Loopback-only, read-only status dashboard."""

from __future__ import annotations

import html
import json
import threading
from collections.abc import Iterable
from dataclasses import dataclass
from enum import Enum
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from .tasks import TaskRecord, TaskStatus


class Health(str, Enum):
    UNKNOWN = "unknown"
    AVAILABLE = "available"
    UNAVAILABLE = "unavailable"


@dataclass(frozen=True)
class Snapshot:
    provider_health: Health = Health.UNKNOWN
    active_agents: int = 0
    pending_tasks: int = 0
    running_tasks: int = 0
    failed_tasks: int = 0
    task_data_available: bool = False
    agent_data_available: bool = False

    def __post_init__(self) -> None:
        if not isinstance(self.provider_health, Health):
            raise ValueError("Provider health must be a known state")
        for value in (self.active_agents, self.pending_tasks, self.running_tasks, self.failed_tasks):
            if type(value) is not int or value < 0:
                raise ValueError("Dashboard counters must be non-negative integers")
        if type(self.task_data_available) is not bool or type(self.agent_data_available) is not bool:
            raise ValueError("Availability must be a boolean")
        if not self.task_data_available and any(
            (self.pending_tasks, self.running_tasks, self.failed_tasks)
        ):
            raise ValueError("Task counts require a task snapshot")
        if not self.agent_data_available and self.active_agents:
            raise ValueError("Agent counts require an agent snapshot")


class DashboardState:
    """Thread-safe in-memory status, with no task data or model output."""

    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._snapshot = Snapshot()

    def update(self, snapshot: Snapshot) -> None:
        if not isinstance(snapshot, Snapshot):
            raise ValueError("Dashboard update requires a validated snapshot")
        with self._lock:
            self._snapshot = snapshot

    def get(self) -> Snapshot:
        with self._lock:
            return self._snapshot


def snapshot_from_tasks(
    tasks: Iterable[TaskRecord],
    *,
    provider_health: Health = Health.UNKNOWN,
    active_agents: int | None = None,
) -> Snapshot:
    """Aggregate task states without exposing task IDs or handler names."""
    counts = {status: 0 for status in TaskStatus}
    for task in tasks:
        if not isinstance(task, TaskRecord):
            raise ValueError("Dashboard tasks must be task records")
        counts[task.status] += 1
    return Snapshot(
        provider_health=provider_health,
        active_agents=active_agents if active_agents is not None else 0,
        pending_tasks=counts[TaskStatus.PENDING],
        running_tasks=counts[TaskStatus.RUNNING],
        failed_tasks=sum(
            counts[status]
            for status in (TaskStatus.FAILED, TaskStatus.BLOCKED, TaskStatus.INTERRUPTED)
        ),
        task_data_available=True,
        agent_data_available=active_agents is not None,
    )


def create_dashboard(state: DashboardState, *, port: int = 0) -> ThreadingHTTPServer:
    """Create a stopped server bound to IPv4 loopback; caller owns its lifecycle."""
    if not isinstance(state, DashboardState) or type(port) is not int or not 0 <= port <= 65535:
        raise ValueError("Dashboard state or port is invalid")

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args: object) -> None:
            return

        def _headers_allowed(self) -> bool:
            expected = f"127.0.0.1:{self.server.server_address[1]}"
            hosts = self.headers.get_all("Host", [])
            origins = self.headers.get_all("Origin", [])
            return (
                len(hosts) == 1
                and hosts[0] == expected
                and (not origins or (len(origins) == 1 and origins[0] == f"http://{expected}"))
            )

        def _send(self, status: int, content_type: str, body: bytes) -> None:
            self.send_response(status)
            self.send_header("Content-Type", content_type)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Cross-Origin-Resource-Policy", "same-origin")
            self.send_header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self) -> None:
            if not self._headers_allowed():
                self._send(403, "text/plain; charset=utf-8", b"Forbidden")
                return
            snapshot = state.get()
            values = {
                "provider_health": snapshot.provider_health.value,
                "active_agents": snapshot.active_agents,
                "pending_tasks": snapshot.pending_tasks,
                "running_tasks": snapshot.running_tasks,
                "failed_tasks": snapshot.failed_tasks,
                "task_data_available": snapshot.task_data_available,
                "agent_data_available": snapshot.agent_data_available,
            }
            if self.path == "/api/status":
                self._send(200, "application/json; charset=utf-8", json.dumps(values).encode("utf-8"))
            elif self.path == "/":
                rows = "".join(
                    f"<tr><th>{html.escape(key)}</th><td>{html.escape(str(value))}</td></tr>"
                    for key, value in values.items()
                )
                page = (
                    "<!doctype html><html lang='en'><meta charset='utf-8'>"
                    "<title>Engineering platform</title><h1>Engineering platform</h1>"
                    "<p>Read-only snapshot. Reload to refresh.</p><table>" + rows + "</table></html>"
                )
                self._send(200, "text/html; charset=utf-8", page.encode("utf-8"))
            else:
                self._send(404, "text/plain; charset=utf-8", b"Not found")

        def do_POST(self) -> None:
            self._send(405, "text/plain; charset=utf-8", b"Method not allowed")

    return ThreadingHTTPServer(("127.0.0.1", port), Handler)
