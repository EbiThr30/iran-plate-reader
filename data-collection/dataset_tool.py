"""Validate permissioned video datasets and create reproducible video-level splits."""

import argparse
import csv
import hashlib
import json
import math
import os
import re
import sys
from collections import Counter
from pathlib import Path


COLUMNS = (
    "recording_id", "video_id", "video_path", "video_sha256", "frame_id", "image_path",
    "annotation_path", "source", "license", "permission", "permission_status", "lighting",
    "weather", "distance", "angle", "plate_type", "blur", "split",
)
CONDITIONS = {
    "lighting": {"day", "night", "dusk", "unknown"},
    "weather": {"clear", "rain", "fog", "snow", "unknown"},
    "distance": {"near", "medium", "far", "unknown"},
    "angle": {"front", "rear", "side", "oblique", "unknown"},
    "plate_type": {"passenger", "motorcycle", "other", "none", "unknown"},
    "blur": {"none", "mild", "severe", "unknown"},
}
SPLITS = {"train", "val", "test"}


class DatasetError(ValueError):
    pass


def _file_under(root, value, row, field):
    if not value or Path(value).is_absolute():
        raise DatasetError(f"row {row}: {field} must be a relative file path")
    try:
        path = (root / value).resolve(strict=True)
        path.relative_to(root)
    except (OSError, RuntimeError, ValueError):
        raise DatasetError(f"row {row}: {field} is missing or outside the dataset root") from None
    if not path.is_file():
        raise DatasetError(f"row {row}: {field} is not a file")
    return path


def _sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _validate_annotation(path, row):
    try:
        with path.open(encoding="utf-8") as stream:
            data = json.load(stream)
    except (OSError, UnicodeError, ValueError):
        raise DatasetError(f"row {row}: annotation is not readable JSON") from None
    if not isinstance(data, dict) or not isinstance(data.get("objects"), list):
        raise DatasetError(f"row {row}: annotation requires an objects array")
    seen_objects = set()
    for item in data["objects"]:
        if (
            not isinstance(item, dict)
            or not isinstance(item.get("type"), str)
            or item["type"] not in {"vehicle", "plate"}
        ):
            raise DatasetError(f"row {row}: annotation object type is invalid")
        box = item.get("bbox")
        if not isinstance(box, list) or len(box) != 4 or any(
            isinstance(value, bool) or not isinstance(value, (int, float))
            or (isinstance(value, float) and not math.isfinite(value)) for value in box
        ):
            raise DatasetError(f"row {row}: annotation bbox must contain four finite numbers")
        x, y, width, height = box
        if (
            not 0 <= x <= 1 or not 0 <= y <= 1
            or not 0 < width <= 1 or not 0 < height <= 1
            or x + width > 1 or y + height > 1
        ):
            raise DatasetError(f"row {row}: annotation bbox is outside the image")
        object_key = (item["type"], tuple(box))
        if object_key in seen_objects:
            raise DatasetError(f"row {row}: annotation contains a duplicate object box")
        seen_objects.add(object_key)
        if item["type"] == "plate":
            status = item.get("transcription_status")
            text = item.get("text")
            if (
                not isinstance(status, str)
                or status not in {"readable", "partial", "unreadable"}
                or not isinstance(text, str)
            ):
                raise DatasetError(f"row {row}: plate needs transcription_status and text")
            if (status == "unreadable" and text) or (
                status in {"readable", "partial"} and not text.strip()
            ):
                raise DatasetError(f"row {row}: plate text contradicts transcription status")


