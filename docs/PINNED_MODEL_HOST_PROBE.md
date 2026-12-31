# Pinned model host probe (2026-12-31)

Owner-authorized local file only, not committed or redistributed. SHA-256
`548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`;
12,297,320 bytes, matching the runtime pin. ONNX checker passed (IR 8, opset
18). The embedded Ultralytics `names` metadata explicitly maps every class ID
0–40; `model-assets/labels/data.yaml` is **labels-only**, not the original
training `data.yaml` (training paths and dataset are not available). Classes
35–40 are `taxi`, `disabled`, `police`, `D`, `S`, and `protocol`. The app
preserves these exact class names as bracketed raw review tokens, without
claiming a verified Persian glyph or special-plate grammar. No activation,
rights, weight-packaging, or model policy changed.

## Host runtime evidence

Python ONNX Runtime 1.22.0 CPU, two intra-op threads: input `images`, float32
`[1,3,640,640]`; output `output0`, float32 `[1,45,8400]`; metadata matched the
labels manifest. Uniform black, gray (114/255), and white frames all returned
finite tensors, zero anchors over the existing 0.45 threshold. Peak class
scores approximately 0.00440946, 0.0000113547, and 0.0124539 respectively.
These probes establish host compatibility, not Android execution or speed.

## Synthetic dual-tile observations

Artificial graphics (not vehicle photos), using local DejaVu Sans Bold, with
intended text `12ب34567` and `89ی12345`. All tensors finite. Full host probe
ran actual Kotlin `IranianYolo.detections`, `readWithRetry`, existing parser,
`RetryView.fromOriginal` projection and production `enhanceDarkRetry` (no
fixture needed enhancement). Host rasterization used Pillow bilinear and
pixel-center clipping instead of Android Canvas; no Android claim is made.

| Tile width / gray background | Plate anchors before NMS | Final regions | Retry calls | Final raw OCR | Syntactic validity |
|---|---:|---:|---:|---|---|
| 280 / 114 | 0 | 0 | 0 | none | n/a |
| 140 / 255 | 18 | 2 | 1 | empty; `89133` | both false |
| 190 / 255 | 16 | 2 | 2 | `1ب34947`; `89133` | both false |
| 140 / 30 | 6 | 1 | 1 | `12ب33567` | true, **but wrong digit** |
| 190 / 30 | 0 | 0 | 0 | none | n/a |

Two distinct regions were retained in two artificial scenarios, but no final
OCR result exactly matched the intended synthetic strings. Grammatical validity
is not correctness: the one syntactically valid incorrect reading must still
remain `needs_review`. No threshold was lowered. Results are insufficient for
real-plate detection/recognition accuracy or claims about physical Android
camera behavior. The result card consumes the manual plate value or the
syntactically valid `plateText`; raw-only text is shown as an explicitly
unconfirmed suggestion on the detail page and is not an automatically
approved plate. Real accuracy, phone latency/RAM, and end-to-end video
acceptance require permissioned labeled data and physical-device tests.

## Reproduce locally (opt-in only)

No network fetch or model bundling is performed by either script. Use a
local pinned ONNX and a local Persian-capable bold font, Python NumPy, Pillow,
ONNX Runtime, and a matching standalone Kotlin compiler classpath (including
stdlib and its dependencies). Use DejaVu Sans Bold to reproduce these fixtures.

```sh
python tools/verify_pinned_model.py "$OWNER_ONNX" --synthetic-tiles "$LOCAL_FONT"
python tools/host_ocr_retry_probe.py "$OWNER_ONNX" "$LOCAL_FONT" --kotlin-classpath "$KOTLIN_COMPILER_CLASSPATH"
```

The first command reports the model contract and pre-NMS anchor counts; the
second compiles actual production Kotlin sources and reports final regions,
raw OCR, grammar validity and exact synthetic-string equality. All generated
fixture images, tensors and host jar are removed by the temporary-directory
workflow. These are not required CI checks; the weight-free tests remain.

A separate [actual JVM/ONNX Runtime Java compatibility test](PINNED_MODEL_JVM_PROBE.md)
checks the same pinned model through the official host Java/native runtime, independently
of Python and Android.
