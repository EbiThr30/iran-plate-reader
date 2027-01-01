# Install the Pelak Test app alongside the main app

> See [current release status](../README.md#release-status-after-prs-27-and-28-main-b1d1efa) and [Platrix](BUNDLED_PLATRIX.md). Historical results apply only to the revisions tested. Single-file private instructions are legacy only.

The production application ID and its existing installed data are intentionally unchanged. **Do not merge the old PR #26 default-ID/manifest patch**: it changed both fields globally. The current build-type-specific alternative preserves the production ID and adds the same independent ID used by that old test build.

| Variant | Android package ID | Launcher name | Model packaging |
|---|---|---|---|
| `debug`, `release` | `com.example.iranplatereader` | Iranian Plate Reader | Weight-free |
| `pelakTest` | `com.example.iranplatereader.pelaktest` | Pelak Test | Weight-free |
| `privateDebug` (owner-local opt-in) | `com.example.iranplatereader` | Iranian Plate Reader | Exact pinned asset; existing production upgrade path |
| `privatePelakTest` (owner-local opt-in) | `com.example.iranplatereader.pelaktest` | Pelak Test | Exact pinned asset; alternative build of the test app |

Main and Pelak Test are two separate Android sandboxes (data, permissions, model installation and local review/export history). Neither imports the other's records. `privateDebug` is **not** a separate app from main; `privatePelakTest` is **not** a third app separate from Pelak Test. Use the private variant only as the owner's explicitly local alternative for that identity. Updating an already-installed test app from PR #26 requires a compatible signing certificate and version; its `.pelaktest` ID is intentionally preserved. If Android rejects an update due to signature/version, stop. Do not uninstall, clear data, force downgrade, or replace a different package to bypass it.

## Windows (PowerShell): ordinary, weight-free test candidate

Run in the existing repository with its pinned Gradle wrapper, JDK 17, Android SDK and build-tools `36.0.0`. No model property or weight file is needed to build this variant.

```powershell
.\gradlew.bat :app:assemblePelakTest
if ($LASTEXITCODE -ne 0) { throw 'Pelak Test build failed; do not install an earlier APK.' }
$apk = '.\app\build\outputs\apk\pelakTest\app-pelakTest.apk'
$aapt = "$env:ANDROID_HOME\build-tools\36.0.0\aapt.exe"
python .\tools\check_apk_identity.py --aapt $aapt --identity pelak-test --apk $apk
if ($LASTEXITCODE -ne 0) { throw 'Wrong APK identity; do not install.' }
python .\tools\check_android_model.py --apk $apk
if ($LASTEXITCODE -ne 0) { throw 'APK verification failed; do not install.' }
Get-FileHash -Algorithm SHA256 $apk
```

Install **only** the verified `Pelak Test` APK on the owner's authorized device using normal Android APK installation. For deliberate updating of an existing compatible Pelak Test installation on a single authorized USB-debug device, the usual package-manager update command is `adb install -r <verified-test-apk>`. Confirm the package ID and signing/version compatibility first; do not install the production APK when intending a separate test. Open the **Pelak Test** launcher entry and use the existing offline model picker to install the owner's SHA-pinned model locally if desired. Prior main app data is not automatically visible in Pelak Test.

## Owner-only, model already in the test APK

The separate explicit `privatePelakTest` task is described in [Private debug APK](PRIVATE_DEBUG_APK.md). It requires the very same owner-local, non-CI, single-task, no-cache/no-scan safeguards and exact pinned asset verification as `privateDebug`. Never publish, share, or upload either private APK or the model. This does not change rights, activation or model acceptance.

## CI and result evidence

CI builds both ordinary debug and `pelakTest`, checks the actual APK package IDs/default labels/launcher activities with Android `aapt`, verifies both weight-free and checks native libraries. The existing main synthetic emulator suite remains the full app/JNI, database and screenshot gate. On that same disposable hosted emulator only, CI then installs the test APK alongside main, confirms both package-manager entries, distinct app UIDs and synthetic private marker contents, starts each launcher, re-installs Pelak Test via `adb install -r`, and checks both packages and private markers are retained. The reinstall uses the same CI-signed artifact and version. This is side-by-side installation/launch and isolation evidence, not proof of arbitrary previously installed APK compatibility or physical S21 behavior.

The `pelak-test-apk` artifact is a host-verified weight-free candidate. `emulator-verified-pelak-test-apk` is uploaded only after the current run's emulator gate and side-by-side smoke succeed, with SHA-256 and exact revision. It is not a full separate instrumented suite on that variant; full instrumentation remains on the ordinary debug app. Use only a verified exact build rather than a stale APK. Real-model accuracy and physical-device acceptance remain separate.
