import contextlib
import io
import unittest
from unittest.mock import patch

import check_repository_hygiene as hygiene


def entry(path, mode='100644', kind='blob'):
    return f'{mode} {kind} {"0" * 40}\t{path}\0'.encode()


class RepositoryHygieneTests(unittest.TestCase):
    def test_gitlinks_are_blocked_even_outside_known_folders(self):
        data = entry('another checkout', '160000', 'commit')
        self.assertEqual(hygiene.violations(data), [('unexpected gitlink/nested checkout', 'another checkout')])

    def test_restricted_model_binaries_case_insensitive(self):
        data = entry('models/test.ONNX') + entry('test.safetensors')
        self.assertEqual(len(hygiene.violations(data)), 2)

    def test_credentials_are_blocked_by_filename(self):
        data = entry('app/local.properties') + entry('secrets/.env') + entry('debug.jks')
        self.assertEqual(len(hygiene.violations(data)), 3)

    def test_nonidentifying_assets_and_docs_allowed(self):
        data = entry('docs/model.md') + entry('app/src/androidTest/assets/synthetic-abstract-empty.mp4') + entry('.env.example')
        self.assertEqual(hygiene.violations(data), [])

    def test_malformed_tree_fails_closed(self):
        for data in (b'bad', b'bad\0', entry('x', '160000', 'blob')):
            with self.subTest(data=data), self.assertRaises(ValueError):
                hygiene.violations(data)

    def test_failure_status_and_success_status(self):
        for data, expected in ((entry('ok.md'), 0), (entry('nested', '160000', 'commit'), 1), (b'bad', 2)):
            with self.subTest(expected=expected), patch.object(hygiene.subprocess, 'check_output', return_value=data), contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(hygiene.main(), expected)


if __name__ == '__main__':
    unittest.main()
