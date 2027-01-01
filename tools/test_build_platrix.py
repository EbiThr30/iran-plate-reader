import hashlib
from io import BytesIO
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

from build_platrix import read_model, verify_identity, UPSTREAM
from check_android_model import ROOT
from check_apk_identity import ACTIVITY, TEST_PACKAGE


class OwnerPackagingTest(unittest.TestCase):
    def test_hosted_build_stops_before_staging_or_download(self):
        for source in ("nonexistent", "--download"):
            with self.subTest(source=source):
                result = subprocess.run([sys.executable, str(ROOT / "tools/build_platrix.py"),
                                         source, "unused"], cwd=ROOT, text=True,
                                        capture_output=True, env=dict(os.environ, CODEX_CI="1"))
                self.assertEqual(result.returncode, 2)
                self.assertIn("owner's local computer", result.stderr)

    @patch("build_platrix.urlopen")
    def test_download_is_pinned_and_bounded(self, fetch):
        valid = b"fixture"
        pin = hashlib.sha256(valid).hexdigest()
        for data in (valid, valid + b"x", valid[:-1], b"invalid"):
            with self.subTest(data=data):
                fetch.return_value = BytesIO(data)
                if data == valid:
                    self.assertEqual(read_model(None, "ocr_crnn.onnx", len(valid), pin), valid)
                else:
                    with self.assertRaises(ValueError):
                        read_model(None, "ocr_crnn.onnx", len(valid), pin)
                fetch.assert_called_with(UPSTREAM + "ocr_crnn.onnx", timeout=90)
                self.assertTrue(fetch.return_value.closed)

    @patch("build_platrix.urlopen")
    def test_directory_has_no_download_fallback(self, fetch):
        with tempfile.TemporaryDirectory() as external:
            models = Path(external)
            pin = hashlib.sha256(b"a").hexdigest()
            with self.assertRaises(ValueError):
                read_model(models, "model", 1, pin)
            (models / "model").write_bytes(b"a")
            self.assertEqual(read_model(models, "model", 1, pin), b"a")
            with self.assertRaises(ValueError):
                read_model(models, "model", 1, "b" * 64)
        fetch.assert_not_called()

    @patch("build_platrix.subprocess.check_output")
    def test_verify_signature_and_version(self, run):
        manifest = (f"package: name='{TEST_PACKAGE}' versionCode='1' versionName='0.1.0-pelaktest'\n"
                    f"application-label:'Pelak Test'\nlaunchable-activity: name='{ACTIVITY}' label=''")
        cert = "Signer #1 certificate SHA-256 digest: " + "a" * 64 + "\n"
        run.side_effect = [manifest, cert]
        receipt = verify_identity("apk", "aapt", "apksigner")
        self.assertIn("versionCode=1 versionName=0.1.0-pelaktest", receipt)
        self.assertIn("a" * 64, receipt)
        run.assert_called_with(["apksigner", "verify", "--print-certs", "apk"], text=True, timeout=90)
        for response in ("", cert * 2):
            run.side_effect = [manifest, response]
            with self.assertRaises(ValueError):
                verify_identity("apk", "aapt", "apksigner")
        run.side_effect = [manifest.replace("versionCode", "unexpected")]
        with self.assertRaises(ValueError):
            verify_identity("apk", "aapt", "apksigner")
        run.side_effect = [manifest, subprocess.CalledProcessError(1, "apksigner")]
        with self.assertRaises(subprocess.CalledProcessError):
            verify_identity("apk", "aapt", "apksigner")
