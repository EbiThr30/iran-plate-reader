# Model card

Status: owner-enabled candidate; real evaluation is NOT MEASURED. Filled in P4 (evaluation) with detector, OCR and end-to-end results broken down by condition. Candidate-repo README claims are never used as product accuracy.

## Track D evaluation status — 2026-12-31

**Owner risk acceptance is SIGNED for personal, non-commercial use on the owner's own devices. The model can run when a user-installed file matches the pinned SHA-256; no model is bundled in the APK.** A permissioned real evaluation sample still does not exist in this workspace, so real detector/OCR/end-to-end accuracy, latency and condition breakdowns are **NOT MEASURED**. No model has been loaded or benchmarked here. Synthetic fixture output is a harness smoke test, not model performance.
Candidate licensing and unresolved provenance are tracked in
[LICENSE_AUDIT.md](LICENSE_AUDIT.md).

The offline, dependency-light protocol, schema and deterministic tests are in
[`benchmark/README.md`](../benchmark/README.md). It reports per-class detection
precision/recall, end-to-end character/exact-plate accuracy and supplied
latency; its score and IoU thresholds and normalization must be fixed before
real evaluation. It does not evaluate tracking or measure inference itself.

Before any real run: obtain documented capture/label permissions and privacy
basis, form a held-out split by capture session or vehicle, and document
population, annotation policy, sampling, provenance, independent test set,
consent/retention, failure cases and leakage checks. Review every selected
code, weight, training-data and runtime license. Record model/weight hashes and
versions, preprocessing, thresholds, hardware, runtime, warm-up, latency scope,
sample counts and test command. Report results and counts by day/night,
lighting/glare, distance/plate size, angle, occlusion, motion, weather, camera,
vehicle and plate type where enough permissioned samples exist; state gaps and
uncertainty. Any future results must be measured, not copied from upstream.
