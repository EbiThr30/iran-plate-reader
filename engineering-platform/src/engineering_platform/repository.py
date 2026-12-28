"""Read-only, bounded inspection of an explicitly configured local repository."""

from __future__ import annotations

import os
import re
import stat
import unicodedata
from pathlib import Path, PurePosixPath, PureWindowsPath


class RepositoryError(Exception):
    """Base class for sanitized repository inspection failures."""


class RepositoryConfigurationError(RepositoryError):
    """The configured root or inspection limits are invalid."""


class RepositoryPathError(RepositoryError):
    """A requested path is unsafe or unsupported."""


class RepositoryAccessError(RepositoryError):
    """A repository entry could not be inspected."""


class RepositoryLimitError(RepositoryError):
    """A configured content or listing limit was exceeded."""


class RepositoryContentError(RepositoryError):
    """An entry is not an allowed UTF-8 text file."""


_SQLITE_NAME = re.compile(r"(?:\.db|\.db3|\.sqlite|\.sqlite3)(?:-(?:wal|shm|journal))?$")
_PRIVATE_WORDS = {
    "accesskey",
    "apikey",
    "auth",
    "credential",
    "credentials",
    "dsa",
    "ecdsa",
    "ed25519",
    "keys",
    "id_dsa",
    "id_ecdsa",
    "id_ed25519",
    "id_rsa",
    "rsa",
    "key",
    "password",
    "passwd",
    "private",
    "secret",
    "secrets",
    "token",
}
_PRIVATE_SUFFIXES = {".key", ".pem", ".p12", ".pfx", ".p8", ".ppk"}
_SQLITE_HEADER = b"SQLite format 3\x00"
_REPARSE_POINT = 0x400


def _is_protected_name(name: str) -> bool:
    lowered = name.casefold()
    windows_basename = lowered.split(".", 1)[0].rstrip(" .")
    if (
        lowered == ".git"
        or lowered.startswith(".env")
        or lowered.endswith(".env")
        or lowered in {".ssh", ".aws", ".azure"}
        or windows_basename in {"con", "prn", "aux", "nul"}
        or re.fullmatch(r"(?:com|lpt)[1-9]", windows_basename) is not None
    ):
        return True
    if re.search(
        r"(?:^|[^a-z0-9])(?:id[_-]?(?:rsa|dsa|ecdsa|ed25519)|"
        r"authorized[_-]?keys|known[_-]?hosts)(?:[^a-z0-9]|$)",
        lowered,
    ):
        return True
    if _SQLITE_NAME.search(lowered) or any(
        lowered.endswith(suffix) for suffix in _PRIVATE_SUFFIXES
    ):
        return True
    words = set(re.findall(r"[a-z0-9]+", lowered))
    return bool(words & _PRIVATE_WORDS)


def _is_link_or_reparse_point(metadata: os.stat_result) -> bool:
    return stat.S_ISLNK(metadata.st_mode) or bool(
        getattr(metadata, "st_file_attributes", 0) & _REPARSE_POINT
    )


