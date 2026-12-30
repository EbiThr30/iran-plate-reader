#!/usr/bin/env bash
# Generates only a uniform, silent test fixture. No input media or model is used.
set -euo pipefail
output="${1:-app/src/androidTest/assets/synthetic-10min-blank.mp4}"
mkdir -p "$(dirname "$output")"
# Avoid partially generated outputs if ffmpeg or validation fails.
tmp=$(mktemp "$(dirname "$output")/.synthetic-10min-XXXXXX.mp4")
trap 'rm -f -- "$tmp"' EXIT
ffmpeg -v error -nostdin -y -f lavfi -i 'color=c=gray:s=320x180:r=10' \
  -frames:v 6000 -an -c:v libx264 -preset ultrafast -threads 1 -pix_fmt yuv420p \
  -movflags +faststart "$tmp"
python3 - "$tmp" <<'PY'
import json, subprocess, sys
probe = json.loads(subprocess.check_output([
    "ffprobe", "-v", "error", "-count_frames", "-show_streams", "-of", "json", sys.argv[1]
], text=True))
streams = probe["streams"]
assert len(streams) == 1, streams
s = streams[0]
assert (s["codec_name"], s["codec_type"], s["width"], s["height"], s["r_frame_rate"], int(s["nb_read_frames"])) == ("h264", "video", 320, 180, "10/1", 6000), s
assert abs(float(s["duration"]) - 600) < 0.001, s
print("Generated uniform synthetic video: 320x180, 6000 decoded frames, 600 seconds, no audio")
PY
mv -f -- "$tmp" "$output"
