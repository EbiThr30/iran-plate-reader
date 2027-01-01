"""Private passage dataset, deterministic grouped splits and pinned read-only access."""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

SPLITS = ("train", "val", "test")
LABELS = ("frame_id", "vehicle_id", "text", "x", "y", "w", "h", "readable", "reviewer_a", "reviewer_b")


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def file_hash(path):
    result = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def encode(row):
    return (json.dumps(row, sort_keys=True, ensure_ascii=False, allow_nan=False) + "\n").encode()


def private_root(root):
    root = Path(root).resolve(strict=True)
    # Some sandboxes mount empty placeholder directories named .git under
    # their system temp directory. They have no Git state or tracked files.
    markers = (p / ".git" for p in (root, *root.parents))
    require(root.is_dir() and not any(m.is_symlink() or m.is_file() or
            (m.is_dir() and any(m.iterdir())) for m in markers),
            "Use a private directory outside Git")
    return root


def inside(root, relative):
    path = Path(relative)
    require(not path.anchor and ".." not in path.parts, "Expected a relative path under the private root")
    target = root / path
    require(target.resolve().is_relative_to(root), "Path escapes the private root")
    return target


def identifier(value):
    require(re.fullmatch(r"[a-z0-9][a-z0-9_-]{0,62}", value), "Expected an opaque lowercase identifier")
    return value


def extract(root, *, passage_id, recording_id, video, permission, approved, source, license,
            lighting, moving, fps=10):
    root = private_root(root)
    identifier(passage_id)
    identifier(recording_id)
    require(not (root / "frozen").exists(), "Already frozen")
    require(approved is True and lighting in ("day", "night") and type(moving) is bool,
            "Approved rights, lighting and motion required")
    require(all(v.strip().lower() not in ("", "unknown", "pending", "none") for v in (source, license)),
            "Missing license or provenance")
    require(type(fps) is int and 1 <= fps <= 10, "Sample at 1 to 10 fps")
    inputs = {}
    for key, value in (("video", video), ("permission", permission)):
        path = inside(root, value)
        require(path.is_file() and path.stat().st_size, "Missing source video or permission record")
        inputs[key] = Path(value).as_posix()
        inputs[key + "_sha256"] = file_hash(path)
    require(inputs["video_sha256"] != inputs["permission_sha256"], "Separate permission record required")
    folder = inside(root, "passages/" + passage_id)
    require(not folder.exists(), "Use a new passage ID")
    folder.parent.mkdir(mode=0o700, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=root) as staging:
        work = Path(staging) / "clip"
        work.mkdir(mode=0o700)
        # Run in the staging directory so FFmpeg never interpolates the user's path as a sequence.
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-protocol_whitelist", "file",
                        "-i", str(root / video), "-map", "0:v:0", "-vf", f"fps={fps}:start_time=0",
                        "-pix_fmt", "rgb24", "-threads", "1", "%08d.png"],
                       cwd=work, stderr=subprocess.PIPE, check=True)
        frames = sorted(work.glob("*.png"))
        require(frames, "Empty clip")
        metadata = dict(inputs, passage_id=passage_id, recording_id=recording_id,
                        lighting=lighting, moving=moving, fps=fps, source=source,
                        license=license, permission_status="approved",
                        frames={frame.name: file_hash(frame) for frame in frames})
        (work / "source.json").write_bytes(encode(metadata))
        with (work / "labels.csv").open("w", newline="", encoding="utf-8-sig") as out:
            writer = csv.DictWriter(out, fieldnames=LABELS)
            writer.writeheader()
            for frame in frames:
                writer.writerow({"frame_id": passage_id + "-" + frame.stem})
        work.rename(folder)
    return len(frames)


def normalized(text):
    text = text.translate(str.maketrans("۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩يك", "01234567890123456789یک"))
    require(re.fullmatch(r"[0-9]{2}[آابتپثجچحخدذرزژسشصضطظعغفقکگلمنوهی][0-9]{5}", text),
            "Expected full adjudicated passenger label")
    return text


def labels(root, folder):
    data = json.loads(inside(root, folder.relative_to(root) / "source.json").read_text(encoding="utf-8"))
    require(identifier(folder.name) == data["passage_id"], "Wrong source metadata")
    frames = data.pop("frames")
    require(type(data["fps"]) is int and 1 <= data["fps"] <= 10, "Invalid sampling rate")
    require(frames and set(frames) == {p.name for p in folder.glob("*.png")}, "Missing or extra frames")
    with inside(root, folder.relative_to(root) / "labels.csv").open(encoding="utf-8-sig", newline="") as src:
        reader = csv.DictReader(src)
        require(tuple(reader.fieldnames or ()) == LABELS, "Wrong label schema")
        by_id = {}
        for label in reader:
            key = label["frame_id"]
            require(key not in by_id and None not in label and None not in label.values(), "Invalid label row")
            by_id[key] = label
    require(len(by_id) == len(frames), "Label every extracted frame")
    for i, name in enumerate(sorted(frames)):
        frame_id = folder.name + "-" + Path(name).stem
        require(frame_id in by_id, "Frame/label mismatch")
        lab = by_id[frame_id]
        require(lab["readable"] in ("0", "1"), "Mark each frame readable or unreadable")
        yield dict(data, frame_id=frame_id, vehicle_id=lab["vehicle_id"],
                   time_ms=round(i * 1000 / data["fps"]), image_sha256=frames[name],
                   image_path=(folder / name).relative_to(root).as_posix(),
                   bbox=[float(lab[k]) for k in ("x", "y", "w", "h")],
                   text=normalized(lab["text"]), readable=lab["readable"] == "1",
                   reviewer_a=lab["reviewer_a"], reviewer_b=lab["reviewer_b"])


