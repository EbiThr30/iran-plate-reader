"""Pure parsing and source-contract tests (actual APK checks run separately in Android CI)."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
from check_apk_identity import ACTIVITY, IDENTITIES, MAIN_PACKAGE, TEST_PACKAGE, check_badging

ROOT = Path(__file__).resolve().parents[1]


def badging(package, label, launcher_label="", activity=ACTIVITY):
    return f"""package: name='{package}' versionCode='1' versionName='0.1.0' platformBuildVersionName='37'
sdkVersion:'29'
application-label:'{label}'
application-label-fa:'{label}'
launchable-activity: name='{activity}' label='{launcher_label}' icon=''
"""


class ApkIdentityTest(unittest.TestCase):
    def test_exact_package_and_label(self):
        for variant, (package, label) in IDENTITIES.items():
            with self.subTest(variant=variant):
                self.assertEqual((package, label), check_badging(badging(package, label), variant))
                self.assertEqual((package, label), check_badging(badging(package, label, label), variant))

    def test_aapt36_actual_whitespace_and_invalid_extra_launcher(self):
        # Android build-tools 36 emits two spaces before the inherited label.
        actual = badging(MAIN_PACKAGE, "Iranian Plate Reader").replace("' label=", "'  label=")
        self.assertEqual((MAIN_PACKAGE, "Iranian Plate Reader"), check_badging(actual, "main"))
        with self.assertRaises(ValueError):
            check_badging(actual + "launchable-activity: unexpected\n", "main")

    def test_identity_collision_and_wrong_label_rejected(self):
        for output in (badging(MAIN_PACKAGE, "Pelak Test"), badging(TEST_PACKAGE, "Iranian Plate Reader"),
                       badging(TEST_PACKAGE + ".other", "Pelak Test"), badging(TEST_PACKAGE, "Pelak Test", "Iranian Plate Reader"),
                       badging(TEST_PACKAGE, "Pelak Test", activity="other.Activity"),
                       badging(TEST_PACKAGE, "Pelak Test") + "application-label:'Pelak Test'\n"):
            with self.assertRaises(ValueError):
                check_badging(output, "pelak-test")

    def test_source_keeps_production_and_owner_only_gates(self):
        script = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        android = "{http://schemas.android.com/apk/res/android}"
        application = manifest.find("application")
        self.assertEqual(application.get(android + "label"), "${appLabel}")
        self.assertEqual(application.get(android + "allowBackup"), "false")
        self.assertIn(f'applicationId = "{MAIN_PACKAGE}"', script)
        self.assertNotIn(f'applicationId = "{TEST_PACKAGE}"', script)
        self.assertIn('manifestPlaceholders["appLabel"] = "Iranian Plate Reader"', script)
        self.assertIn('create("pelakTest")', script)
        self.assertIn('applicationIdSuffix = ".pelaktest"', script)
        self.assertIn('manifestPlaceholders["appLabel"] = "Pelak Test"', script)
        self.assertIn('listOf(":app:assemblePrivateDebug") -> "privateDebug"', script)
        self.assertIn('listOf(":app:assemblePrivatePelakTest") -> "privatePelakTest"', script)
        self.assertIn('if (privateModelFile != null)', script)
        self.assertIn('if (privateModelBuildType == "privatePelakTest")', script)
        self.assertIn('check(hostedEnvironmentMarkers.none', script)
        self.assertIn('check(!gradle.startParameter.isBuildCacheEnabled', script)
        self.assertIn('!gradle.startParameter.isConfigurationCacheRequested', script)
        self.assertIn('gradle.startParameter.isNoBuildScan', script)
        self.assertIn('selector().withBuildType(type)', script)
        self.assertIn('generated/lpi-private-pelak-test-model/assets', script)


if __name__ == "__main__":
    unittest.main()
