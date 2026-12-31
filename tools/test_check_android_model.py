import unittest
from io import BytesIO
from zipfile import ZipFile

from check_android_model import check_apk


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
