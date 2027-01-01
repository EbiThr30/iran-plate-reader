# Local Pelak Test with two pinned models

The public checkout, CI and PR artifacts contain no weights. The owner's local Android app prefers the bundled pair. If neither is present or verification fails, the existing single-stage owner installation remains available. Importing a legacy file does not replace a working internal pair. Never publish an APK containing these weights. The project license is unchanged. See NOTICE for the detector's AGPL metadata and the upstream card's MIT declaration.

The owner can download the two files during the build or supply a local copy from [Dibachain/Platrix](https://huggingface.co/Dibachain/Platrix/tree/7684c9c53e82d6a4a97e96798b8262d9b713ab37) in an external folder. Leave the source checkout weight-free.

| Asset | Bytes | SHA-256 |
|---|---:|---|
| plate_yolo_fallback.onnx | 12265080 | a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af |
| ocr_crnn.onnx | 10452525 | 45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e |

Use a clean committed checkout, Python 3.10+, JDK 17 and ANDROID_HOME with platform 37.1 and build-tools 36.0.0. Choose a **new** output directory beneath an existing folder on private local storage outside any Git checkout. No hosted CI. The legacy decision covers only iran_lpr_yolov8_640. See [NOTICE](../NOTICE) for unresolved Platrix rights. The temporary clone receives the pair in `app/src/main/assets/models/`. The original checkout verifies the result.

For an explicit one-command download and build, run from the project root on the owner's computer. The script contacts Hugging Face for the pinned revision and checks both files before staging. Temporary build files are removed on normal exit. No model Secret, hosted runner or artifact upload is used. On Windows use `py -3` and your own local paths.

```sh
python3 tools/build_platrix.py --download /private/run-001
```

Alternatively, supply both files in an external directory. This mode never falls back to a model download. Gradle itself may still need network access for dependencies.

```sh
python3 tools/build_platrix.py /private/models /private/run-001
python3 tools/check_android_model.py --private-model --apk /private/run-001/owner-platrix.apk
```

The script checks the Pelak Test identity and verifies the APK signature with apksigner before writing the output directory. To repeat these checks independently before installation, run the following with the same build tools and save the outputs privately. Compare versionCode and the signer digest against the installed package and the issuance record. Stop on any mismatch.

```sh
"$ANDROID_HOME/build-tools/36.0.0/aapt" dump badging /private/run-001/owner-platrix.apk
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs /private/run-001/owner-platrix.apk
```

Keep `verification.txt` beside the APK. It records revision, verification time in UTC, identity, version, signer certificate digest, path, bytes and SHA-256. Pelak Test uses local debug signing. Signature verification alone does not establish signer continuity or production approval. This is a separate build using the Pelak Test ID. It shares its sandbox with an installed Pelak Test, not the main app. Check signing certificate and version before updating. Never clear data or uninstall to bypass incompatibility. The default checker rejects both this pair and legacy weights. Never use a CI APK for this test.

## Release policy

Keep versionCode **1** for the current 0.1.0 engineering baseline. Before a final signed update, inventory the highest issued code per application ID across all channels including owner builds. Record that evidence in the release commit and set the shared code to one plus the maximum across both IDs and the previous committed code. Freeze it for rebuilds of the same release. No clock or CI run numbers. Missing issuance records block promotion. Verify manifest code and signing lineage for each target.

Android remains on CPU ORT **1.22.0** via the Gradle catalog. The old 1.32.0 catalog entry was unused by the app. Legacy JVM comparisons do not justify changing the Android runtime. Reproduce the pair probe using the [official 1.22.0 JVM jar](https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.22.0/onnxruntime-1.22.0.jar), SHA-256 `41bb3b51b6a2e489cd39f538d5a1c74e4333845ab1ccad63e752b6f19ebeee45`.

```sh
java -cp /private/ort.jar tools/PlatrixProbe.java /private/models
```

Host CPU blank probe passed on JDK 21 with both pins, finite detector [1,5,8400] below 0.35 and finite reader [1,31,33]. Reader custom metadata has no license key. See [NOTICE](../NOTICE). Neither a license declaration nor a blank probe clears release.

## S21 acceptance record (pending)

* No physical samples measured (day 0, night 0). Plan a frozen, permissioned holdout of 100 independent passages per condition, one vehicle per passage with no train/tuning overlap. Include motion, glare and distance strata in each group. Two reviewers label full plates before predictions and adjudicate disagreements. Keep source, labels and hashes private. Record unmatched cards, misses, duplicates and wrong reads separately. Count exactly one correct card per passage as success. Run both commands on opaque reviewed outcomes following the [benchmark schema](../benchmark/README.md). Report counts and empirical rates per condition, never extrapolate a population guarantee.
* Record device/OS, APK receipt, cold/warm runs and both engine stages without fallback. Capture per-stage and end-to-end monotonic latency p50/p95, sample count, baseline and peak sampled PSS via `adb shell dumpsys meminfo com.example.iranplatereader.pelaktest`. Compare auto exposure with ShortExposure on matched runs. Record sensor ranges and actual Camera2 capture results for exposure, ISO and AE including restore. Requested settings alone do not pass.
* With synthetic rows and images, export Excel/ZIP and reopen independently. Check row IDs, Persian text, image links, CRC and counts. Repeat after normal close, background process death and a forced stop during export on an isolated test installation. Verify PID changed, committed records survived, incomplete outputs are rejected and retry produces one complete archive. Retain sanitized logs and file hashes locally. No device result recorded yet.

```sh
python3 benchmark/scripts/evaluate_passages.py /private/outcomes.json
python3 benchmark/scripts/field_acceptance.py /private/outcomes.json --minimum-per-condition 100
```

## Evidence and limits

On a CPU host, run `python tools/platrix_synthetic.py /tmp/models` with NumPy, Pillow, DejaVu Sans, ONNX Runtime and the two assets plus plate_yolo.onnx (SHA-256 a54e475c402e6036bb5c70f1a6ff75179e76098a5c8039bb5d148c0b6421f5c6). The latter is comparison-only and is incompatible with the manual single-stage picker. Threshold 0.35 produced 8 versus 5 nonempty frames out of 8 generated scenes, and neither detector fired on the negative control. Length eight occurred 6 versus 4 times. No exact-match accuracy was established. The second detector was selected despite its upstream filename. Only one usable full-plate reader was compared with these crops.

Both real graphs passed the pinned direct-buffer blank probe with ONNX Runtime 1.22.0 on a host JVM. Android execution, RAM, lighting, camera control, lifecycle recovery and field accuracy require separate validation. CPU inference uses two intra-op threads. Camera exposure requests 2 ms and ISO 400 bounded to advertised capabilities on supported devices. Fixed exposure may underexpose dark scenes.

The existing manual review policy applies. Voting uses up to ten quality-ranked samples from the most recent fifteen eligible readings in one unique association, with five required. Only aligned eight-slot observations count. Corroboration can update the score of an observed valid candidate, never invent or confirm a plate. The in-memory vote window restarts when the active group is reconstructed. The detector keeps at most 32 boxes after suppression per frame.

## Optional host test with real weights and synthetic cards

Use an external folder containing the two pinned models above and the pinned 1.22.0 JVM jar renamed to `ort.jar`. Use JDK 17 and a configured Android build machine. The opt-in Gradle init script applies the JVM jar only to the debug unit test process. No model is added to an APK. Run this separately from the full suite since it replaces that task's local XML results.

```sh
PLATRIX_PROBE_DIR=/private/models ./gradlew --no-build-cache --no-configuration-cache \
  -I tools/platrix-host/init.gradle :app:testDebugUnitTest --tests '*PlatrixHostTest'
```

With JDK 17, native Robolectric graphics (API 34) and the production Kotlin pipeline at fbe6940, the empty background produced no detections. Eight rendered scales of the **same** synthetic label `12ب34567` produced eight detections. Only scales 1, 2, 5 and 8 matched exactly. Outputs at scales 3, 4, 6 and 7 were `12ب34547`, `17ب34547`, `17ب34567` and `12ع34567`. All eight proposals, including all four mistakes, passed the format and confidence checks. Each was saved in a separate in-memory Room session, split faithfully into the four review fields and left pending review. The test checks the data path. Read its exact count separately. Rendering can vary by host. This repeated synthetic plate cannot establish field accuracy or performance on an Android device.

For a real session, open model management after stopping processing. The most recent Platrix engine reports median and p95 for up to 1024 successful calls per stage in memory. Detector and reader windows count model calls. Prediction includes resizing, detection, cropping, reading and decoding per predict call. Blank probes are excluded. This does not measure camera-to-card latency. See the [S21 checklist](S21_ACCEPTANCE_FA.md).
