# Owner-only private local APK with the pinned offline model

> See [current release status](../README.md#release-status-after-prs-27-and-28-main-b1d1efa) and [Platrix](BUNDLED_PLATRIX.md). Historical results apply only to the revisions tested. Single-file private instructions are legacy only.

This opt-in path is for installing the app on the owner's own device without separately
selecting the model file in the app. It does **not** change the existing model-activation
or rights decision, assert an upstream license, authorize distribution, or authorize a
public model APK. The ordinary `debug` and `release` builds, CI, and published artifacts
remain weight-free, including the side-by-side `pelakTest` variant. The established
`privateDebug` variant retains the main package ID and is therefore not a separate app.
An alternate explicit owner-local `privatePelakTest` variant targets the independent
Pelak Test package ID. Neither private variant exists in ordinary/CI builds; neither
output is called `app-debug.apk`. See [Pelak Test identities](PELAK_TEST_APK.md).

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
python .\tools\check_android_model.py --legacy-model --apk .\app\build\outputs\apk\privateDebug\app-privateDebug.apk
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
incorrect model entries. Both APK modes allow only the app's font license and Android's
`dexopt/baseline.prof` and `dexopt/baseline.profm` assets; private mode additionally allows
the exact pinned model path. Other asset paths are rejected regardless of extension, and
weight-file suffix checks remain in force outside assets. This path allowlist does not
inspect the contents of the other allowed assets or detect renamed weights outside assets.
The verifier also checks the existing ONNX Runtime and JNI libraries for both arm64-v8a and
x86_64. This is a package-integrity check, not an inference test.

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

## Alternative: the owner's private Pelak Test app

To install an owner-local bundled-model candidate alongside the main app without changing its package ID or data, use this **single task instead** of `assemblePrivateDebug`. This produces the same isolated **Pelak Test** identity as the ordinary weight-free `pelakTest` variant and intentionally replaces only a compatible existing Pelak Test app, not main. The existing `privateDebug` path remains untouched.

```powershell
.\gradlew.bat --no-build-cache --no-configuration-cache --no-scan :app:assemblePrivatePelakTest "-PlpiPrivateModel=$model"
if ($LASTEXITCODE -ne 0) { throw 'Private Pelak Test build failed; do not use an older output.' }
$apk = '.\app\build\outputs\apk\privatePelakTest\app-privatePelakTest.apk'
$aapt = "$env:ANDROID_HOME\build-tools\36.0.0\aapt.exe"
python .\tools\check_apk_identity.py --aapt $aapt --identity pelak-test --apk $apk
if ($LASTEXITCODE -ne 0) { throw 'Private Pelak Test identity invalid; do not install.' }
python .\tools\check_android_model.py --legacy-model --apk $apk
if ($LASTEXITCODE -ne 0) { throw 'Private Pelak Test APK validation failed; do not install.' }
Get-FileHash -Algorithm SHA256 $apk
```

Only after all checks succeed, install on the owner's own device, verify **Pelak Test** launcher name and local runtime status. Private Pelak Test's generated assets use a separate ignored `app/build/generated/lpi-private-pelak-test-model/assets/` directory, not ordinary test or previous private-debug assets. Same authorization, package size/digest checks, no-CI/no-publish/no-cache/no-scan and outside-checkout model requirement apply. Keep the APK local. A signature/version mismatch must not be bypassed by uninstalling or deleting any app data. For weight-free side-by-side testing use `:app:assemblePelakTest` with no private model property as described in [Pelak Test identities](PELAK_TEST_APK.md).

## Return to an ordinary weight-free APK

Remove the `-PlpiPrivateModel` argument. Build and verify the ordinary debug variant:

```powershell
.\gradlew.bat :app:assembleDebug
python .\tools\check_android_model.py --apk .\app\build\outputs\apk\debug\app-debug.apk
```

The normal verifier rejects unlisted assets and recognized model-weight suffixes, including
the private asset.
The ordinary APK no longer contains model weights, but does not erase any model already
installed in the app's private data on the owner's device. If no private output is needed
anymore, run a separate `:app:clean` invocation without the property to remove generated
app outputs. Do not delete the original owner model, app data, or other files.

No existing license, upstream rights evidence, signed risk decision, or public-distribution
policy is amended here. Do not publish, redistribute, or sell private model APKs or model
weights. Source-level and synthetic verifier testing is not a real-device/model execution
claim.