def validate(root, rows):
    """Match provenance and image bytes, reject conflicting identities, collapse exact duplicates."""
    inputs = {}
    passages = {}
    videos = {}
    vehicles = {}
    texts = {}
    unique = {}
    seen = set()
    for row in rows:
        require(row["frame_id"] not in seen, "Duplicate frame ID")
        seen.add(row["frame_id"])
        vehicle = identifier(row["vehicle_id"])
        recording = identifier(row["recording_id"])
        passage = identifier(row["passage_id"])
        require(identifier(row["reviewer_a"]) != identifier(row["reviewer_b"]), "Two reviewers required")
        require(row["lighting"] in ("day", "night") and type(row["moving"]) is bool
                and type(row["readable"]) is bool, "Invalid condition or readability")
        require(row["permission_status"] == "approved"
                and all(row[k].strip().lower() not in ("", "unknown", "pending", "none") for k in ("source", "license")),
                "Missing approved permission or provenance")
        require(row["video_sha256"] != row["permission_sha256"], "Separate permission record required")
        for field in ("video", "permission", "image_path"):
            path = inside(root, row[field])
            if path not in inputs:
                require(path.is_file() and path.stat().st_size, "Missing file")
                inputs[path] = file_hash(path)
            require(inputs[path] == row["image_sha256" if field == "image_path" else field + "_sha256"],
                    "Changed dataset input")
        require(all(math.isfinite(v) for v in row["bbox"]), "Invalid box")
        x, y, w, h = row["bbox"]
        require(x >= 0 and y >= 0 and w > 0 and h > 0 and x + w <= 1 and y + h <= 1, "Invalid box")
        text = normalized(row["text"])
        require(vehicles.setdefault(vehicle, text) == text and texts.setdefault(text, vehicle) == vehicle,
                "Inconsistent vehicle/label mapping")
        context = (vehicle, recording, row["video_sha256"], row["lighting"], row["moving"])
        require(passages.setdefault(passage, context) == context, "Conflicting passage metadata")
        require(videos.setdefault(row["video_sha256"], passage) == passage, "Repeated video")
        first = unique.setdefault(row["image_sha256"], row)
        require(all(first[k] == row[k] for k in ("passage_id", "bbox", "readable")),
                "Duplicate frame crosses passages or disagrees with label")
    require(unique, "No labeled frames")
    return list(unique.values())


