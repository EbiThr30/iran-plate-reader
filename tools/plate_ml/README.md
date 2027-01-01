# Private Platrix diagnostics and CRNN training

The field baseline and GTX 1070 run require approved, labeled video, frozen splits and local rights evidence. Neither action runs in CI. Keep manifests, fonts, model binaries, receipts, plate text and evidence outside Git. Keep every app card under manual review.

## Setup

Use an isolated Python 3.11 or 3.12 environment on the owner's machine. The following PowerShell commands start in the repository root. Check Pascal support and the driver on the intended GPU before scheduling a run. The CPU smoke uses the CPU wheel of torch 2.5.1 and never needs private data or a pretrained model.

```powershell
python -m pip install torch==2.5.1 --index-url https://download.pytorch.org/whl/cu118
python -m pip install -r tools/plate_ml/requirements.txt
python -m unittest discover -s tools/plate_ml -v
python tools/plate_ml/smoke.py C:\pelak-data\font.ttf
```

The smoke generates four temporary synthetic samples, checks a CPU optimizer update and compares PyTorch with ONNX Runtime on blank and ramp inputs. It deletes the temporary export. The development smoke used the system [DejaVu Sans](https://dejavu-fonts.github.io/) under Bitstream Vera terms with public-domain DejaVu changes. No font is distributed here.

## Private evidence

Use the [collection tools](../../data-collection/) to freeze the partitions. The data custodian must retain the original freeze SHA-256 separately. Put the following files under `C:\pelak-data\rights\`, one JSON object per role. Use role name plus `.json` for the file name.

| Role | input_sha256 | Required scope |
|---|---|---|
| evaluation | freeze lock pin | evaluation of all test inputs |
| plate_yolo_fallback.onnx-evaluation | detector pin | use of the detector for evaluation |
| ocr_crnn.onnx-evaluation | reader pin | use of the reader for evaluation |
| training | freeze lock pin | all train and validation inputs |
| font | digest of `C:\pelak-data\font.ttf` | rendering training examples |

Required keys are `role`, `input_sha256`, `approved` (boolean true), `source`, `license`, `reviewer`, `evidence` (local relative file under the data root) and `evidence_sha256`. Keep the actual grants, dates and restrictions in the evidence files, including use of generated images and model derivatives. The loader verifies matching digests and approval declarations. A human must establish the legal authority of each grant. See [NOTICE](../../NOTICE) for unresolved dataset and redistribution rights and the upstream MIT card versus AGPL detector metadata.

## Evaluate before training

The custodian alone runs the baseline, using the original pinned ONNX files in a private folder. Pin the printed receipt hash separately. Protect test files and metrics with filesystem permissions. Only provide the trainer the lock, unchanged receipt and hash, train and validation partitions and associated authorized inputs. Never tune, select checkpoints or change thresholds using test outcomes.

```powershell
$root = "C:\pelak-data"
$pin = Read-Host "Custodian freeze SHA-256"
python tools/plate_ml/pelak_ml.py $root $pin baseline C:\private\models
$training = "C:\pelak-training"
python data-collection/pelak_data.py --root $root export-training --pin $pin --output $training
if ($LASTEXITCODE -ne 0) { throw "Training export failed" }
Copy-Item "$root\baseline.json" $training
# Supply the approved font, training and font grants, and their evidence in the export.
# On the isolated training machine, use the same freeze pin and the export path.
$receipt = Read-Host "Custodian baseline SHA-256"
python tools/plate_ml/pelak_ml.py $training $pin train $receipt --epochs 30 --seed 4201
```

The baseline writes the full `custodian-diagnostics.json` once and binds its SHA-256 into the separate `baseline.json` receipt. Keep the diagnostics file with the custodian. The receipt contains group coverage and provenance pins without results. The trainer rejects roots containing the test manifest or custodian diagnostics. The hash printed for training is the receipt hash. Day and night are disjoint, moving overlaps both. All labeled frames count. Detector hits require IoU at least 0.50 after the app's 0.35 score / 0.45 suppression thresholds. A missed passage has no matching detection in any annotated frame. A missed vehicle has no such detection across all its passages within that condition. Compare reader exact-match rates on ground-truth crops and on highest-confidence matched detection crops. Host Pillow resampling can differ from Android Canvas. These are stage diagnostics, separate from the passage-level Android score. Do not fine-tune the detector without evidence from independent validation that it limits performance.

## Training and export

Training uses the first CUDA device, requires GTX 1070 capability 6.1 and initializes a new convolutional bidirectional LSTM. Every epoch pairs each readable real training crop with a generated Persian plate in visual slot order. Affine jitter, brightness, blur and noise are confined to training. Validation uses all validation crops without augmentation. Choose the first best validation exact count. Unsupported training glyphs stop the run rather than changing the alphabet. The candidate uses fixed float32 grayscale input [1,1,32,128] scaled by 255, logits [1,31,33], blank index 32, opset 17 and the original class order. Export requires ONNX validation and numerical parity at batch one. CUDA runs may vary despite recorded seeds.

`reader-run/training.json` records split and receipt pins, grants, code and font hashes, epochs, versions, device and export digest. Preserve it together with the freeze lock and per-frame evidence. `reader-run/candidate.onnx` remains private and unapproved. No code path installs it, changes production pins or bypasses manual review.
