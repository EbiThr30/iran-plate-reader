import contextlib
import csv
import hashlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import dataset_tool


class DatasetToolTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name) / "dataset"
        self.root.mkdir()
        self.manifest = Path(self.temporary.name) / "manifest.csv"
        self.rows = []
        for video in range(4):
            video_bytes = f"synthetic-video-{video}".encode()
            video_path = f"video-{video}.bin"
            (self.root / video_path).write_bytes(video_bytes)
            for frame in range(2):
                image_path = f"image-{video}-{frame}.bin"
                annotation_path = f"annotation-{video}-{frame}.json"
                (self.root / image_path).write_bytes(f"synthetic-image-{video}-{frame}".encode())
                (self.root / annotation_path).write_text(
                    json.dumps({"objects": [{"type": "vehicle", "bbox": [0.1, 0.1, 0.5, 0.5]}]}),
                    encoding="utf-8",
                )
                self.rows.append({
                    "recording_id": f"recording-{video}", "video_id": f"video-{video}", "video_path": video_path,
                    "video_sha256": hashlib.sha256(video_bytes).hexdigest(),
                    "frame_id": str(frame), "image_path": image_path,
                    "annotation_path": annotation_path, "source": "synthetic",
                    "license": "test-license", "permission": "test-permission",
                    "permission_status": "approved",
                    "lighting": "day", "weather": "clear", "distance": "near",
                    "angle": "front", "plate_type": "none", "blur": "none", "split": "",
                })
        self.write_manifest()

    def write_manifest(self):
        with self.manifest.open("w", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=dataset_tool.COLUMNS)
            writer.writeheader()
            writer.writerows(self.rows)

    def test_splits_are_deterministic_and_keep_each_video_together(self):
        rows = dataset_tool.read_and_validate(self.manifest, self.root)
        first = dataset_tool.split_by_video(rows, 42)
        second = dataset_tool.split_by_video(rows, 42)
        self.assertEqual(first, second)
        self.assertEqual({"train", "val", "test"}, {row["split"] for row in first})
        for video in {row["video_id"] for row in first}:
            self.assertEqual(1, len({row["split"] for row in first if row["video_id"] == video}))

    def test_rejects_split_leakage_and_checksum_mismatch(self):
        self.rows[0]["split"] = "train"
        self.rows[1]["split"] = "test"
        self.write_manifest()
        with self.assertRaisesRegex(dataset_tool.DatasetError, "multiple splits"):
            dataset_tool.read_and_validate(self.manifest, self.root)
        self.rows[0]["split"] = self.rows[1]["split"] = ""
        self.rows[0]["video_sha256"] = "0" * 64
        self.write_manifest()
        with self.assertRaisesRegex(dataset_tool.DatasetError, "checksum mismatch"):
            dataset_tool.read_and_validate(self.manifest, self.root)

    def test_rejects_duplicate_image_across_videos(self):
        self.rows[2]["image_path"] = self.rows[0]["image_path"]
        self.write_manifest()
        with self.assertRaisesRegex(dataset_tool.DatasetError, "identical image"):
            dataset_tool.read_and_validate(self.manifest, self.root)

    def test_rejects_unapproved_permission(self):
        self.rows[0]["permission_status"] = "pending"
        self.write_manifest()
        with self.assertRaisesRegex(dataset_tool.DatasetError, "permission status"):
            dataset_tool.read_and_validate(self.manifest, self.root)

    def test_rejects_assigned_manifest_without_all_three_partitions(self):
        for row in self.rows:
            row["split"] = "train"
        self.write_manifest()
        with self.assertRaisesRegex(dataset_tool.DatasetError, "must include train, val and test"):
            dataset_tool.read_and_validate(self.manifest, self.root)

    def test_rejects_path_outside_root_without_printing_private_path(self):
        outside = Path(self.temporary.name) / "private-name.bin"
        outside.write_bytes(b"private")
        self.rows[0]["image_path"] = str(Path("..") / outside.name)
        self.write_manifest()
        error = io.StringIO()
        with contextlib.redirect_stderr(error):
            code = dataset_tool.main(["validate", "--manifest", str(self.manifest), "--root", str(self.root)])
        self.assertEqual(1, code)
        self.assertNotIn(outside.name, error.getvalue())

    def test_rejects_invalid_annotation_without_printing_label(self):
        annotation = self.root / self.rows[0]["annotation_path"]
        annotation.write_text(json.dumps({
            "objects": [{"type": "plate", "bbox": [0.9, 0.9, 0.5, 0.5], "text": "PRIVATE"}]
        }), encoding="utf-8")
        with self.assertRaises(dataset_tool.DatasetError) as error:
            dataset_tool.read_and_validate(self.manifest, self.root)
        self.assertNotIn("PRIVATE", str(error.exception))

    def test_rejects_extremely_large_bbox_without_overflow(self):
        annotation = self.root / self.rows[0]["annotation_path"]
        annotation.write_text(json.dumps({
            "objects": [{"type": "vehicle", "bbox": [10**400, 0, 0.1, 0.1]}]
        }), encoding="utf-8")
        with self.assertRaisesRegex(dataset_tool.DatasetError, "bbox is outside"):
            dataset_tool.read_and_validate(self.manifest, self.root)

    def test_split_does_not_overwrite_existing_file(self):
        output = Path(self.temporary.name) / "existing.csv"
        output.write_text("keep", encoding="utf-8")
        with contextlib.redirect_stderr(io.StringIO()):
            code = dataset_tool.main([
                "split", "--manifest", str(self.manifest), "--root", str(self.root), "--output", str(output)
            ])
        self.assertEqual(1, code)
        self.assertEqual("keep", output.read_text(encoding="utf-8"))

    def test_split_cli_writes_valid_manifest_with_each_partition(self):
        output = Path(self.temporary.name) / "split.csv"
        with contextlib.redirect_stdout(io.StringIO()):
            code = dataset_tool.main([
                "split", "--manifest", str(self.manifest), "--root", str(self.root),
                "--output", str(output), "--seed", "42",
            ])
        self.assertEqual(0, code)
        rows = dataset_tool.read_and_validate(output, self.root)
        self.assertEqual({"train", "val", "test"}, {row["split"] for row in rows})

    def test_related_videos_stay_in_one_recording_split(self):
        for row in self.rows:
            if row["video_id"] == "video-3":
                row["recording_id"] = "recording-0"
        self.write_manifest()
        rows = dataset_tool.split_by_video(dataset_tool.read_and_validate(self.manifest, self.root), 42)
        related_splits = {row["split"] for row in rows if row["recording_id"] == "recording-0"}
        self.assertEqual(1, len(related_splits))


if __name__ == "__main__":
    unittest.main()
