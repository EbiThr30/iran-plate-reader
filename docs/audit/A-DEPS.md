# A-DEPS: static dependency and asset audit

> **Superseded for current status:** owner risk acceptance was signed
> 2026-12-31 for personal, non-commercial use. The app is owner-enabled with a
> user-installed, SHA-pinned model and no bundled weights; real accuracy,
> latency and RAM are NOT MEASURED. This audit preserves the pre-activation
> inspection. See `LICENSE_DECISION.md`, `MODEL_GATE_DECISION.md` and
> `CURRENT_ENGINEERING_STATUS.md`.

Scope: worktree `wp/a-deps`, baseline `959169950242650b681e873b099ffb711c70f4de`.
Static inspection only; no Gradle execution, downloads, external queries or
independent license, vulnerability or stable-release verification. This is
not legal advice or release clearance.

## Dependency code and build

**Evidenced.** `gradle/libs.versions.toml` declares AGP 9.3.1, Kotlin
2.4.21, Compose BOM 2026.12.00, Navigation 2.10.2, Activity 1.13.0,
Lifecycle 2.11.0, CameraX 1.6.2 and ONNX Runtime Android 1.32.0.
`app/build.gradle.kts` declares Compose, Activity, Navigation, Lifecycle and
CameraX as implementation dependencies, plus test/debug dependencies. The
ONNX Runtime catalog entry is not referenced by any inspected build manifest;
its declaration alone does not establish that it is resolved or shipped.
`core/database/build.gradle.kts` separately declares Room 2.8.5 and KSP
2.3.15; the app's direct project dependencies do not include that module.
Root build declares Roborazzi plugin 1.82.0; app tests declare Roborazzi
1.82.0, Robolectric 4.18.1, AndroidX test core 1.6.1 and other test
libraries. `settings.gradle.kts` configures Google, Maven Central and the
plugin portal; `gradle/wrapper/gradle-wrapper.properties` pins Gradle 9.6.0
and a distribution checksum.

`docs/LICENSE_AUDIT.md` records that CameraX 1.6.2 direct artifact POMs
declare Apache-2.0, and that their transitive dependencies and release notices
remain unaudited. This is a prior audit claim, not a POM recheck here. That
document also records candidate code license evidence, including MIT,
GPL-3.0 and Apache-2.0 entries, with separate runtime and dependency caveats;
those candidates are not established as app dependencies by that record.

**Unresolved.** Exact resolved and packaged dependency graphs, transitive
licenses, bundled third-party notices, compatibility and distribution
obligations need verification for each actual build variant. No tracked
dependency lockfile, verification metadata or SBOM was found by filename.
The catalog and manifests are declarations, not proof artifacts exist, resolve
as expected, are stable/latest releases, or are secure. Vulnerabilities,
advisories, fixes and stable-release status were **not independently checked**
for any direct or transitive dependency, plugin or tool. Prior build and
compatibility claims in `docs/adr/ADR-0001-build-versions.md` were not rerun
or independently verified.

## Model weights

**Evidenced.** `model-assets/manifest.json` is zero bytes, not a populated
JSON asset manifest; its detector, recognizer, vehicle and labels directories
contain only empty `.gitkeep` files. `app/src/main/assets` contains the font
license notice, not weights. No `.onnx`, `.pt`, `.pth`, `.tflite`, `.pb` or
`.safetensors` files were found in this worktree. This extension check is not
proof that no model can exist in another format or outside the worktree.
`docs/MODEL_GATE_DECISION.md` records the pre-activation gate; `docs/MODEL_CARD.md` says no model was selected or evaluated.

**Unresolved.** The previous `docs/LICENSE_AUDIT.md` screening marks
candidate weights unknown / not verified for rights and identifies missing
per-checkpoint license, provenance and training-data rights. No weight was
downloaded, inspected, verified, or cleared here. Code or runtime licensing
does not grant weight rights; exact artifact, hash, commercial and redistribution
rights and conversion terms remain to be established before use.

## Datasets

**Evidenced.** `data-collection/dataset_manifest.csv` contains only a header;
`data-collection/README.md` describes it as an empty schema template.
`docs/MODEL_CARD.md` reports no permissioned real evaluation sample, and the
license audit records synthetic fixtures as metric-arithmetic tests rather
than real model evaluation.

**Unresolved.** The prior audit marks candidate training/evaluation data,
including Hezar and IR-LPR data, unknown / not verified for rights for
permissions and commercial rights. Capture permissions, privacy/legal basis,
redistribution, provenance, training and held-out evaluation rights must be
independently established for each selected dataset; an empty manifest does not
prove that no private or external data exists. No dataset was downloaded or
independently audited.

## Fonts

**Evidenced.** `app/src/main/res/font/` contains Vazirmatn Regular and Bold;
`app/src/main/assets/licenses/vazirmatn-ofl.txt` contains the copyright and
full SIL OFL 1.1. The OFL permits bundling with software subject to its
conditions, including retaining copyright and license; the font cannot be
sold alone. `NOTICE` and `docs/LICENSE_AUDIT.md` attribute the files to
upstream commit `6e553e33489a8f9dfaccc76860a2e3f3c1e66de7`, describe them
as unmodified and report a previous SHA-256 match. Local SHA-256 values:

| File | SHA-256 |
|---|---|
| `vazirmatn_regular.ttf` | `b69fd4c680b8f3f225feabcc655a2c585d97627b8f5f5c0f9985e894069f3a56` |
| `vazirmatn_bold.ttf` | `f635fdbea28f265de395ba83b4b1570dcf2f58d13c65469e61903b1c2d2ae723` |

**Unresolved.** The upstream revision and matching bytes were not independently
retrieved or checked here. Verify inclusion and accessibility of the notice in
each distributable and all OFL conditions, particularly if fonts are modified.

## APK size

No `.apk` was found under this worktree, including ignored files, during
inspection. No APK size can be measured or claimed from this inspection;
no build was run. This does not exclude APKs elsewhere.
