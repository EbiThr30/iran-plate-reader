import contextlib
import io
import unittest
from unittest.mock import patch
from urllib.error import HTTPError

import check_model_licenses as audit


class LicenseMetadataTests(unittest.TestCase):
    def test_permissive_declaration_is_not_approval(self):
        result = audit.interpret('model-card', 'example/model', {'cardData': {'license': 'MIT'}})
        self.assertEqual(result['declared_license'], 'mit')
        self.assertEqual(result['rights_decision'], 'PENDING')

    def test_code_license_not_model_rights(self):
        result = audit.interpret('code-repository', 'example/code', {'license': {'spdx_id': 'Apache-2.0'}})
        self.assertEqual(result['metadata_status'], 'DECLARED')
        self.assertEqual(result['rights_decision'], 'PENDING')

    def test_unknown_custom_and_malformed(self):
        for data in ({}, {'cardData': {'license': 'other'}}, {'cardData': []}, {'cardData': {'license': ['mit']}}, {'cardData': {'license': '<script>bad</script>'}}):
            with self.subTest(data=data):
                result = audit.interpret('model-card', 'example/model', data)
                self.assertEqual(result['metadata_status'], 'NOT_ESTABLISHED')
                self.assertEqual(result['rights_decision'], 'PENDING')

    def test_http_failure_is_explicit(self):
        with patch.object(audit, 'fetch_metadata', side_effect=HTTPError('https://example.test', 403, 'Forbidden', {}, None)):
            result = audit.scan_source('model-card', 'example/model', 1)
        self.assertEqual(result['metadata_status'], 'UNAVAILABLE (HTTP 403)')
        self.assertEqual(result['rights_decision'], 'PENDING')

    def test_no_artifact_metadata_emitted(self):
        result = audit.interpret('model-card', 'example/model', {'cardData': {'license':'mit'}, 'siblings':[{'rfilename':'unrelated.bin'}]})
        self.assertNotIn('siblings', result)
        self.assertNotIn('unrelated.bin', audit.markdown([result]))

    def test_download_options_are_rejected(self):
        for flag in ('--download', '--allow-unclear', '--allow-copyleft'):
            with self.subTest(flag=flag), contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit) as exc:
                audit.main([flag])
            self.assertEqual(exc.exception.code, 2)


if __name__ == '__main__':
    unittest.main()
