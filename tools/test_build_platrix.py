import os
import subprocess
import sys
import unittest

from check_android_model import ROOT


class OwnerPackagingTest(unittest.TestCase):
    def test_hosted_build_stops_before_staging(self):
        result = subprocess.run([sys.executable, str(ROOT / "tools/build_platrix.py"),
                                 "nonexistent", "unused"], cwd=ROOT, text=True,
                                capture_output=True, env=dict(os.environ, CODEX_CI="1"))
        self.assertEqual(result.returncode, 2)
        self.assertIn("owner's local computer", result.stderr)
