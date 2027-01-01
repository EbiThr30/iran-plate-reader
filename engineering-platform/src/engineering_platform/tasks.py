"""Durable, local task-graph execution using explicitly registered async handlers."""

from __future__ import annotations

import asyncio
import errno
import inspect
import os
import sqlite3
from collections.abc import Awaitable, Callable, Iterable, Iterator
from contextlib import contextmanager
from dataclasses import dataclass
from enum import Enum

if os.name == "nt":
    import msvcrt
else:
    import fcntl


class TaskGraphError(Exception):
    """Base error for task graph operations."""


class TaskValidationError(TaskGraphError):
    """A task or dependency definition is invalid."""


class DependencyCycleError(TaskValidationError):
    """A dependency would create a cycle."""


class TaskStoreError(TaskGraphError):
    """A task database operation failed."""


class TaskDatabaseInUseError(TaskGraphError):
    """Another process or graph instance already owns this database."""


class _DatabaseOwnership:
    """A non-blocking advisory OS lock on a database-specific sidecar file."""

    def __init__(self, database_path: str) -> None:
        canonical_path = os.path.realpath(database_path)
        self._file = open(f"{canonical_path}.lock", "a+b")
        try:
            if os.name == "nt":
                self._file.seek(0, os.SEEK_END)
                if self._file.tell() == 0:
                    self._file.write(b"\0")
                    self._file.flush()
                self._file.seek(0)
                msvcrt.locking(self._file.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                fcntl.flock(
                    self._file.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB
                )
        except OSError as error:
            self._file.close()
            if self._is_contention(error):
                raise TaskDatabaseInUseError(
                    "Task database is already owned"
                ) from None
            raise TaskStoreError(
                "Task database ownership could not be established"
            ) from None
        self._released = False

    def release(self) -> None:
        if self._released:
            return
        failed = False
        try:
            if os.name == "nt":
                self._file.seek(0)
                msvcrt.locking(self._file.fileno(), msvcrt.LK_UNLCK, 1)
            else:
                fcntl.flock(self._file.fileno(), fcntl.LOCK_UN)
        except OSError:
            failed = True
        finally:
            try:
                self._file.close()
            except OSError:
                failed = True
            self._released = True
        if failed:
            raise TaskStoreError("Task database ownership release failed")

    @staticmethod
    def _is_contention(error: OSError) -> bool:
        return error.errno in (errno.EACCES, errno.EAGAIN, errno.EDEADLK) or getattr(
            error, "winerror", None
        ) in (32, 33, 36)


class TaskStatus(str, Enum):
    PENDING = "pending"
    RUNNING = "running"
    SUCCEEDED = "succeeded"
    FAILED = "failed"
    BLOCKED = "blocked"
    INTERRUPTED = "interrupted"
    CANCELLED = "cancelled"


class FailureCategory(str, Enum):
    HANDLER_FAILED = "handler_failed"
    HANDLER_UNAVAILABLE = "handler_unavailable"
    PREREQUISITE_FAILED = "prerequisite_failed"
    INTERRUPTED = "interrupted"
    CANCELLED = "cancelled"


@dataclass(frozen=True, slots=True)
class TaskContext:
    task_id: str
    dependency_ids: tuple[str, ...]


@dataclass(frozen=True, slots=True)
class TaskRecord:
    task_id: str
    handler_id: str
    status: TaskStatus
    dependencies: tuple[str, ...]
    failure_category: FailureCategory | None


TaskHandler = Callable[[TaskContext], Awaitable[object]]


class TaskGraph:
    """SQLite-backed DAG scheduler.

    Only task IDs, handler IDs, dependency IDs, statuses, and failure
    categories are persisted. Handler callables must be registered again after
    reopening the database. A task left running by process termination is
    marked interrupted at the next open and is never automatically retried.

    A non-blocking OS lock on a sidecar file grants exclusive ownership of each
    file-backed database until close. A second opener fails explicitly rather
    than treating live tasks as interrupted. Separate ``:memory:`` databases
    are independent and do not contend for a file lock. Concurrency is limited
    per instance. Handler callables must be registered again after reopening;
    no automatic retry or distributed worker coordination is provided.
    """

    _TERMINAL_FAILURES = (
        TaskStatus.FAILED.value,
        TaskStatus.BLOCKED.value,
        TaskStatus.INTERRUPTED.value,
        TaskStatus.CANCELLED.value,
    )

    def __init__(
        self,
        database_path: str | os.PathLike[str],
        *,
        max_concurrency: int = 1,
    ) -> None:
        if type(max_concurrency) is not int or max_concurrency < 1:
            raise TaskValidationError("Concurrency must be a positive integer")
        self._connection: sqlite3.Connection
        self._ownership_lock: _DatabaseOwnership | None = None
        try:
            path = os.fspath(database_path)
            if not isinstance(path, str) or not path:
                raise ValueError("Database path must be a non-empty string")
            if path != ":memory:":
                self._ownership_lock = _DatabaseOwnership(path)
            self._connection = sqlite3.connect(
                path, timeout=5.0, isolation_level=None
            )
            self._connection.execute("PRAGMA foreign_keys = ON")
            self._connection.execute("PRAGMA busy_timeout = 5000")
            self._connection.executescript(
                """
                CREATE TABLE IF NOT EXISTS tasks (
                    task_id TEXT PRIMARY KEY,
                    handler_id TEXT NOT NULL,
                    status TEXT NOT NULL CHECK (
                        status IN (
                            'pending', 'running', 'succeeded', 'failed',
                            'blocked', 'interrupted', 'cancelled'
                        )
                    ),
                    failure_category TEXT CHECK (
                        failure_category IS NULL OR failure_category IN (
                            'handler_failed', 'handler_unavailable',
                            'prerequisite_failed', 'interrupted', 'cancelled'
                        )
                    )
                );
                CREATE TABLE IF NOT EXISTS dependencies (
                    task_id TEXT NOT NULL REFERENCES tasks(task_id) ON DELETE CASCADE,
                    depends_on TEXT NOT NULL REFERENCES tasks(task_id) ON DELETE CASCADE,
                    PRIMARY KEY (task_id, depends_on),
                    CHECK (task_id <> depends_on)
                );
                """
            )
            with self._transaction():
                self._connection.execute(
                    """
                    UPDATE tasks
                    SET status = ?, failure_category = ?
                    WHERE status = ?
                    """,
                    (
                        TaskStatus.INTERRUPTED.value,
                        FailureCategory.INTERRUPTED.value,
                        TaskStatus.RUNNING.value,
                    ),
                )
                self._block_failed_dependents()
        except TaskDatabaseInUseError:
            self._cleanup_initialization()
            raise
        except sqlite3.Error:
            self._cleanup_initialization()
            raise TaskStoreError("Task database operation failed") from None
        except (TypeError, ValueError, OSError):
            self._cleanup_initialization()
            raise TaskStoreError("Task database could not be opened") from None
        except BaseException:
            self._cleanup_initialization()
            raise

        self.max_concurrency = max_concurrency
        self._handlers: dict[str, TaskHandler] = {}
        self._closed = False
        self._run_active = False

    def register_handler(
        self,
        handler_id: str,
        handler: TaskHandler,
        *,
        replace: bool = False,
    ) -> None:
        """Register an async callable; callables are never loaded from SQLite."""
        self._ensure_open()
        self._validate_id(handler_id)
        is_async_callable = inspect.iscoroutinefunction(handler) or inspect.iscoroutinefunction(
            getattr(handler, "__call__", None)
        )
        if not callable(handler) or not is_async_callable:
            raise TaskValidationError("Handlers must be explicitly registered async callables")
        if type(replace) is not bool:
            raise TaskValidationError("Replace must be a boolean")
        if handler_id in self._handlers and not replace:
            raise TaskValidationError("Handler is already registered")
        self._handlers[handler_id] = handler

    def add_task(
        self,
        task_id: str,
        handler_id: str,
        *,
        dependencies: Iterable[str] = (),
    ) -> TaskRecord:
        """Add a pending task and its edges to already-created tasks."""
        self._ensure_mutable()
        self._validate_id(task_id)
        self._validate_id(handler_id)
        if isinstance(dependencies, (str, bytes)):
            raise TaskValidationError("Dependencies must be an iterable of IDs")
        dependency_ids = tuple(dependencies)
        for dependency_id in dependency_ids:
            self._validate_id(dependency_id)
        if len(set(dependency_ids)) != len(dependency_ids):
            raise TaskValidationError("Dependencies must be unique")
        if task_id in dependency_ids:
            raise DependencyCycleError("Dependency would create a cycle")

        try:
            with self._transaction():
                if self._exists(task_id):
                    raise TaskValidationError("Task ID is already present")
                if any(not self._exists(dependency_id) for dependency_id in dependency_ids):
                    raise TaskValidationError("Every dependency must already exist")
                self._connection.execute(
                    "INSERT INTO tasks (task_id, handler_id, status) VALUES (?, ?, ?)",
                    (task_id, handler_id, TaskStatus.PENDING.value),
                )
                self._connection.executemany(
                    "INSERT INTO dependencies (task_id, depends_on) VALUES (?, ?)",
                    ((task_id, dependency_id) for dependency_id in dependency_ids),
                )
                return self._require_task(task_id)
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None

    def add_dependency(self, task_id: str, dependency_id: str) -> None:
        """Add an edge after task creation, rejecting edges that form a cycle."""
        self._ensure_mutable()
        self._validate_id(task_id)
        self._validate_id(dependency_id)
        try:
            with self._transaction():
                if not self._exists(task_id) or not self._exists(dependency_id):
                    raise TaskValidationError("Both tasks must already exist")
                task = self._get_task(task_id)
                if task.status is not TaskStatus.PENDING:
                    raise TaskValidationError("Dependencies can only change while pending")
                if self._depends_on(dependency_id, task_id):
                    raise DependencyCycleError("Dependency would create a cycle")
                self._connection.execute(
                    "INSERT OR IGNORE INTO dependencies (task_id, depends_on) VALUES (?, ?)",
                    (task_id, dependency_id),
                )
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None

    def get_task(self, task_id: str) -> TaskRecord:
        self._ensure_open()
        self._validate_id(task_id)
        try:
            task = self._get_task(task_id)
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None
        if task is None:
            raise TaskValidationError("Task ID is not present")
        return task

    def list_tasks(self) -> tuple[TaskRecord, ...]:
        self._ensure_open()
        try:
            rows = self._connection.execute(
                "SELECT task_id FROM tasks ORDER BY task_id"
            ).fetchall()
            return tuple(self._require_task(row[0]) for row in rows)
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None

    async def run(self) -> tuple[TaskRecord, ...]:
        """Execute all runnable tasks, respecting dependencies and concurrency."""
        self._ensure_open()
        if self._run_active:
            raise TaskGraphError("This task graph is already running")
        self._run_active = True
        active: dict[asyncio.Task[None], str] = {}
        try:
            while True:
                slots = self.max_concurrency - len(active)
                if slots > 0:
                    claimed = self._claim_ready(slots)
                    for record in claimed:
                        task = asyncio.create_task(self._execute(record))
                        active[task] = record.task_id

                if not active:
                    break

                done, _ = await asyncio.wait(
                    active, return_when=asyncio.FIRST_COMPLETED
                )
                completed = tuple(done)
                for task in completed:
                    active.pop(task)
                outcomes = await asyncio.gather(*completed, return_exceptions=True)
                for outcome in outcomes:
                    if isinstance(outcome, BaseException) and not isinstance(
                        outcome, asyncio.CancelledError
                    ):
                        raise outcome
            return self.list_tasks()
        except BaseException:
            for task in active:
                task.cancel()
            if active:
                await asyncio.gather(*active, return_exceptions=True)
            raise
        finally:
            self._run_active = False

    def close(self) -> None:
        if self._run_active:
            raise TaskGraphError("Cannot close a running task graph")
        if not self._closed:
            try:
                self._connection.close()
            finally:
                try:
                    if self._ownership_lock is not None:
                        self._ownership_lock.release()
                finally:
                    self._closed = True

    def __enter__(self) -> TaskGraph:
        self._ensure_open()
        return self

    def __exit__(self, *_: object) -> None:
        self.close()

    async def _execute(self, record: TaskRecord) -> None:
        handler = self._handlers[record.handler_id]
        context = TaskContext(record.task_id, record.dependencies)
        try:
            await handler(context)
        except asyncio.CancelledError:
            self._finish_task(
                record.task_id, TaskStatus.CANCELLED, FailureCategory.CANCELLED
            )
            raise
        except Exception:
            self._finish_task(
                record.task_id, TaskStatus.FAILED, FailureCategory.HANDLER_FAILED
            )
        else:
            self._finish_task(record.task_id, TaskStatus.SUCCEEDED, None)

    def _claim_ready(self, limit: int) -> tuple[TaskRecord, ...]:
        try:
            with self._transaction():
                pending = self._connection.execute(
                    "SELECT task_id, handler_id FROM tasks WHERE status = ?",
                    (TaskStatus.PENDING.value,),
                ).fetchall()
                for task_id, handler_id in pending:
                    if handler_id not in self._handlers:
                        self._connection.execute(
                            """
                            UPDATE tasks
                            SET status = ?, failure_category = ?
                            WHERE task_id = ? AND status = ?
                            """,
                            (
                                TaskStatus.FAILED.value,
                                FailureCategory.HANDLER_UNAVAILABLE.value,
                                task_id,
                                TaskStatus.PENDING.value,
                            ),
                        )
                self._block_failed_dependents()
                ready = self._connection.execute(
                    """
                    SELECT t.task_id
                    FROM tasks AS t
                    WHERE t.status = ?
                      AND NOT EXISTS (
                          SELECT 1
                          FROM dependencies AS e
                          JOIN tasks AS d ON d.task_id = e.depends_on
                          WHERE e.task_id = t.task_id AND d.status <> ?
                      )
                    ORDER BY t.rowid
                    LIMIT ?
                    """,
                    (TaskStatus.PENDING.value, TaskStatus.SUCCEEDED.value, limit),
                ).fetchall()
                claimed: list[TaskRecord] = []
                for (task_id,) in ready:
                    cursor = self._connection.execute(
                        """
                        UPDATE tasks SET status = ?
                        WHERE task_id = ? AND status = ?
                        """,
                        (
                            TaskStatus.RUNNING.value,
                            task_id,
                            TaskStatus.PENDING.value,
                        ),
                    )
                    if cursor.rowcount == 1:
                        claimed.append(self._require_task(task_id))
                return tuple(claimed)
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None

    def _finish_task(
        self,
        task_id: str,
        status: TaskStatus,
        failure_category: FailureCategory | None,
    ) -> None:
        try:
            with self._transaction():
                cursor = self._connection.execute(
                    """
                    UPDATE tasks SET status = ?, failure_category = ?
                    WHERE task_id = ? AND status = ?
                    """,
                    (
                        status.value,
                        failure_category.value if failure_category else None,
                        task_id,
                        TaskStatus.RUNNING.value,
                    ),
                )
                if cursor.rowcount != 1:
                    raise TaskStoreError("Task state transition failed")
                if status is not TaskStatus.SUCCEEDED:
                    self._block_failed_dependents()
        except sqlite3.Error:
            raise TaskStoreError("Task database operation failed") from None

    def _block_failed_dependents(self) -> None:
        placeholders = ", ".join("?" for _ in self._TERMINAL_FAILURES)
        parameters = (
            TaskStatus.BLOCKED.value,
            FailureCategory.PREREQUISITE_FAILED.value,
            TaskStatus.PENDING.value,
            *self._TERMINAL_FAILURES,
        )
        while True:
            cursor = self._connection.execute(
                f"""
                UPDATE tasks
                SET status = ?, failure_category = ?
                WHERE status = ?
                  AND EXISTS (
                      SELECT 1
                      FROM dependencies AS e
                      JOIN tasks AS d ON d.task_id = e.depends_on
                      WHERE e.task_id = tasks.task_id
                        AND d.status IN ({placeholders})
                  )
                """,
                parameters,
            )
            if cursor.rowcount == 0:
                return

    def _get_task(self, task_id: str) -> TaskRecord | None:
        row = self._connection.execute(
            """
            SELECT task_id, handler_id, status, failure_category
            FROM tasks WHERE task_id = ?
            """,
            (task_id,),
        ).fetchone()
        if row is None:
            return None
        dependencies = self._connection.execute(
            "SELECT depends_on FROM dependencies WHERE task_id = ? ORDER BY depends_on",
            (task_id,),
        ).fetchall()
        try:
            status = TaskStatus(row[2])
            category = FailureCategory(row[3]) if row[3] is not None else None
        except ValueError:
            raise TaskStoreError("Task database contains an invalid state") from None
        return TaskRecord(
            task_id=row[0],
            handler_id=row[1],
            status=status,
            dependencies=tuple(dependency[0] for dependency in dependencies),
            failure_category=category,
        )

    def _exists(self, task_id: str) -> bool:
        return (
            self._connection.execute(
                "SELECT 1 FROM tasks WHERE task_id = ?", (task_id,)
            ).fetchone()
            is not None
        )

    def _require_task(self, task_id: str) -> TaskRecord:
        record = self._get_task(task_id)
        if record is None:
            raise TaskStoreError("Task state is inconsistent")
        return record

    def _depends_on(self, task_id: str, target_id: str) -> bool:
        pending = [task_id]
        visited: set[str] = set()
        while pending:
            current = pending.pop()
            if current == target_id:
                return True
            if current in visited:
                continue
            visited.add(current)
            rows = self._connection.execute(
                "SELECT depends_on FROM dependencies WHERE task_id = ?", (current,)
            ).fetchall()
            pending.extend(row[0] for row in rows)
        return False

    @contextmanager
    def _transaction(self) -> Iterator[None]:
        self._connection.execute("BEGIN IMMEDIATE")
        try:
            yield
            self._connection.execute("COMMIT")
        except BaseException:
            if self._connection.in_transaction:
                try:
                    self._connection.execute("ROLLBACK")
                except sqlite3.Error:
                    pass
            raise

    def _ensure_open(self) -> None:
        if self._closed:
            raise TaskGraphError("Task graph is closed")

    def _cleanup_initialization(self) -> None:
        connection = getattr(self, "_connection", None)
        if connection is not None:
            try:
                connection.close()
            except sqlite3.Error:
                pass
            del self._connection
        if self._ownership_lock is not None:
            self._ownership_lock.release()
            self._ownership_lock = None

    def _ensure_mutable(self) -> None:
        self._ensure_open()
        if self._run_active:
            raise TaskGraphError("Cannot change a running task graph")

    @staticmethod
    def _validate_id(value: str) -> None:
        if not isinstance(value, str) or not value.strip():
            raise TaskValidationError("IDs must be non-empty strings")