def assign(rows):
    # A recording containing multiple vehicles and a vehicle seen in multiple
    # recordings must stay together, including all transitive connections.
    parents = {}

    def find(key):
        while parents.setdefault(key, key) != key:
            parents[key] = parents[parents[key]]
            key = parents[key]
        return key

    for row in rows:
        a, b = find("v:" + row["vehicle_id"]), find("r:" + row["recording_id"])
        parents[max(a, b)] = min(a, b)
    groups = sorted({find(k) for k in parents}, key=lambda k: digest(("pelak-v1:" + k).encode()))
    require(len(groups) >= 3, "Need three disjoint vehicle/recording groups")
    n = max(1, len(groups) // 5)
    allocation = {key: ("test" if i < n else "val" if i < 2 * n else "train")
                  for i, key in enumerate(groups)}
    return [dict(row, split=allocation[find("v:" + row["vehicle_id"])]) for row in rows]


def coverage(subset):
    """Report coverage without exposing labels. Moving overlaps the lighting groups."""
    coverage = {}
    for group in ("day", "night", "moving"):
        rows = [r for r in subset if r["lighting"] == group or (group == "moving" and r["moving"])]
        coverage[group] = dict(passages=len({r["passage_id"] for r in rows}),
                               vehicles=len({r["vehicle_id"] for r in rows}))
    return coverage


def split_summary(subset, payload):
    return dict(sha256=digest(payload), frames=len(subset),
                passages=len({r["passage_id"] for r in subset}),
                vehicles=len({r["vehicle_id"] for r in subset}), coverage=coverage(subset))


def _prepare(root):
    folders = sorted(inside(root, "passages").iterdir())
    rows = [r for f in folders for r in labels(root, f)]
    assigned = assign(validate(root, rows))
    return assigned, len(rows) - len(assigned)


def preflight(root):
    """Report coverage before locking, without writing manifests or disclosing identities."""
    root = private_root(root)
    require(not (root / "frozen").exists(), "Already frozen")
    assigned, _ = _prepare(root)
    return {name: coverage([r for r in assigned if r["split"] == name]) for name in SPLITS}


def freeze(root):
    root = private_root(root)
    target = root / "frozen"
    require(not target.exists() and not target.is_symlink(), "Frozen set exists, refusing to replace")
    assigned, removed = _prepare(root)
    with tempfile.TemporaryDirectory(dir=root) as staging:
        work = Path(staging) / "frozen"
        work.mkdir(mode=0o700)
        lock = {"schema": 1, "exact_duplicates_removed": removed, "splits": {}}
        for name in SPLITS:
            subset = [r for r in assigned if r["split"] == name]
            payload = b"".join(encode(r) for r in subset)
            (work / (name + ".jsonl")).write_bytes(payload)
            lock["splits"][name] = split_summary(subset, payload)
        raw = encode(lock)
        (work / "lock.json").write_bytes(raw)
        work.rename(target)
    return digest(raw)


def load_split(root, split, pin):
    """Read only one split. Require a lock pin supplied independently by the custodian."""
    root = private_root(root)
    require(split in SPLITS, "Unknown split")
    raw = inside(root, "frozen/lock.json").read_bytes()
    require(digest(raw) == pin, "Wrong freeze pin")
    lock = json.loads(raw)
    require(lock["schema"] == 1, "Unknown freeze version")
    content = inside(root, "frozen/" + split + ".jsonl").read_bytes()
    require(digest(content) == lock["splits"][split]["sha256"], "Modified split manifest")
    rows = [json.loads(line) for line in content.splitlines()]
    require(all(r["split"] == split for r in rows), "Wrong split membership")
    verified = validate(root, rows)
    require(split_summary(verified, content) == lock["splits"][split], "Wrong partition summary")
    return verified


def export_training(root, output, pin):
    """Custodian only. Publish a verified training tree without copying whole directories."""
    root = private_root(root)
    output = Path(output)
    require(output.name not in ("", ".", ".."), "Specify a new directory")
    parent = private_root(output.parent)
    output = parent / output.name
    require(not output.is_relative_to(root) and not output.exists() and not output.is_symlink(),
            "Choose a new private destination outside the source root")
    paths = {Path("frozen/lock.json")}
    for split in ("train", "val"):
        paths.add(Path("frozen", split + ".jsonl"))
        for row in load_split(root, split, pin):
            for field in ("video", "permission", "image_path"):
                path = Path(row[field])
                require(path.parts[0].casefold() != "frozen", "Reserved dataset directory")
                require(path.name.casefold() != "custodian-diagnostics.json", "Private evaluator record")
                paths.add(path)
    with tempfile.TemporaryDirectory(dir=parent) as staging:
        work = Path(staging) / "training"
        work.mkdir(mode=0o700)
        for relative in sorted(paths):
            destination = inside(work, relative)
            destination.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
            with inside(root, relative).open("rb") as src, destination.open("xb") as dst:
                shutil.copyfileobj(src, dst)
        for split in ("train", "val"):
            load_split(work, split, pin)
        work.rename(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(r"C:\pelak-data"))
    sub = parser.add_subparsers(dest="action", required=True)
    command = sub.add_parser("extract")
    for key in ("recording-id", "passage-id", "video", "permission", "source", "license", "lighting"):
        command.add_argument("--" + key, required=True)
    command.add_argument("--approved", required=True, action="store_true")
    command.add_argument("--moving", required=True, type=int, choices=[0, 1])
    command.add_argument("--fps", type=int, default=10)
    sub.add_parser("preflight")
    sub.add_parser("freeze")
    verify = sub.add_parser("verify")
    verify.add_argument("--pin", required=True)
    export = sub.add_parser("export-training")
    export.add_argument("--pin", required=True)
    export.add_argument("--output", type=Path, required=True)
    args = vars(parser.parse_args())
    root, action = args.pop("root"), args.pop("action")
    try:
        if action == "extract":
            args["moving"] = bool(args["moving"])
            print("Extracted frames:", extract(root, **args))
        elif action == "preflight":
            print(json.dumps(preflight(root), indent=2))
        elif action == "freeze":
            print("Custodian SHA-256:", freeze(root))
        elif action == "export-training":
            export_training(root, **args)
            print("Verified training directory created")
        else:
            for name in SPLITS:
                print(name, "verified frames:", len(load_split(root, name, args["pin"])))
    except (OSError, KeyError, TypeError, ArithmeticError, subprocess.SubprocessError, csv.Error, RuntimeError, ValueError):
        parser.exit(2, "Private data operation failed. Check rights, labels, paths, split lock and input hashes.\n")


if __name__ == "__main__":
    main()
