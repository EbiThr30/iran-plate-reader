"""Validate cosmetic launcher resources; never inspect models or user media."""
import struct
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"


class LauncherResourcesTest(unittest.TestCase):
    def test_manifest_references_launcher_resources(self):
        application = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find("application")
        self.assertIsNotNone(application)
        for attribute in ("icon", "roundIcon"):
            self.assertEqual(application.get(ANDROID + attribute), "@mipmap/ic_launcher")

    def test_launcher_pngs_match_android_density_sizes(self):
        for density, expected in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
            path = ROOT / f"app/src/main/res/mipmap-{density}/ic_launcher.png"
            with self.subTest(density=density):
                with path.open("rb") as resource:
                    header = resource.read(24)
                self.assertEqual(header[:8], b"\x89PNG\r\n\x1a\n")
                self.assertEqual(header[12:16], b"IHDR")
                self.assertEqual(struct.unpack(">II", header[16:24]), (expected, expected))


if __name__ == "__main__":
    unittest.main()
