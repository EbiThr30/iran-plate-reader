# Owner-opt-in JVM ONNX Runtime Java model check (P0-1)

This test executes the exact owner-supplied pinned model through the **official ONNX
Runtime Java/native CPU runtime on a host JVM**, not through Python, Android, a mocked
runtime or a synthetic ONNX substitute. It does not activate or package weights in CI,
change the Android dependency, or change any model/license gate. No weights, runtime JARs
or generated inference tensors are committed or published. It runs only when the owner
explicitly supplies their existing local model path, and rejects known CI environments
before opening the model.

## Run locally

Use a JDK (Java source launcher, JDK 17+; tested on 21.0.13.1), the owner's existing
local ONNX file, and an official local [Microsoft ONNX Runtime Java 1.32.0 JAR](https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.32.0/onnxruntime-1.32.0.jar)
from Maven Central. Its observed byte SHA-256 during this test was
`5f14563a52ac9dd5166c18b18ce837fd7589d4834e76e4e552c7b053d4b0538c`.
The independently verified model SHA-256 is
`548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`.
Keep both files outside the repository. The test itself downloads nothing.

PowerShell, from the repository folder:

```powershell
$jar = 'C:\Users\YOUR_NAME\Documents\Models\onnxruntime-1.32.0.jar'
$model = 'C:\Users\YOUR_NAME\Documents\Models\iran_lpr_yolov8_640.onnx'
Get-FileHash -Algorithm SHA256 $jar, $model
java --class-path "$jar" .\tools\PinnedModelJvmProbe.java "$model" .\model-assets\labels\data.yaml
if ($LASTEXITCODE -ne 0) { throw 'JVM model compatibility probe failed.' }
```

Linux/macOS (using the corresponding supported native host runtime bundled in the JAR):

```sh
sha256sum "$LOCAL_ORT_JAR" "$OWNER_ONNX"
java --class-path "$LOCAL_ORT_JAR" tools/PinnedModelJvmProbe.java "$OWNER_ONNX" model-assets/labels/data.yaml
```

The code also accepts [official ONNX Runtime Java 1.22.0](https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.22.0/onnxruntime-1.22.0.jar),
the host counterpart of the app's currently explicit Android runtime version, independently
executed in this check. Observed Java 1.22.0 JAR SHA-256:
`41bb3b51b6a2e489cd39f538d5a1c74e4333845ab1ccad63e752b6f19ebeee45`.
The JVM check asserts one of these two tested native runtime versions, not the version
of the Android binary on a device.

## Actual executed results (2026-12-31)

Linux host JVM 21.0.13.1, official Java/native ONNX Runtime **1.32.0 and 1.22.0**,
CPU, two intra-op threads. Both runs passed using exactly 12,297,320 local model
bytes matching the app SHA-256 pin. Each independently verified:

- One input named `images`, float32 `[1,3,640,640]`.
- One output named `output0`, float32 `[1,45,8400]`.
- Embedded `names` metadata IDs and names matched all 41 entries in the validated
  labels-only manifest (not the original unavailable dataset YAML).
- Actual inference on black, gray (114/255), and white blank tensors returned a
  finite float32 output of the expected shape with **zero** class-threshold anchors
  at 0.45 for all three frames.

| Uniform input | Highest class score (both JVM runtimes) | Threshold anchors |
|---|---:|---:|
| Black | 0.0044094622 | 0 |
| Gray | 0.000011354685 | 0 |
| White | 0.012453884 | 0 |

Negative checks were also executed against the Java 1.32.0 probe: an incorrect model
SHA was rejected before native session creation; a modified class-40 manifest label
was rejected against embedded metadata; and a CI environment was rejected before
attempting to open a model. The probe disables ORT telemetry before creating the
session. ORT 1.32.0 emitted a host initialization warning about an unavailable persistent
telemetry device ID; inference still passed, and the probe requests no network transfer.

This is a deterministic contract/compatibility test, not evidence of real OCR accuracy,
Android JNI/phone behavior, performance or release readiness. The app's native Android
runtime and physical-device acceptance remain separate checks.
