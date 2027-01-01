# Local Pelak Test with two pinned models

The public checkout, CI and PR artifacts contain no weights. The owner's local Android app prefers the bundled pair. If neither is present or verification fails, the existing single-stage owner installation remains available. Importing a legacy file does not replace a working internal pair. Never publish an APK containing these weights. The project license is unchanged. See NOTICE for the detector's AGPL metadata and the upstream card's MIT declaration.

Use a separate private checkout for the build. On the build host only, place the following exact files from [Dibachain/Platrix](https://huggingface.co/Dibachain/Platrix/tree/7684c9c53e82d6a4a97e96798b8262d9b713ab37) under `app/src/main/assets/models/`. No phone-side download is needed.

| Asset | Bytes | SHA-256 |
|---|---:|---|
| plate_yolo_fallback.onnx | 12265080 | a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af |
| ocr_crnn.onnx | 10452525 | 45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e |

Run `./gradlew --no-build-cache --no-configuration-cache --no-scan :app:assemblePelakTest` for the sibling ID. Only use the existing signing identity for updates. Do not uninstall or clear data to resolve an incompatible signature. The private build supports the debug ID via the single task `:app:assembleDebug` too. Keep testing, lint, release and public builds in a separate clean checkout.

## Evidence and limits

On a CPU host, run `python tools/platrix_synthetic.py /tmp/models` with NumPy, Pillow, DejaVu Sans, ONNX Runtime and the two assets plus plate_yolo.onnx (SHA-256 a54e475c402e6036bb5c70f1a6ff75179e76098a5c8039bb5d148c0b6421f5c6). The latter is comparison-only and is incompatible with the manual single-stage picker. Threshold 0.35 produced 8 versus 5 nonempty frames out of 8 generated scenes, and neither detector fired on the negative control. Length eight occurred 6 versus 4 times. No exact-match accuracy was established. The second detector was selected despite its upstream filename. Only one usable full-plate reader was compared with these crops.

Both real graphs passed the pinned direct-buffer blank probe with ONNX Runtime 1.22.0 on a host JVM. Android execution, RAM, lighting, camera control, lifecycle recovery and field accuracy require separate validation. CPU inference uses two intra-op threads. Camera exposure requests 2 ms and ISO 400 bounded to advertised capabilities on supported devices. Fixed exposure may underexpose dark scenes.

The existing manual review policy applies. Voting uses up to ten quality-ranked samples from the most recent fifteen eligible readings in one unique association, with five required. Only aligned eight-slot observations count. Corroboration can update the score of an observed valid candidate, never invent or confirm a plate. The in-memory vote window restarts when the active group is reconstructed. The detector keeps at most 32 boxes after suppression per frame.
