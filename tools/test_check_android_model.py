import hashlib
import os
import subprocess
import sys
import unittest
from unittest.mock import patch
from pathlib import Path
from tempfile import TemporaryDirectory
from io import BytesIO
from zipfile import ZipFile, ZIP_DEFLATED

from check_android_model import check_apk, label_manifest_names, ROOT, LABEL_MANIFEST, PRIVATE_MODEL_ASSET, MAX_MODEL_BYTES


class PackagedRuntimeTest(unittest.TestCase):
    def apk(self, skip=None, extra=None, entries=()):
        blob = BytesIO()
        with ZipFile(blob, "w", compression=ZIP_DEFLATED) as apk:
            for abi in ("arm64-v8a", "x86_64"):
                for lib in ("libonnxruntime.so", "libonnxruntime4j_jni.so"):
                    path = f"lib/{abi}/{lib}"
                    if path != skip:
                        apk.writestr(path, b"fixture")
            if extra:
                apk.writestr(extra, b"fixture")
            for path, data in entries:
                apk.writestr(path, data)
        return blob

    def test_both_native_components_in_each_abi(self):
        check_apk(self.apk())
        for missing in ["lib/arm64-v8a/libonnxruntime4j_jni.so", "lib/x86_64/libonnxruntime.so"]:
            with self.subTest(missing=missing), self.assertRaisesRegex(ValueError, "missing native"):
                check_apk(self.apk(skip=missing))

    def test_no_bundled_model_even_under_old_names(self):
        for path in ["assets/lpi-model/iran-640.onnx", "assets/iran_lpr_yolov8_640.ONNX", "assets/other.ort"]:
            with self.subTest(path=path), self.assertRaisesRegex(ValueError, "weights"):
                check_apk(self.apk(extra=path))

    def test_expected_app_and_android_runtime_assets_are_allowed(self):
        assets = [
            ("assets/", b""),
            ("assets/licenses/", b""),
            ("assets/licenses/vazirmatn-ofl.txt", b"license"),
            ("assets/dexopt/baseline.prof", b"profile"),
            ("assets/dexopt/baseline.profm", b"profile metadata"),
        ]
        check_apk(self.apk(entries=assets))
        fixture = b"synthetic-private-model-fixture"
        with patch("check_android_model.PIN", hashlib.sha256(fixture).hexdigest()):
            check_apk(self.apk(entries=assets + [(PRIVATE_MODEL_ASSET, fixture)]), private_model=True)

    def test_arbitrary_renamed_asset_is_rejected_in_both_modes(self):
        fixture = b"synthetic-private-model-fixture"
        with patch("check_android_model.PIN", hashlib.sha256(fixture).hexdigest()):
            for path in ("assets/renamed.data", "assets/nested/model", "assets/dexopt/extra.prof",
                         "assets//licenses/vazirmatn-ofl.txt"):
                with self.subTest(path=path):
                    with self.assertRaisesRegex(ValueError, "Unexpected APK asset"):
                        check_apk(self.apk(entries=[(path, b"other model bytes")]))
                    with self.assertRaisesRegex(ValueError, "Unexpected APK asset"):
                        check_apk(self.apk(entries=[
                            (PRIVATE_MODEL_ASSET, fixture), (path, b"other model bytes"),
                        ]), private_model=True)

    def test_non_asset_weight_suffixes_are_still_rejected(self):
        fixture = b"synthetic-private-model-fixture"
        with self.assertRaisesRegex(ValueError, "weights"):
            check_apk(self.apk(entries=[("res/raw/model.ONNX", b"fixture")]))
        with patch("check_android_model.PIN", hashlib.sha256(fixture).hexdigest()):
            with self.assertRaisesRegex(ValueError, "exact pinned model asset"):
                check_apk(self.apk(entries=[
                    (PRIVATE_MODEL_ASSET, fixture), ("res/raw/model.onnx", b"fixture"),
                ]), private_model=True)

    def test_private_model_requires_exact_pin_and_keeps_native_checks(self):
        # A synthetic byte fixture, never the owner's model. The production digest
        # stays fixed; only this test temporarily supplies the fixture's digest.
        fixture = b"synthetic-private-model-fixture"
        entries = [(PRIVATE_MODEL_ASSET, fixture)]
        with patch("check_android_model.PIN", hashlib.sha256(fixture).hexdigest()):
            check_apk(self.apk(entries=entries), private_model=True)
            with self.assertRaisesRegex(ValueError, "weights"):
                check_apk(self.apk(entries=entries))
            with self.assertRaisesRegex(ValueError, "missing native"):
                check_apk(self.apk(skip="lib/x86_64/libonnxruntime4j_jni.so", entries=entries), private_model=True)
            with self.assertRaisesRegex(ValueError, "SHA-256"):
                check_apk(self.apk(entries=[(PRIVATE_MODEL_ASSET, fixture + b"!")]), private_model=True)
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            check_apk(self.apk(entries=entries), private_model=True)

    def test_private_model_rejects_missing_renamed_and_extra_weights(self):
        fixture = b"synthetic-private-model-fixture"
        for entries in ([], [("assets/iran_lpr_yolov8_640.onnx", fixture)],
                        [("assets/lpi-model//iran-640.onnx", fixture)],
                        [(PRIVATE_MODEL_ASSET, fixture), ("assets/extra.safetensors", fixture)],
                        [(PRIVATE_MODEL_ASSET, fixture), ("assets/extra.ONNX", fixture)]):
            with self.subTest(paths=[key for key, _ in entries]), self.assertRaisesRegex(ValueError, "exact pinned model asset"):
                check_apk(self.apk(entries=entries), private_model=True)

    def test_private_cli_rejects_hosted_environment_before_opening_apk(self):
        env = dict(os.environ, GITHUB_ACTIONS="true")
        for artifact in ("app-privateDebug.apk", "app-privatePelakTest.apk"):
            with self.subTest(artifact=artifact):
                result = subprocess.run([sys.executable, str(ROOT / "tools/check_android_model.py"),
                                         "--private-model", "--apk", artifact],
                                        cwd=ROOT, env=env, capture_output=True, text=True, check=False)
                self.assertEqual(result.returncode, 2)
                self.assertIn("only on the owner's local computer", result.stderr)

    def test_private_model_rejects_empty_oversized_and_duplicate_entries(self):
        for data in (b"", b"x" * (MAX_MODEL_BYTES + 1)):
            with self.subTest(size=len(data)), self.assertRaisesRegex(ValueError, "model size"):
                check_apk(self.apk(entries=[(PRIVATE_MODEL_ASSET, data)]), private_model=True)
        with self.assertWarns(UserWarning):
            duplicate = self.apk(entries=[(PRIVATE_MODEL_ASSET, b"one"), (PRIVATE_MODEL_ASSET, b"two")])
        with self.assertRaisesRegex(ValueError, "Duplicate APK members"):
            check_apk(duplicate, private_model=True)



class LabelManifestTest(unittest.TestCase):
    def test_exact_class_count_and_special_names(self):
        names = label_manifest_names(ROOT / LABEL_MANIFEST)
        self.assertEqual(len(names), 41)
        self.assertEqual(names[35:], ["taxi", "disabled", "police", "D", "S", "protocol"])

    def test_rejects_training_paths_duplicate_ids_and_wrong_pin(self):
        source = (ROOT / LABEL_MANIFEST).read_text(encoding="utf-8")
        for invalid in (source + "train: private/data\n", source.replace('  40: "protocol"', '  39: "protocol"'),
                        source.replace('# SHA-256:', '# SHA-1:')):
            with self.subTest(invalid=invalid[-100:]), TemporaryDirectory() as tmp:
                path = Path(tmp) / "data.yaml"
                path.write_text(invalid, encoding="utf-8")
                with self.assertRaises(ValueError):
                    label_manifest_names(path)
