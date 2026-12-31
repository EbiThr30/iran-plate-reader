# Owner-only private local APK with the pinned offline model

This opt-in path is for installing the app on the owner's own device without separately
selecting the model file in the app. It does **not** change the existing model-activation
or rights decision, assert an upstream license, authorize distribution, or authorize a
public model APK. The ordinary `debug` and `release` builds, CI, and published artifacts
remain weight-free. A separate debug-equivalent `privateDebug` build variant exists only
for the explicit owner-local invocation below. Its output is intentionally not called
`app-debug.apk`.

## Windows (PowerShell)

Use the existing pinned Gradle wrapper, JDK 17 and a configured Android SDK. The owner
must already possess the exact input file, outside the Git checkout. Nothing is downloaded
by this model-packaging path. Replace the sample path with the actual local file.

```powershell
$model = 'C:\Users\YOUR_NAME\Documents\Models\iran_lpr_yolov8_640.onnx'
Get-FileHash -Algorithm SHA256 $model
```

Compare the result with this **exact** pinned SHA-256 (case insensitive):

```text
548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd
```

From the repository folder:

```powershell
.\gradlew.bat --no-build-cache --no-configuration-cache --no-scan :app:assemblePrivateDebug "-PlpiPrivateModel=$model"
if ($LASTEXITCODE -ne 0) { throw 'Private APK build failed; do not use an older output.' }
python .\tools\check_android_model.py --private-model --apk .\app\build\outputs\apk\privateDebug\app-privateDebug.apk
if ($LASTEXITCODE -ne 0) { throw 'Private APK verification failed.' }
Get-FileHash -Algorithm SHA256 .\app\build\outputs\apk\privateDebug\app-privateDebug.apk
```

The command must be the single explicitly listed task, on the owner's local computer,
not CI/GitHub Actions. Keep cache and scan switches as shown. Do not copy the weights to
`app/src/main/assets` or any tracked folder, put the property in a persistent Gradle
configuration, request `bundle`, `publish`, generic `assemble` or release tasks with the
property, or upload the output. The private generated directory is under the ignored
`app/build/generated/lpi-private-model/assets/`; the private APK is under the separate
ignored `app/build/outputs/apk/privateDebug/` directory. Only use the output after **both**
build and verification succeed. The prior output can remain after a failed build; it is
not evidence of a current successful build.

The packaging task reads a maximum of 16,000,001 bytes and only writes the exact
SHA-pinned, nonempty candidate (at most 16,000,000 bytes) to the generated asset path
`assets/lpi-model/iran-640.onnx` in this private APK. The private APK verifier independently
hashes the packaged bytes and rejects missing, additional, renamed, duplicate, oversized or
incorrect model entries; it also checks the existing ONNX Runtime and JNI libraries for
both arm64-v8a and x86_64. This is a package-integrity check, not an inference test.

## Install and test privately

Install `app-privateDebug.apk` only on the owner's own device via the existing normal
Android install flow. This is a debug variant using the same application ID, so a signature
mismatch may prevent it from replacing an existing installation. Do not uninstall the
existing app or delete its data to overcome a mismatch. Keep the APK and model local;
shipping an APK with an embedded model would also redistribute the model.

The existing runtime discovers the bundled candidate and materializes it into the app's
private no-backup directory on first model initialization, with the same digest, size,
empty-frame probe and tensor contract gates as the ordinary user-installed candidate.
No network connection or separate model picker is required for a fresh private installation.
Open the model management screen, confirm the status on that device, and then start a
new camera/video session in airplane mode. A runtime-verified status only validates the
blank-frame probe; real recognition accuracy, latency and RAM are not measured by this
build or package verification. Existing local app data may include a previously installed
model; no user data is erased by this build setup.

## Return to an ordinary weight-free APK

Remove the `-PlpiPrivateModel` argument. Build and verify the ordinary debug variant:

```powershell
.\gradlew.bat :app:assembleDebug
python .\tools\check_android_model.py --apk .\app\build\outputs\apk\debug\app-debug.apk
```

The normal verifier rejects any recognized model weights, including the private asset.
The ordinary APK no longer contains model weights, but does not erase any model already
installed in the app's private data on the owner's device. If no private output is needed
anymore, run a separate `:app:clean` invocation without the property to remove generated
app outputs. Do not delete the original owner model, app data, or other files.

No existing license, upstream rights evidence, signed risk decision, or public-distribution
policy is amended here. Do not publish, redistribute, or sell private model APKs or model
weights. Source-level and synthetic verifier testing is not a real-device/model execution
claim.
