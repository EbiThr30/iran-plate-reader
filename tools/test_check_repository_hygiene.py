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

    def test_renamed_platrix_is_blocked_in_index_and_head(self):
        for oid in (b'b4b0d11cf3a4b36d5e275a0f90aa8c9b93961ea2',
                    b'fa2fd6e66cdd39ef0970390430fd5773fc9481ca'):
            staged = b'100644 ' + oid + b' 0\timg.png\0'
            tree = b'100644 blob ' + oid + b'\timg.png\0'
            expected = [('restricted model binary', 'img.png')]
            self.assertEqual(hygiene.violations(staged, staged=True), expected)
            self.assertEqual(hygiene.violations(tree), expected)

    def test_index_rejects_conflict_and_handles_spaced_paths(self):
        header = b'100644 ' + b'1' * 40
        with self.assertRaises(ValueError):
            hygiene.violations(header + b' 2\tconflict.txt\0', staged=True)
        data = header + b' 0\towner copy.APK\0'
        self.assertEqual(hygiene.violations(data, staged=True), [('Android package', 'owner copy.APK')])

    def test_android_packages_and_other_formats_are_blocked(self):
        for ext in ('apk', 'apks', 'xapk', 'aab', 'ort', 'pb', 'h5'):
            with self.subTest(ext=ext):
                self.assertEqual(len(hygiene.violations(entry('copy.' + ext))), 1)

    def test_credentials_are_blocked_by_filename(self):
        data = entry('app/local.properties') + entry('secrets/.env') + entry('debug.jks')
        self.assertEqual(len(hygiene.violations(data)), 3)

    def test_nonidentifying_assets_and_docs_allowed(self):
        data = entry('docs/model.md') + entry('app/src/androidTest/assets/synthetic-abstract-empty.mp4') + entry('.env.example')
        self.assertEqual(hygiene.violations(data), [])

    def test_accidentally_tracked_generated_paths_are_blocked(self):
        paths = ('app/build/output.txt', '.gradle/cache.txt', 'core/bin/test/cache.txt',
                 '.kotlin/errors/synthetic.txt', 'tools/__pycache__/synthetic.pyc')
        self.assertEqual(hygiene.violations(b''.join(entry(path) for path in paths)),
                         [('generated build/cache path', path) for path in paths])

    def test_private_data_roots_blocked_but_similarly_named_docs_allowed(self):
        blocked = ('data-collection/private/placeholder.txt', 'data/eval/placeholder.txt')
        allowed = ('data-collection/tests/synthetic.txt', 'docs/build-notes.md', 'data/evaluation-readme.md')
        data = b''.join(entry(path) for path in blocked + allowed)
        self.assertEqual(hygiene.violations(data),
                         [('private data path', path) for path in blocked])

    def test_malformed_tree_fails_closed(self):
        for data in (b'bad', b'bad\0', entry('x', '160000', 'blob'),
                     b'100644 blob 0\tx\0',
                     b'100644 blob ' + b'a' * 39 + b'\tx\0',
                     b'100644 blob ' + b'a' * 41 + b'\tx\0',
                     b'100644 blob ' + b'g' * 40 + b'\tx\0'):
            with self.subTest(data=data), self.assertRaises(ValueError):
                hygiene.violations(data)

    def test_hexadecimal_object_id_is_accepted(self):
        self.assertEqual(hygiene.violations(b'100644 blob ' + b'aB01234567' * 4 + b'\tx\0'), [])

    def test_failure_status_and_success_status(self):
        for data, expected in ((entry('ok.md'), 0), (entry('nested', '160000', 'commit'), 1),
                               (b'bad', 2), (b'100644 blob 0\tx\0', 2)):
            with self.subTest(expected=expected), patch.object(hygiene.subprocess, 'check_output', return_value=data), contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(hygiene.main(), expected)


if __name__ == '__main__':
    unittest.main()
