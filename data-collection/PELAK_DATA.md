# Private vehicle-disjoint dataset

Run as the data custodian with Python 3.10+ and FFmpeg on PATH. Only trusted, local, permissioned clips are supported. Keep the entire data directory on private storage outside any Git checkout, cloud sync and public CI. Restrict its Windows ACL before copying data. This workflow records rights assertions and hashes. An authorized human must independently confirm permissions for each intended use, retention and sharing, including training and evaluation. No dataset or rights grant ships here.

## Collect and annotate

Predefine the protocol and split policy before any inference. Use one trimmed video per vehicle passage. The target must have a valid visible box in each sampled frame. Preserve the full original capture separately for independent accounting of missed passages. Do not select successful detections or discard difficult passages. If a target is never visible or its identity cannot be adjudicated, record the gap separately and block any claim of complete field coverage. Use one opaque recording ID for all clips or variants originating in the same capture. Reuse an opaque vehicle ID for the same vehicle across every clip. Use lower-case alphanumeric IDs, hyphens or underscores. Do not derive IDs from plate strings.

Run from the repository root in PowerShell. Substitute actual approved rights references and video paths, all below the private root. Set moving to 1 for the predefined moving cohort around 30 km/h and document speed and camera setup in the private source register. Lighting must be day or night. Keep plain files for the grant and the video.

```powershell
$root = 'C:\pelak-data'
py -3 data-collection/pelak_data.py --root $root extract --passage-id p01 --recording-id r01 --video clips/p01.mp4 --permission grants/g01.pdf --approved --source $provider --license $grantId --lighting day --moving 1 --fps 10
```

FFmpeg writes RGB PNGs into `passages/p01`. The output cadence is 1–10 Hz and may repeat or drop frames. `time_ms` is the nominal sampled time, not sensor timing. The tool hashes the video, permission record and extracted files. Annotate `labels.csv` in UTF-8 preserving frame IDs, leading zeros and the header. Each row describes the single target. Enter its vehicle ID, full adjudicated plate in physical order (two digits, Persian letter, three digits and two region digits), normalized left, top, width and height in [0,1] with positive area, readability 0 or 1, and two distinct opaque reviewer IDs. For unreadable frames use the adjudicated full passage identity and mark readability 0. Keep the two independent annotations and adjudication evidence privately. Never infer ground truth from predictions.

## Freeze once

Before inference, check planned group sizes and collect additional permissioned passages if necessary. The preflight uses the same validation, deduplication and grouping as the freeze and writes nothing. Ensure the test set includes independent day, night and moving samples in sufficient numbers for the acceptance protocol. Never change IDs to engineer a preferred assignment.

```powershell
py -3 data-collection/pelak_data.py --root $root preflight
```

```powershell
py -3 data-collection/pelak_data.py --root $root freeze
# Store the printed SHA-256 independently in the custodian's read-only record.
py -3 data-collection/pelak_data.py --root $root verify --pin $custodianPin
```

The freeze collapses identical PNG bytes within one passage, rejects exact duplicates across passages, and rejects inconsistent labels or vehicle identities. It cannot infer near-duplicate vehicles or identify re-encoded recordings. Audit the source register for those before freezing. Transitive groups connected by vehicle or recording stay together. The deterministic hash ordering assigns the first floor(20%) of groups (minimum one) to test and the next equal block to validation. Remaining groups go to train. At least three groups are mandatory. Group counts can differ from passage proportions. The test fraction must be planned large enough for the independent holdout.

The `frozen` directory contains train, val and test JSONL and `lock.json` with aggregate coverage and hashes. Day and night partition the passages. Moving overlaps them. Inspect coverage before evaluating. Missing groups block the corresponding results. Never reshuffle or select a split using predictions. Preserve the original lock, source and frozen data for audit. Use a new versioned root for a future collection.

The tool refuses to overwrite a freeze. Custodians must enforce read-only access independently. Keep the test manifest, images, source clips and labels inaccessible to training users. Give them only train/val files and their referenced inputs, lock and independent pin, plus the required baseline receipt. The loader only opens the requested partition and verifies its content and referenced inputs. Run full verify as custodian. Reserve test access for the independent baseline and final fixed-model evaluation. No training, tuning, threshold changes or model selection on the holdout.

## Prepare a separate training copy

After the custodian verifies the complete freeze, select a new sibling directory beneath a private ACL-restricted parent. Check that the clips and grant documents themselves contain no unrelated holdout data and can be shared with trainers. Run as the custodian.

```powershell
py -3 data-collection/pelak_data.py --root $root export-training --pin $custodianPin --output 'C:\pelak-training'
```

This copies the lock (including aggregate test counts and digest), train and validation manifests, and only the individual images, videos and grant files they reference. It rechecks both destination partitions against the independent pin before publishing. No test manifest, annotation folders or other directory trees are copied wholesale. Keep the original root inaccessible to trainers. Supply the pin separately and add the approved font, training permissions and baseline receipt according to [the model guide](../tools/plate_ml/README.md). Run full three-way verification only on the custodian's original root.
