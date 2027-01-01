import os
import tempfile
import unittest
from pathlib import Path

from engineering_platform.repository import (
    Repository,
    RepositoryAccessError,
    RepositoryConfigurationError,
    RepositoryContentError,
    RepositoryLimitError,
    RepositoryPathError,
)


class RepositoryTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name) / "repo"
        self.root.mkdir()
        self.repository = Repository(self.root)

    def test_reads_utf8_and_lists_immediate_safe_files(self):
        (self.root / "readme.txt").write_bytes("hello, π\n".encode("utf-8"))
        nested = self.root / "docs"
        nested.mkdir()
        (nested / "guide.md").write_text("guide", encoding="utf-8")
        (nested / "child.env").write_text("not listed", encoding="utf-8")
        (self.root / ".env").write_text("not listed", encoding="utf-8")

        self.assertEqual(("readme.txt",), self.repository.list_files())
        self.assertEqual(("docs/guide.md",), self.repository.list_files("docs"))
        self.assertEqual("hello, π\n", self.repository.read_text("readme.txt"))
        self.assertEqual("guide", self.repository.read_text("docs/guide.md"))
        with self.assertRaises(RepositoryPathError):
            self.repository.read_text("docs/child.env")

    def test_rejects_absolute_and_parent_traversal_paths(self):
        outside = self.root.parent / "outside.txt"
        outside.write_text("outside", encoding="utf-8")
        self.addCleanup(lambda: outside.unlink(missing_ok=True))
        paths = (
            str(outside),
            "..\\outside.txt",
            "folder/../outside.txt",
            "C:\\outside.txt",
            "\\\\server\\share\\outside.txt",
        )
        for requested in paths:
            with self.subTest(path_type="absolute-or-traversal"):
                with self.assertRaises(RepositoryPathError):
                    self.repository.read_text(requested)

    def test_rejects_protected_names_and_sqlite_files(self):
        protected = (
            ".env",
            ".env.production",
            ".git/config",
            "credentials.json",
            "private_key.pem",
            "id_rsa",
            "database.sqlite",
            "cache.db-wal",
        )
        for name in protected:
            with self.subTest(name_kind="protected"):
                with self.assertRaises(RepositoryPathError):
                    self.repository.read_text(name)

        (self.root / "SQLite-disguised.txt").write_bytes(b"SQLite format 3\x00data")
        with self.assertRaises(RepositoryContentError):
            self.repository.read_text("SQLite-disguised.txt")

    def test_rejects_symlink_reads_and_omits_symlink_entries(self):
        outside = self.root.parent / "outside-link-target.txt"
        outside.write_text("outside", encoding="utf-8")
        self.addCleanup(lambda: outside.unlink(missing_ok=True))
        link = self.root / "linked.txt"
        try:
            os.symlink(outside, link)
        except (OSError, NotImplementedError):
            self.skipTest("Symlink creation is not supported in this environment")

        self.assertEqual((), self.repository.list_files())
        with self.assertRaises(RepositoryPathError):
            self.repository.read_text("linked.txt")

    def test_rejects_binary_and_control_character_content(self):
        (self.root / "invalid-utf8.txt").write_bytes(b"\xff\xfe")
        (self.root / "embedded-nul.txt").write_bytes(b"valid\x00text")
        for name in ("invalid-utf8.txt", "embedded-nul.txt"):
            with self.subTest(content_kind="binary"):
                with self.assertRaises(RepositoryContentError):
                    self.repository.read_text(name)

    def test_rejects_files_over_configured_size_limit(self):
        (self.root / "large.txt").write_text("12345", encoding="utf-8")
        limited = Repository(self.root, max_file_bytes=4)
        with self.assertRaises(RepositoryLimitError):
            limited.read_text("large.txt")

    def test_rejects_directory_listings_over_configured_limit(self):
        (self.root / "one.txt").write_text("1", encoding="utf-8")
        (self.root / "two.txt").write_text("2", encoding="utf-8")
        limited = Repository(self.root, max_list_entries=1)
        with self.assertRaises(RepositoryLimitError):
            limited.list_files()

    def test_errors_are_sanitized_and_configuration_is_validated(self):
        sensitive_path = str(self.root / "missing-file.txt")
        with self.assertRaises(RepositoryAccessError) as raised:
            self.repository.read_text("missing-file.txt")
        self.assertNotIn(sensitive_path, str(raised.exception))

        with self.assertRaises(RepositoryConfigurationError):
            Repository(self.root / "missing-root")
        with self.assertRaises(RepositoryConfigurationError):
            Repository(self.root, max_file_bytes=0)

    def test_reading_a_directory_is_rejected(self):
        (self.root / "directory").mkdir()
        with self.assertRaises(RepositoryContentError):
            self.repository.read_text("directory")


if __name__ == "__main__":
    unittest.main()
