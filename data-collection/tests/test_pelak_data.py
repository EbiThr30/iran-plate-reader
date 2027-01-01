import csv
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import pelak_data as data


def dummy_text(i):
    # Only generated within temporary test roots.
    return str(i).zfill(2) + chr(0x628) + str(i).zfill(5)


def read_labels(folder):
    with (folder / "labels.csv").open(encoding="utf-8-sig", newline="") as src:
        return list(csv.DictReader(src))


def annotate(folder, i):
    labels = read_labels(folder)
    with (folder / "labels.csv").open("w", encoding="utf-8-sig", newline="") as dest:
        writer = csv.DictWriter(dest, fieldnames=data.LABELS)
        writer.writeheader()
        for row in labels:
            writer.writerow(dict(row, text=dummy_text(i), vehicle_id=f"v{i}", readable=1,
                                 x=0, y=0, w=1, h=1, reviewer_a="ra", reviewer_b="rb"))


class PelakDataTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        (self.root / "permission").write_bytes(b"synthetic authorization fixture")

    def options(self, i):
        return dict(video=f"{i}.mkv", passage_id=f"p{i}", recording_id=f"r{i}",
                    permission="permission", approved=True, source="synthetic", license="test",
                    moving=i == 2, lighting="day" if i == 1 else "night", fps=10)

    def test_denies_unsafe_paths_and_unapproved_sources(self):
        (self.root / "1.mkv").write_bytes(b"placeholder")
        for update in ({"approved": False}, {"source": ""}, {"license": "pending"}, {"fps": 11},
                       {"video": "../escape"}, {"permission": "1.mkv"}, {"passage_id": ".."}):
            with self.subTest(update=update), self.assertRaises(ValueError):
                data.extract(self.root, **dict(self.options(1), **update))
        (self.root / ".git").touch()
        with self.assertRaises(ValueError):
            data.private_root(self.root)

    def test_transitive_split_independent_of_order(self):
        rows = [dict(recording_id=r, vehicle_id=v) for r, v in
                (("a", "1"), ("a", "2"), ("b", "2"), ("b", "3"), ("c", "4"), ("d", "5"))]
        with self.assertRaises(ValueError):
            data.assign(rows[:5])
        assigned = data.assign(rows)
        self.assertEqual(assigned, data.assign(rows[::-1])[::-1])
        self.assertEqual(len({r["split"] for r in assigned[:4]}), 1)
        self.assertEqual({r["split"] for r in assigned}, set(data.SPLITS))

    def test_reject_duplicate_and_ambiguous_frames(self):
        for name in ("img", "vid", "other", "img2"):
            (self.root / name).write_bytes(name.encode())
        row = dict(frame_id="1", reviewer_a="a", reviewer_b="b", text=dummy_text(1),
                   vehicle_id="v1", bbox=[0, 0, 1, 1], image_path="img", image_sha256=data.digest(b"img"),
                   permission_sha256=data.file_hash(self.root / "permission"), readable=True,
                   permission_status="approved", **dict(self.options(1), video="vid", video_sha256=data.digest(b"vid")))
        self.assertEqual(data.validate(self.root, [row, dict(row, frame_id="2")]), [row])
        different = dict(frame_id="2", passage_id="p2", video="other", video_sha256=data.digest(b"other"))
        for changes in (different, dict(different, image_path="img2", image_sha256=data.digest(b"img2"),
                                        vehicle_id="v2"), {"frame_id": "2", "bbox": [0.2, 0, 1, 1]},
                        {"frame_id": "3", "reviewer_b": "a"}, {"frame_id": "4", "moving": True}):
            with self.subTest(changes=list(changes)), self.assertRaises(ValueError):
                data.validate(self.root, [row, dict(row, **changes)])

    @unittest.skipUnless(shutil.which("ffmpeg"), "FFmpeg needed for generated clip test")
    def test_generated_video_freeze_tamper_and_training_isolation(self):
        for i, color in enumerate(["red", "green", "blue"], 1):
            subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-f", "lavfi", "-i",
                            f"color=c={color}:s=32x32:r=10:d=0.3", "-c:v", "ffv1", "-threads", "1",
                            str(self.root / f"{i}.mkv")], check=True)
            self.assertEqual(3, data.extract(self.root, **self.options(i)))
            annotate(self.root / "passages" / f"p{i}", i)
        pin = data.freeze(self.root)
        for action in (lambda: data.extract(self.root, **self.options(4)), lambda: data.freeze(self.root),
                       lambda: data.load_split(self.root, "train", "f" * 64)):
            with self.assertRaises(ValueError):
                action()
        frozen = self.root / "frozen"
        report = json.loads((frozen / "lock.json").read_bytes())
        self.assertEqual(report["exact_duplicates_removed"], 6)
        for group, n in {"day": 1, "night": 2, "moving": 1}.items():
            self.assertEqual(n, sum(s["coverage"][group]["passages"] for s in report["splits"].values()))
        rows = [data.load_split(self.root, name, pin)[0] for name in data.SPLITS]
        self.assertEqual(len({r["vehicle_id"] for r in rows}), 3)
        (frozen / "test.jsonl").write_bytes(b"modified")
        with self.assertRaises(ValueError):
            data.load_split(self.root, "test", pin)
        self.assertEqual([rows[0]], data.load_split(self.root, "train", pin))
        (self.root / rows[0]["image_path"]).write_bytes(b"modified")
        with self.assertRaises(ValueError):
            data.load_split(self.root, "train", pin)
        (self.root / "permission").write_bytes(b"revoked")
        with self.assertRaises(ValueError):
            data.load_split(self.root, "val", pin)

    def test_export_training_copies_only_pinned_training_inputs(self):
        for i in range(1, 4):
            options = self.options(i)
            folder = self.root / "passages" / options["passage_id"]
            folder.mkdir(parents=True)
            image = folder / "00000001.png"
            image.write_bytes(f"frame-{i}".encode())
            video = self.root / options["video"]
            video.write_bytes(f"clip-{i}".encode())
            metadata = dict(options, video_sha256=data.file_hash(video),
                            permission_sha256=data.file_hash(self.root / "permission"),
                            frames={image.name: data.file_hash(image)}, permission_status="approved")
            (folder / "source.json").write_bytes(data.encode(metadata))
            with (folder / "labels.csv").open("w", newline="") as dest:
                writer = csv.DictWriter(dest, fieldnames=data.LABELS)
                writer.writeheader()
                writer.writerow(dict(frame_id=f"p{i}-{image.stem}"))
            annotate(folder, i)
        coverage = data.preflight(self.root)
        self.assertFalse((self.root / "frozen").exists())
        self.assertIn(0, [coverage["test"][g]["vehicles"] for g in ("day", "night")])
        pin = data.freeze(self.root)
        lock = json.loads((self.root / "frozen/lock.json").read_bytes())
        self.assertEqual(coverage, {k: v["coverage"] for k, v in lock["splits"].items()})
        with tempfile.TemporaryDirectory() as external:
            target = Path(external) / "training"
            with self.assertRaises(ValueError):
                data.export_training(self.root, self.root / "nested", pin)
            with self.assertRaises(ValueError):
                data.export_training(self.root, target, "f" * 64)
            self.assertFalse(target.exists())
            data.export_training(self.root, target, pin)
            with self.assertRaises(ValueError):
                data.export_training(self.root, target, pin)
            expected = {"frozen/lock.json", "frozen/train.jsonl", "frozen/val.jsonl"}
            for split in ("train", "val"):
                rows = data.load_split(self.root, split, pin)
                self.assertEqual(rows, data.load_split(target, split, pin))
                for row in rows:
                    expected.update(row[key] for key in ("image_path", "permission", "video"))
            self.assertEqual(expected, {p.relative_to(target).as_posix()
                                        for p in target.rglob("*") if p.is_file()})
            (self.root / "permission").write_bytes(b"changed")
            with self.assertRaises(ValueError):
                data.export_training(self.root, Path(external) / "retry", pin)
            self.assertFalse((Path(external) / "retry").exists())
