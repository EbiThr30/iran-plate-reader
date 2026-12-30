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

## Current blocked behavior and public metadata check

The PENDING decision is enforced before manual picker installation, model-open,
and direct native Engine initialization; optional Gradle staging also rejects
model properties while PENDING. A local or bundled file is not an
approval record. No settings toggle, dispatch input, or self-attested notice
can enable in-app inference in this candidate. Preview and synthetic tests
remain available. Separately reviewed source/CI changes are required after
rights and validation scope are established.

Publisher [file metadata](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/blob/main/iran_lpr_yolov8_640.onnx),
[config](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/blob/main/config.json)
and [class metadata](https://huggingface.co/shahriarhd/iranian-car-plate-recognition-yolov8/blob/main/classes.json)
show 12.3 MB, the exact pinned digest, 41 classes, and the declared 640-input /
45-by-8400 output interface. The six additional class categories outside the
existing decoder's mapping remain unsupported; shape agreement is not a
verified recognition result. No ONNX bytes were opened to confirm embedded
metadata, dtype, device behavior or accuracy. The publisher MIT tag does not
establish upstream rights; consult the applicable [Ultralytics terms](https://www.ultralytics.com/license)
and actual checkpoint/data permissions. Real-device accuracy, latency and RAM:
NOT MEASURED.

## Review record (unfilled; PENDING)

| Required field | Evidence / decision |
|---|---|
| Exact candidate identifier, immutable revision and artifact source URL | PENDING |
| Artifact byte SHA-256 (independently verified under authorized scope) | NOT MEASURED |
| Code license and separate weight license; notices and restrictions | PENDING |
| Commercial use, modification, redistribution permitted? (yes/no/unknown; evidence for each) | UNKNOWN |
| Training and evaluation data origin, documented permission and privacy/consent provenance | PENDING |
| Authorized controlled validation scope, independent reviewer and acceptance criteria | PENDING |
| Decision date, responsible reviewer name/signature and supporting evidence links | PENDING |

### How to fill

Record the applicable license notices and source evidence for each field. Leave
unknowns explicitly PENDING; do not infer weight or dataset rights from a code
or model-card license. The separate [metadata scan](LICENSE_SCAN.md) is a source
of publisher declarations, not a rights clearance. A signature is a record of
the review, not a substitute for documented evidence, independent validation or
an approved scope. This form does not authorize acquisition, inference or a
release; the existing technical gate remains unchanged.
