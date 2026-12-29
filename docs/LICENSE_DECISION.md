# Model/data license decision — PENDING

No model weights are in the default APK or Git. V1 must remain offline.
Do not enable model acquisition, inference or redistribution based on a
published repository tag alone.

Existing candidate: Iranian plate/glyph ONNX; publisher metadata reports MIT
and SHA-256 `548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd`.
See [candidate audit](MODEL_CANDIDATES_AND_ACCEPTANCE.md) and
[existing gate](MODEL_GATE_DECISION.md). Upstream training/dataset/weight
rights are not established. The publisher card is not a legal determination.
Other candidate detector/runtime files are not drop-in substitutes.

Owner decisions/evidence required (no claim yet):
1. Exact weight artifact, immutable version, SHA and rights notice covering
   the intended Android use and redistribution.
2. Upstream checkpoint, training data and evaluation data origin,
   permissions and privacy/consent provenance for the proposed use.
3. Independent authorized validation set and intended product scope;
   do not include public street identifiers or unapproved data.
4. Approval of a compatible debug-only controlled validation plan;
   production/release inference stays blocked until separately validated.
