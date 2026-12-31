import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from io import BytesIO
from zipfile import ZipFile

from check_android_model import check_apk, label_manifest_names, ROOT, LABEL_MANIFEST


class PackagedRuntimeTest(unittest.TestCase):
    def apk(self, skip=None, extra=None):
        blob = BytesIO()
        with ZipFile(blob, "w") as apk:
            for abi in ("arm64-v8a", "x86_64"):
                for lib in ("libonnxruntime.so", "libonnxruntime4j_jni.so"):
                    path = f"lib/{abi}/{lib}"
                    if path != skip:
                        apk.writestr(path, b"fixture")
            if extra:
                apk.writestr(extra, b"fixture")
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
