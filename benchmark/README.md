# Offline evaluation of predictions

This standard-library-only Python 3 harness evaluates **precomputed** predictions;
it does not load images, run inference, benchmark a model, download anything, or
collect data. `fixtures/synthetic.json` contains invented geometry and text only:
it is a metric smoke test, **not an evaluation sample or product result**.

From the repository root, offline:

```powershell
python benchmark\scripts\evaluate.py benchmark\fixtures\synthetic.json
python -m unittest discover -s benchmark\tests -v
```

For a properly permissioned held-out set, run the same first command with its
local JSON path. Output is JSON on stdout; invalid input exits 2 with an error on
stderr. `--iou 0.5` and `--score 0.0` set global thresholds. Record the JSON
output, input SHA-256, command, evaluator revision, dataset and model revisions,
device/OS/runtime and inference settings with each run. Do not commit private
images, identifying labels, or predictions. The input hash fingerprints sensitive
content; treat it and reports according to the data policy.

## Input contract (schema version 1)

One UTF-8 JSON object: `{"schema_version": 1, "samples": [...]}`. At least one
sample is required. Each sample has a unique nonempty string `id`, finite
nonnegative `latency_ms`, and explicit `ground_truth` and `predictions` arrays
(use `[]` for none, never omit a failed inference). Each object has `class`
`"vehicle"` or `"plate"` and `bbox: [x_min, y_min, x_max, y_max]`: finite
pixel coordinates in the same original image space, nonnegative origin, positive
area, continuous xyxy with exclusive right/bottom edges; coordinates must be
within the image, checked upstream because image dimensions are not supplied.
Plate ground truth also needs a nonempty `text`; plate predictions need `text`
(empty string means OCR failed). Every prediction has finite `score` in [0,1].
Vehicle subtype is intentionally not evaluated. See the synthetic fixture.

Each sample must represent one independently annotated frame/image, including
negative frames, with all in-scope visible instances annotated. Do not silently
drop failed inference frames: emit empty predictions and measured latency.
Construct splits by capture session/vehicle, not adjacent frames, and record
consent, provenance, partitioning and conditions separately. Measure
`latency_ms` for the *same complete pipeline scope* on every sample using a
monotonic clock, including preprocessing, inference, postprocessing, and device
synchronization; exclude file I/O and warm-up. Declare device, batch size,
warm-up, scope, failures and sample count. This harness summarizes supplied measurements; it does not measure clock
timing, throughput, tracking, or memory itself. Optionally add a top-level
`memory` object containing a non-negative integer `peak_bytes` and nonempty
`metric`, `measurement_method`, and `scope` strings describing an externally
measured device peak. The values are copied to the report without assuming RSS
and PSS are interchangeable or pretending they were measured by this harness.
If absent, the report makes no memory claim.

## Protocol and metric definitions

Per frame and class, discard scores below the threshold (equal is included).
Process remaining predictions by descending score, stable on input order;
greedily match each to the still-unmatched ground-truth box with highest IoU
at least the threshold (equal included); ground-truth input order breaks IoU
ties. IoU is intersection area / union area. Matching is one-to-one, not
globally optimal. TP = matches, FP = remaining predictions, FN = remaining
truth. Aggregate counts across frames separately for vehicle and plate:
precision = TP/(TP+FP), recall = TP/(TP+FN). Zero denominators yield JSON
`null`; this is not mAP. Class choice is not inferred from OCR.

For every ground-truth plate, compare its text with its matched plate
prediction, or the empty string if missed. Normalize both using Unicode NFKC,
map Arabic-Indic and Persian digits to ASCII, Arabic ي/ك to Persian ی/ک, then
strip leading/trailing whitespace. Other characters, internal spaces,
punctuation and case remain significant. Character accuracy is
`1 - sum(Levenshtein edits) / sum(reference code points)`; insertions can make
it negative. Exact-plate accuracy is exact normalized matches divided by all
ground-truth plates. False-positive plate text is not in these OCR denominators
(it is counted in detection precision); unmatched truth contributes deletions.
Both are end-to-end over truth, not OCR-only conditional-on-detection metrics.
If there are no reference plates, both are `null`. Output includes raw counts.

Latency reports count, arithmetic mean and nearest-rank p50/p95
(`sorted[ceil(p*n)-1]`) in milliseconds; small samples are not statistically
meaningful. No confidence intervals or stratification are computed; evaluate
predefined condition subsets separately without changing the protocol and
include their counts.

## Passage-level acceptance (manual opaque outcomes only)

Run `python benchmark/scripts/evaluate_passages.py benchmark/fixtures/synthetic-passages.json`.
This separate evaluator accepts manual outcome booleans and opaque synthetic
passage IDs (`p1`, `p2`, etc.), never actual plate strings, images, URIs or
location. It does not infer a passage association or run recognition.
A success requires exactly one card associated with a passage and an independently
reviewed full-match boolean. Missing passages, extra cards, incorrect or uncertain
readings and unmatched cards are visible in the report. Grouping by abstract
conditions distinguishes the test cases. The fixture numbers are invented;
none is an observed recognition result. No target is considered satisfied
without independently permissioned device evaluation.

## G4 condition buckets (synthetic metric smoke test only)

```sh
python benchmark/scripts/evaluate_synthetic_frames.py benchmark/fixtures/synthetic-frames-conditions.json
python -m unittest discover -s benchmark/tests -v
```

