#!/usr/bin/env python3
"""Generate abstract, silent moving-marker clips for decode tests only.

No actual streets, people, vehicles, plate identifiers, model or inference.
Requires ffmpeg and ffprobe present on PATH. Writes only into a new output folder.
"""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess

WIDTH, HEIGHT, FPS = 320, 180, 10
CASES = (
    ("moving-markers", 8, "day"),
    ("dim-markers", 8, "dim"),
    ("occluded-markers", 8, "occluded"),
    ("multiple-markers", 8, "multiple"),
    ("negative-empty", 8, "empty"),
    ("long-markers", 60, "multiple"),
)


def frame_at(index, condition):
    # Abstract graphic: two horizontal lanes and moving colored blocks.
    background = (26, 29, 34) if condition != "dim" else (7, 9, 15)
    frame = bytearray(bytes(background) * (WIDTH * HEIGHT))

    def rect(x, y, w, h, color):
        x1, x2 = max(x, 0), min(x+w, WIDTH)
        y1, y2 = max(y, 0), min(y+h, HEIGHT)
        if x1 >= x2 or y1 >= y2:
            return
        stripe = bytes(color) * (x2-x1)
        for yy in range(y1, y2):
            start = (yy*WIDTH+x1)*3
            frame[start:start+len(stripe)] = stripe

    lane = (100, 105, 110) if condition != "dim" else (20, 22, 27)
    for x in range(0, WIDTH, 48):
        rect(x, 87, 30, 3, lane)
    if condition != "empty":
        x = (index*7) % (WIDTH+80)-80
        color = (42, 155, 175) if condition != "dim" else (25, 50, 55)
        rect(x, 36, 74, 34, color)
        # Blank high-contrast marker, intentionally not a real or legible plate.
        rect(x+44, 49, 23, 9, (235, 235, 235) if condition != "dim" else (85, 85, 85))
        if condition == "multiple":
            other = WIDTH-(index*5+100) % (WIDTH+72)
            rect(other, 106, 66, 30, (190, 105, 40))
            rect(other+4, 117, 20, 8, (235, 235, 235))
        if condition == "occluded":
            rect(143, 18, 30, 62, (74, 74, 80))
    return frame


def generate_case(out, name, seconds, condition):
    path = out / (name+".mp4")
    cmd = ["ffmpeg", "-v", "error", "-nostdin", "-n", "-f", "rawvideo",
           "-pixel_format", "rgb24", "-video_size", f"{WIDTH}x{HEIGHT}", "-framerate", str(FPS),
           "-i", "-", "-an", "-c:v", "libx264", "-threads", "1", "-preset", "veryfast",
           "-crf", "25", "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(path)]
    with subprocess.Popen(cmd, stdin=subprocess.PIPE) as proc:
        try:
            for i in range(seconds*FPS):
                proc.stdin.write(frame_at(i, condition))
        finally:
            proc.stdin.close()
        if proc.wait() != 0:
            raise RuntimeError(f"Encoding failed for {name}")
    # ffprobe counts decoded frames, then ffmpeg independently reads every frame.
    probe = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-count_frames",
                            "-show_entries", "stream=codec_name,width,height,nb_read_frames:format=duration",
                            "-of", "json", str(path)], check=True, capture_output=True, text=True)
    metadata = json.loads(probe.stdout)
    stream = metadata["streams"][0]
    assert int(stream["nb_read_frames"]) == seconds*FPS
    assert (stream["width"], stream["height"], stream["codec_name"]) == (WIDTH, HEIGHT, "h264")
    subprocess.run(["ffmpeg", "-v", "error", "-xerror", "-nostdin", "-i", str(path), "-f", "null", "-"],
                   check=True)
    return {"file": path.name, "condition": condition, "duration_seconds": seconds,
            "frames_decoded_on_host": seconds*FPS, "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
            "bytes": path.stat().st_size}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path, help="new directory, must not already exist")
    args = parser.parse_args()
    if not shutil.which("ffmpeg") or not shutil.which("ffprobe"):
        parser.error("ffmpeg and ffprobe required")
    args.out.mkdir(parents=True, exist_ok=False)
    report = {"scope": "synthetic decode only; no OCR or Android execution", "fps": FPS,
              "width": WIDTH, "height": HEIGHT, "clips": []}
    for case in CASES:
        report["clips"].append(generate_case(args.out, *case))
    report["total_decoded_frames"] = sum(c["frames_decoded_on_host"] for c in report["clips"])
    (args.out/"MANIFEST.json").write_text(json.dumps(report, indent=2)+"\n")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