class Repository:
    """Inspect one configured local root without modifying or executing its files.

    ``list_files`` lists immediate regular files in one directory and returns
    root-relative paths. Symlinks and protected names are omitted; the entry
    limit bounds how many directory entries are scanned. ``read_text`` reads
    one bounded UTF-8 text file. Detected symlinks, including Windows reparse
    points, are rejected.

    The implementation performs portable path checks and uses ``O_NOFOLLOW``
    where available. Standard-library path checks cannot atomically pin every
    ancestor directory against concurrent replacement on every platform; on
    platforms without ``O_NOFOLLOW``, a concurrent final-component replacement
    can also race the pre-open check. Do not use this as a boundary against a
    process that can mutate the root while inspection is in progress. Errors
    are intentionally generic and never include requested paths or
    operating-system exception details.
    """

    def __init__(
        self,
        root: str | os.PathLike[str],
        *,
        max_file_bytes: int = 1_048_576,
        max_list_entries: int = 1_000,
    ) -> None:
        if (
            isinstance(max_file_bytes, bool)
            or not isinstance(max_file_bytes, int)
            or max_file_bytes < 1
            or isinstance(max_list_entries, bool)
            or not isinstance(max_list_entries, int)
            or max_list_entries < 1
        ):
            raise RepositoryConfigurationError("Repository limits are invalid.")
        try:
            configured_root = Path(root).resolve(strict=True)
            if not configured_root.is_dir():
                raise RepositoryConfigurationError("Repository root is invalid.")
        except RepositoryConfigurationError:
            raise
        except (OSError, RuntimeError, TypeError, ValueError):
            raise RepositoryConfigurationError("Repository root is invalid.") from None
        self._root = configured_root
        self._max_file_bytes = max_file_bytes
        self._max_list_entries = max_list_entries

    @staticmethod
    def _parts(relative_path: str, *, allow_root: bool = False) -> tuple[str, ...]:
        if not isinstance(relative_path, str) or "\x00" in relative_path:
            raise RepositoryPathError("Repository path is invalid.")
        if allow_root and relative_path in ("", "."):
            return ()
        if not relative_path:
            raise RepositoryPathError("Repository path is invalid.")

        normalized = relative_path.replace("\\", "/")
        windows_path = PureWindowsPath(relative_path)
        posix_path = PurePosixPath(normalized)
        if (
            windows_path.is_absolute()
            or bool(windows_path.drive)
            or posix_path.is_absolute()
            or ":" in relative_path
        ):
            raise RepositoryPathError("Repository path is invalid.")
        parts = tuple(normalized.split("/"))
        if any(part in ("", ".", "..") or _is_protected_name(part) for part in parts):
            raise RepositoryPathError("Repository path is invalid.")
        return parts

    def _existing_entry(self, parts: tuple[str, ...]) -> tuple[Path, os.stat_result]:
        candidate = self._root
        metadata: os.stat_result | None = None
        try:
            for index, part in enumerate(parts):
                candidate = candidate / part
                metadata = candidate.lstat()
                if _is_link_or_reparse_point(metadata):
                    raise RepositoryPathError("Symbolic links are not allowed.")
                if index < len(parts) - 1 and not stat.S_ISDIR(metadata.st_mode):
                    raise RepositoryAccessError("Repository entry is unavailable.")
            resolved = candidate.resolve(strict=True)
            resolved.relative_to(self._root)
        except RepositoryError:
            raise
        except (OSError, RuntimeError, ValueError):
            raise RepositoryAccessError("Repository entry is unavailable.") from None
        if metadata is None:
            try:
                metadata = candidate.stat()
            except OSError:
                raise RepositoryAccessError("Repository entry is unavailable.") from None
        return candidate, metadata

    def list_files(self, relative_dir: str = ".") -> tuple[str, ...]:
        """List safe immediate regular files under ``relative_dir``."""
        parts = self._parts(relative_dir, allow_root=True)
        directory, metadata = self._existing_entry(parts)
        if not stat.S_ISDIR(metadata.st_mode):
            raise RepositoryAccessError("Repository entry is unavailable.")

        entries: list[str] = []
        scanned = 0
        try:
            with os.scandir(directory) as iterator:
                for entry in iterator:
                    scanned += 1
                    if scanned > self._max_list_entries:
                        raise RepositoryLimitError("Directory listing limit exceeded.")
                    if (
                        "\\" in entry.name
                        or ":" in entry.name
                        or _is_protected_name(entry.name)
                        or entry.is_symlink()
                    ):
                        continue
                    entry_metadata = entry.stat(follow_symlinks=False)
                    if _is_link_or_reparse_point(entry_metadata):
                        continue
                    if stat.S_ISREG(entry_metadata.st_mode):
                        entries.append(str(PurePosixPath(*(parts + (entry.name,)))))
        except RepositoryError:
            raise
        except (OSError, RuntimeError, ValueError):
            raise RepositoryAccessError("Repository directory is unavailable.") from None
        return tuple(sorted(entries))

    def read_text(self, relative_path: str) -> str:
        """Read a safe regular UTF-8 text file within the configured byte limit."""
        parts = self._parts(relative_path)
        candidate, before_open = self._existing_entry(parts)
        if not stat.S_ISREG(before_open.st_mode):
            raise RepositoryContentError("Only regular text files are allowed.")
        if before_open.st_size > self._max_file_bytes:
            raise RepositoryLimitError("File size limit exceeded.")

        flags = os.O_RDONLY | getattr(os, "O_BINARY", 0)
        flags |= getattr(os, "O_NOFOLLOW", 0)
        try:
            descriptor = os.open(candidate, flags)
        except (OSError, RuntimeError, ValueError):
            raise RepositoryAccessError("Repository file is unavailable.") from None

        try:
            with os.fdopen(descriptor, "rb") as stream:
                after_open = os.fstat(stream.fileno())
                if (
                    not stat.S_ISREG(after_open.st_mode)
                    or _is_link_or_reparse_point(after_open)
                    or (before_open.st_dev, before_open.st_ino)
                    != (after_open.st_dev, after_open.st_ino)
                ):
                    raise RepositoryAccessError("Repository file is unavailable.")
                content = stream.read(self._max_file_bytes + 1)
        except RepositoryError:
            raise
        except (OSError, ValueError):
            raise RepositoryAccessError("Repository file is unavailable.") from None

        if len(content) > self._max_file_bytes:
            raise RepositoryLimitError("File size limit exceeded.")
        if content.startswith(_SQLITE_HEADER):
            raise RepositoryContentError("Only UTF-8 text files are allowed.")
        try:
            text = content.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            raise RepositoryContentError("Only UTF-8 text files are allowed.") from None
        if any(
            (
                unicodedata.category(character) == "Cc"
                and character not in "\t\n\r"
            )
            for character in text
        ):
            raise RepositoryContentError("Only UTF-8 text files are allowed.")
        return text