def read_and_validate(manifest, root):
    try:
        root = root.resolve(strict=True)
    except (OSError, RuntimeError):
        raise DatasetError("dataset root is missing or inaccessible") from None
    if not root.is_dir():
        raise DatasetError("dataset root must be a directory")
    try:
        with manifest.open(encoding="utf-8-sig", newline="") as stream:
            reader = csv.DictReader(stream)
            if tuple(reader.fieldnames or ()) != COLUMNS:
                raise DatasetError("manifest columns do not match the documented schema")
            rows = list(reader)
    except (OSError, UnicodeError, csv.Error):
        raise DatasetError("cannot read the manifest") from None
    if not rows:
        raise DatasetError("manifest has no data rows")

    video_hashes = {}
    hashes_to_video = {}
    video_splits = {}
    video_recordings = {}
    recording_splits = {}
    frames = set()
    image_hashes = {}
    file_hashes = {}
    for number, row in enumerate(rows, start=2):
        if None in row or any(value is None for value in row.values()):
            raise DatasetError(f"row {number}: incorrect number of columns")
        if any(not row[key].strip() for key in COLUMNS if key != "split"):
            raise DatasetError(f"row {number}: required field is empty")
        for field in ("recording_id", "video_id", "frame_id"):
            if row[field] != row[field].strip():
                raise DatasetError(f"row {number}: {field} must not have surrounding whitespace")
        if row["permission_status"] != "approved":
            raise DatasetError(
                f"row {number}: permission status is not approved; validation and splitting require approval"
            )
        for field, values in CONDITIONS.items():
            if row[field] not in values:
                raise DatasetError(f"row {number}: invalid {field} category")
        if row["split"] and row["split"] not in SPLITS:
            raise DatasetError(f"row {number}: invalid split")
        if not re.fullmatch(r"[0-9a-f]{64}", row["video_sha256"]):
            raise DatasetError(f"row {number}: invalid SHA-256")
        video = _file_under(root, row["video_path"], number, "video_path")
        image = _file_under(root, row["image_path"], number, "image_path")
        annotation = _file_under(root, row["annotation_path"], number, "annotation_path")
        for path in (video, image):
            if path not in file_hashes:
                file_hashes[path] = _sha256(path)
        if file_hashes[video] != row["video_sha256"]:
            raise DatasetError(f"row {number}: video checksum mismatch")
        video_id = row["video_id"]
        recording_id = row["recording_id"]
        digest = row["video_sha256"]
        if video_id in video_hashes and video_hashes[video_id] != digest:
            raise DatasetError(f"row {number}: video ID has multiple checksums")
        if digest in hashes_to_video and hashes_to_video[digest] != video_id:
            raise DatasetError(f"row {number}: identical video has multiple IDs")
        video_hashes[video_id] = digest
        hashes_to_video[digest] = video_id
        if video_id in video_splits and video_splits[video_id] != row["split"]:
            raise DatasetError(f"row {number}: video is assigned to multiple splits")
        video_splits[video_id] = row["split"]
        if video_id in video_recordings and video_recordings[video_id] != recording_id:
            raise DatasetError(f"row {number}: video has multiple recording IDs")
        video_recordings[video_id] = recording_id
        if recording_id in recording_splits and recording_splits[recording_id] != row["split"]:
            raise DatasetError(f"row {number}: recording is assigned to multiple splits")
        recording_splits[recording_id] = row["split"]
        frame_key = (video_id, row["frame_id"])
        if frame_key in frames:
            raise DatasetError(f"row {number}: duplicate frame ID for video")
        frames.add(frame_key)
        image_digest = file_hashes[image]
        if image_digest in image_hashes and image_hashes[image_digest] != video_id:
            raise DatasetError(f"row {number}: identical image belongs to multiple videos")
        image_hashes[image_digest] = video_id
        _validate_annotation(annotation, number)
    if any(video_splits.values()) and not all(video_splits.values()):
        raise DatasetError("manifest mixes assigned and unassigned videos")
    if all(video_splits.values()) and set(video_splits.values()) != SPLITS:
        raise DatasetError("assigned manifest must include train, val and test videos")
    return rows


def split_by_video(rows, seed):
    if any(row["split"] for row in rows):
        raise DatasetError("split requires an entirely unassigned manifest")
    recordings = sorted({row["recording_id"] for row in rows})
    if len(recordings) < 3:
        raise DatasetError("at least three distinct recordings are required")
    # Hash ordering makes the split stable across input row order and Python versions.
    recordings.sort(key=lambda recording: hashlib.sha256(
        f"{seed}\0{recording}".encode("utf-8")
    ).digest())
    val_count = max(1, round(len(recordings) * 0.15))
    test_count = max(1, round(len(recordings) * 0.15))
    assignments = {}
    for index, recording in enumerate(recordings):
        assignments[recording] = "val" if index < val_count else (
            "test" if index < val_count + test_count else "train"
        )
    split_rows = [dict(row, split=assignments[row["recording_id"]]) for row in rows]
    return sorted(
        split_rows,
        key=lambda row: (
            row["recording_id"], row["video_id"], row["frame_id"],
            row["image_path"], row["annotation_path"],
        ),
    )


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate", "split"))
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--output", type=Path, help="new manifest path for split")
    parser.add_argument("--seed", type=int, default=2026)
    args = parser.parse_args(argv)
    try:
        rows = read_and_validate(args.manifest, args.root)
        if args.command == "split":
            if args.output is None:
                raise DatasetError("split requires --output")
            rows = split_by_video(rows, args.seed)
            # Manifests can contain private local paths and consent metadata.
            # Preserve exclusive creation while restricting POSIX access from
            # the first write; platform-native ACLs still apply on Windows.
            with open(
                args.output, "x", encoding="utf-8", newline="",
                opener=lambda path, flags: os.open(path, flags, 0o600),
            ) as stream:
                writer = csv.DictWriter(stream, fieldnames=COLUMNS, lineterminator="\n")
                writer.writeheader()
                writer.writerows(rows)
        elif args.output is not None:
            raise DatasetError("--output is only valid for split")
        videos = {row["video_id"] for row in rows}
        recordings = {row["recording_id"] for row in rows}
        images = {row["image_path"] for row in rows}
        print(
            f"Validated {len(rows)} frames, {len(images)} image files, "
            f"{len(videos)} videos, {len(recordings)} recordings."
        )
        approved_count = sum(row["permission_status"] == "approved" for row in rows)
        print(
            f"permission_status=approved: {approved_count} rows "
            "(custodian assertion; not independently verified)"
        )
        for field in CONDITIONS:
            counts = Counter(row[field] for row in rows)
            print(f"{field}: " + ", ".join(f"{key}={counts[key]}" for key in sorted(counts)))
        if all(row["split"] for row in rows):
            for split in sorted(SPLITS):
                group = [row for row in rows if row["split"] == split]
                print(
                    f"{split}: {len(group)} frames, "
                    f"{len({row['video_id'] for row in group})} videos, "
                    f"{len({row['recording_id'] for row in group})} recordings"
                )
                for field in CONDITIONS:
                    counts = Counter(row[field] for row in group)
                    print(f"  {field}: " + ", ".join(f"{key}={counts[key]}" for key in sorted(counts)))
        return 0
    except (DatasetError, OSError) as error:
        if isinstance(error, DatasetError):
            print(f"Dataset error: {error}", file=sys.stderr)
        else:
            print("Dataset error: input or output could not be accessed.", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