This new fixture contains **invented opaque marker strings** (`MARKER_A` etc.),
invented boxes and invented timing inputs. Condition buckets (`clear`,
`motion_blur`, `low_light`, `steep_angle`) are labels in these fixtures, not
images or visual simulations. The script reuses the established one-to-one
box match and text edit-distance metrics. It reports recall, exact-marker
rate, character error rate (edits / reference characters including misses),
raw counts, and summary of supplied timing inputs for each condition. An
empty condition has zero sample count and null metrics, not 0% accuracy.
Timing figures are explicitly **invented input**, not measured latency.
The strict input schema rejects extra fields, arbitrary IDs/text, nonfixture
provenance and duplicate sample IDs; invalid input is not echoed in errors.
No model weights, media, app preprocessing, device timings or real recognition
results are loaded/produced by this smoke test.

Physical-device accuracy, actual app preprocessing, latency and RAM remain
**NOT MEASURED**. For device acceptance see [PHONE_TEST](../docs/PHONE_TEST.md).
Do not place real plates, images, identifiers or evaluation reports in Git.
Any authorized local-only material or results should be under ignored
`data/eval/`; do not commit that directory. A real model/app-owned preprocessing
evaluation remains blocked pending model license and independent controlled
validation approval.

### Strict synthetic arithmetic audit (R16)

The fixture CLI also reports Wilson 95% intervals and the strict integer
3% boundary for invented target-error counts, independently within each
condition. Exactly 3% is at/above the threshold; a zero denominator is
unmeasured, and insufficient fixture counts or interval breadth are flagged.
These arithmetic diagnostics **cannot pass field acceptance**. The report
always returns acceptance `BLOCKED`, even for zero synthetic errors, with
no model, real-media or actual-phone result claimed. The supplied package's
real-holdout attestation/hashing script was reviewed but not enabled here;
attestations and hashes cannot prove lawful rights, dataset independence,
or the correctness of independently reviewed outcomes.

Run `python -B benchmark/scripts/synthetic_aggregate_diagnostics.py` (no
arguments or input files). It uses only invented aggregate counts for four
separate denominator equations, with fixed day/night and six preset stratum
labels, no pooling or record attribution. Reports strict integer 3% threshold,
Wilson95, min300 target/min150 output/negative/duplicate; empty/insufficient
blocked, exactly 3% fail, always acceptance BLOCKED. Synthetic diagnostic
cannot establish real app accuracy or model suitability. Existing field
acceptance remains pending due licensing/device/independent data.

## Owner-local empirical day/night acceptance check

The separate `field_acceptance.py` evaluator accepts only the same opaque
manual passage outcome schema; use explicit `day` and `night` conditions,
never plate strings or images. Predeclare independent passages and labeling
rules before testing. Default minimum is 20 independent passages in *each*
condition; a higher predeclared minimum may be passed. Missing, duplicate,
wrong, unreadable/uncertain results all count as errors. A condition must have
strict single-exact error **less than 3%** (not equal, and not rounded).
Groups are never pooled. Unattributed cards prevent a pass. Other conditions
are not silently substituted for day or night. Keep input and output local.

```powershell
python benchmark/scripts/field_acceptance.py C:\Private\opaque-field-outcomes.json --minimum-per-condition 20
```

Exit 0 means the supplied opaque outcomes met these empirical rules, exit 1
means failure or insufficient observations, exit 2 invalid input. This
does NOT validate how outcomes were collected, whether passages are truly
independent, device performance, rights or generalization. A perfect small
sample is not proof of a population error rate below 3%. Synthetic test
outcomes are invented, not evidence from a phone. Do not commit real records.

## Frozen Android passage scoring

Follow [the custodian protocol](../data-collection/PELAK_DATA.md). Pre-register vehicle assignments, illumination, speed and the moving cohort before collecting predictions. The moving cohort overlaps day/night. Keep the test data inaccessible to training users. Measure the baseline once, select candidates only on validation, and reserve the independent final run for a fixed build. Never use these scores to tune models, sampling or thresholds.

For each frozen passage an independent reviewer matches **all** Android cards to it using source evidence. Record the original pre-edit proposals in physical order, using the same digit alphabet as the normalized labels. Do not copy corrected text into this file. Keep every plate under manual review. Save private JSON outside the checkout with exactly these fields:

* `lock_sha256` and `apk_sha256` are the custodian freeze digest and the digest from the tested APK receipt.
* `unmatched_cards` counts all cards that could not be attributed.
* `passages` has one object per frozen passage with `passage_id`, `cards` and `usable_frames`. Each card is its original full proposal or JSON null for unreadable. A miss is an empty array with zero usable frames. Use the [distinct frame protocol](../docs/MOVING_CAPTURE.md) for counts. Review the attribution and verify the APK receipt separately.

```powershell
py -3 benchmark/scripts/frozen_release.py C:\pelak-data $pin C:\pelak-data\outcomes.json
```

All passages enter the denominator once per applicable group. A single correct proposal counts as exact. Duplicates and incorrect or unreadable proposals count against exact accuracy. A passage is missed if no card is attributed. A vehicle is missed if all its passages in that group are missed. Require at least 95% exact passages, at most 5% missed passages and at most 5% missed distinct vehicles per group, without rounding. Unmatched cards prevent an overall pass. Exit codes 0, 1 and 2 mean observed targets met, failed and blocked respectively. An empty group is blocked. No automatic release follows. Verify coverage, sample size, consent, phone evidence and independent review. The previous strict error tool and its separate threshold remain unchanged.
