# Model card

Status: stub. Filled in P4 (evaluation) with detector, OCR and end-to-end results broken down by condition. Candidate-repo README claims are never used as product accuracy.

## Track D evaluation status — 2026-12-19

**BLOCKED: no permissioned real evaluation sample exists.** No model has been
selected, loaded, converted, benchmarked, or approved for release. No detector,
OCR, end-to-end accuracy, latency, or condition breakdown is available.
Synthetic fixture output is a harness smoke test, not model performance.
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
