import asyncio
import os
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from engineering_platform import tasks
from engineering_platform.tasks import (
    DependencyCycleError,
    FailureCategory,
    TaskGraph,
    TaskDatabaseInUseError,
    TaskStatus,
    TaskStoreError,
    TaskValidationError,
)


class TaskGraphTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.database = Path(self.directory.name) / "tasks.sqlite"

    async def test_dependencies_run_in_order(self):
        graph = TaskGraph(self.database)
        events = []

        async def first(context):
            events.append(context.task_id)

        async def second(context):
            self.assertEqual(["first"], events)
            self.assertEqual(("first",), context.dependency_ids)
            events.append(context.task_id)

        graph.register_handler("first-handler", first)
        graph.register_handler("second-handler", second)
        graph.add_task("first", "first-handler")
        graph.add_task("second", "second-handler", dependencies=("first",))

        result = await graph.run()

        self.assertEqual(["first", "second"], events)
        self.assertTrue(
            all(record.status is TaskStatus.SUCCEEDED for record in result)
        )
        graph.close()

    async def test_independent_tasks_execute_concurrently_within_limit(self):
        graph = TaskGraph(self.database, max_concurrency=2)
        both_started = asyncio.Event()
        active = 0
        max_active = 0
        starts = 0

        async def worker(_context):
            nonlocal active, max_active, starts
            active += 1
            starts += 1
            max_active = max(max_active, active)
            if starts >= 2:
                both_started.set()
            await both_started.wait()
            await asyncio.sleep(0)
            active -= 1

        graph.register_handler("worker", worker)
        for task_id in ("one", "two", "three"):
            graph.add_task(task_id, "worker")

        await asyncio.wait_for(graph.run(), timeout=2)

        self.assertEqual(3, starts)
        self.assertEqual(2, max_active)
        graph.close()

    async def test_task_state_persists_after_reopen(self):
        graph = TaskGraph(self.database)

        async def worker(_context):
            return "not persisted"

        graph.register_handler("worker", worker)
        graph.add_task("durable", "worker")
        await graph.run()
        graph.close()

        reopened = TaskGraph(self.database)
        record = reopened.get_task("durable")
        self.assertEqual(TaskStatus.SUCCEEDED, record.status)
        self.assertIsNone(record.failure_category)
        reopened.close()

    async def test_restart_marks_running_task_interrupted_without_retry(self):
        graph = TaskGraph(self.database)
        graph.add_task("running", "registered-later")
        graph.add_task("dependent", "registered-later", dependencies=("running",))
        graph.close()
        connection = sqlite3.connect(self.database)
        try:
            connection.execute(
                "UPDATE tasks SET status = 'running' WHERE task_id = ?",
                ("running",),
            )
            connection.commit()
        finally:
            connection.close()

        reopened = TaskGraph(self.database)
        self.assertEqual(TaskStatus.INTERRUPTED, reopened.get_task("running").status)
        self.assertEqual(
            FailureCategory.INTERRUPTED,
            reopened.get_task("running").failure_category,
        )
        self.assertEqual(TaskStatus.BLOCKED, reopened.get_task("dependent").status)
        called = False

        async def handler(_context):
            nonlocal called
            called = True

        reopened.register_handler("registered-later", handler)
        await reopened.run()
        self.assertFalse(called)
        self.assertEqual(TaskStatus.INTERRUPTED, reopened.get_task("running").status)
        reopened.close()

    async def test_handler_failure_is_categorized_and_blocks_dependents(self):
        graph = TaskGraph(self.database)
        secret = "sensitive exception detail"

        async def fail(_context):
            raise RuntimeError(secret)

        async def dependent(_context):
            self.fail("A failed prerequisite must not run")

        graph.register_handler("handler", fail)
        graph.register_handler("dependent", dependent)
        graph.add_task("failure", "handler")
        graph.add_task("after", "dependent", dependencies=("failure",))

        result = await graph.run()

        records = {record.task_id: record for record in result}
        self.assertEqual(TaskStatus.FAILED, records["failure"].status)
        self.assertEqual(FailureCategory.HANDLER_FAILED, records["failure"].failure_category)
        self.assertEqual(TaskStatus.BLOCKED, records["after"].status)
        self.assertEqual(
            FailureCategory.PREREQUISITE_FAILED, records["after"].failure_category
        )
        graph.close()
        connection = sqlite3.connect(self.database)
        try:
            persisted = repr(connection.execute("SELECT * FROM tasks").fetchall())
        finally:
            connection.close()
        self.assertNotIn(secret, persisted)

    async def test_cancellation_is_persisted_and_dependents_are_blocked(self):
        graph = TaskGraph(self.database)
        started = asyncio.Event()

        async def wait_forever(_context):
            started.set()
            await asyncio.Event().wait()

        async def dependent(_context):
            self.fail("A cancelled prerequisite must not run")

        graph.register_handler("wait", wait_forever)
        graph.register_handler("dependent", dependent)
        graph.add_task("active", "wait")
        graph.add_task("after", "dependent", dependencies=("active",))
        runner = asyncio.create_task(graph.run())
        await asyncio.wait_for(started.wait(), timeout=2)
        runner.cancel()

        with self.assertRaises(asyncio.CancelledError):
            await runner

        self.assertEqual(TaskStatus.CANCELLED, graph.get_task("active").status)
        self.assertEqual(TaskStatus.BLOCKED, graph.get_task("after").status)
        graph.close()

    async def test_dependency_cycles_are_rejected(self):
        graph = TaskGraph(self.database)
        graph.add_task("left", "unused")
        graph.add_task("right", "unused")
        graph.add_dependency("left", "right")

        with self.assertRaises(DependencyCycleError):
            graph.add_dependency("right", "left")

        self.assertEqual((), graph.get_task("right").dependencies)
        graph.close()

    async def test_sql_like_ids_are_bound_as_data(self):
        graph = TaskGraph(self.database)
        task_id = "item'); DROP TABLE tasks; --"

        graph.add_task(task_id, "handler'; --")

        self.assertEqual(task_id, graph.get_task(task_id).task_id)
        self.assertEqual(1, len(graph.list_tasks()))
        graph.close()

    async def test_database_open_errors_are_sanitized(self):
        with tempfile.TemporaryDirectory() as directory:
            invalid_path = Path(directory) / "database-directory"
            invalid_path.mkdir()
            for _ in range(2):
                with self.assertRaises(TaskStoreError) as raised:
                    TaskGraph(invalid_path)
                self.assertNotIsInstance(raised.exception, TaskDatabaseInUseError)
        self.assertNotIn(directory, str(raised.exception))

    async def test_file_database_has_exclusive_ownership_until_close(self):
        graph = TaskGraph(self.database)
        started = asyncio.Event()

        async def running(_context):
            started.set()
            await asyncio.Event().wait()

        graph.register_handler("running", running)
        graph.add_task("live", "running")
        runner = asyncio.create_task(graph.run())
        await asyncio.wait_for(started.wait(), timeout=2)

        with self.assertRaises(TaskDatabaseInUseError):
            TaskGraph(self.database)
        self.assertEqual(TaskStatus.RUNNING, graph.get_task("live").status)

        runner.cancel()
        with self.assertRaises(asyncio.CancelledError):
            await runner
        graph.close()

        reopened = TaskGraph(self.database)
        self.assertEqual(TaskStatus.CANCELLED, reopened.get_task("live").status)
        reopened.close()

    async def test_memory_databases_are_independent_and_unlocked(self):
        first = TaskGraph(":memory:")
        second = TaskGraph(":memory:")
        first.add_task("same-id", "handler")
        self.assertEqual((), second.list_tasks())
        first.close()
        second.close()

    async def test_ownership_lock_excludes_another_process(self):
        graph = TaskGraph(self.database)
        try:
            code = (
                "import sys; "
                "from engineering_platform.tasks import TaskGraph, TaskDatabaseInUseError; "
                "\ntry:\n TaskGraph(sys.argv[1])"
                "\nexcept TaskDatabaseInUseError:\n sys.exit(0)"
                "\nelse:\n sys.exit(1)\n"
            )
            result = subprocess.run(
                [sys.executable, "-c", code, str(self.database)],
                capture_output=True,
                text=True,
                timeout=10,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
        finally:
            graph.close()

    async def test_ownership_release_error_is_reported_and_handle_closed(self):
        graph = TaskGraph(self.database)
        lock_module = tasks.msvcrt if os.name == "nt" else tasks.fcntl
        method = "locking" if os.name == "nt" else "flock"
        with patch.object(lock_module, method, side_effect=OSError("private path")):
            with self.assertRaises(TaskStoreError) as raised:
                graph.close()
        self.assertNotIn("private path", str(raised.exception))
        with TaskGraph(self.database):
            pass

    async def test_scheduler_failure_cancels_and_awaits_other_handlers(self):
        graph = TaskGraph(self.database, max_concurrency=2)
        both_started = asyncio.Event()
        cleanup_finished = asyncio.Event()
        starts = 0

        async def fast(_context):
            nonlocal starts
            starts += 1
            if starts == 2:
                both_started.set()
            await both_started.wait()

        async def slow(_context):
            nonlocal starts
            starts += 1
            if starts == 2:
                both_started.set()
            await both_started.wait()
            try:
                await asyncio.Event().wait()
            finally:
                cleanup_finished.set()

        graph.register_handler("fast", fast)
        graph.register_handler("slow", slow)
        graph.add_task("fast-task", "fast")
        graph.add_task("slow-task", "slow")
        finish_task = graph._finish_task

        def fail_fast_finish(task_id, status, failure_category):
            if task_id == "fast-task":
                raise TaskStoreError("simulated state-write failure")
            finish_task(task_id, status, failure_category)

        graph._finish_task = fail_fast_finish

        with self.assertRaises(TaskStoreError):
            await asyncio.wait_for(graph.run(), timeout=2)

        self.assertTrue(cleanup_finished.is_set())
        self.assertEqual(TaskStatus.RUNNING, graph.get_task("fast-task").status)
        self.assertEqual(TaskStatus.CANCELLED, graph.get_task("slow-task").status)
        graph.close()

        reopened = TaskGraph(self.database)
        self.assertEqual(TaskStatus.INTERRUPTED, reopened.get_task("fast-task").status)
        reopened.close()

    async def test_only_async_handlers_can_be_registered(self):
        graph = TaskGraph(self.database)
        with self.assertRaises(TaskValidationError):
            graph.register_handler("sync", lambda _context: None)
        graph.close()


if __name__ == "__main__":
    unittest.main()
