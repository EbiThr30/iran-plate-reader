# Labeling guide

## Privacy and authorization

Use only footage with documented permission and terms compatible with the
intended collection, annotation, training and evaluation. Record a non-secret
source identifier, license reference and permission-document reference. A
custodian must independently verify these; the validator cannot do so. Store
the records and all data securely outside Git, apply approved retention rules,
and exclude faces or other personal information unless explicitly authorized.

## Manifest

Each row describes one labeled frame. The exact ordered header is in
`dataset_manifest.csv`; use UTF-8. Required fields:

- `recording_id`: stable pseudonymous identifier shared by all clips from the
  same original recording; all such clips stay in the same split.
- `video_id`: stable pseudonymous identifier for the source video or clip.
- `video_path`, `image_path`, `annotation_path`: relative file paths under the
  dataset root. Absolute paths, missing files and paths escaping the root fail.
- `video_sha256`: lowercase SHA-256 of the entire source video. The validator
  recalculates it and requires one identifier per exact video hash.
- `frame_id`: identifier unique within the video. Preserve the source timestamp
  separately in the annotation or manifest extension after agreeing its schema;
  do not infer wall-clock time from presentation timestamps.
- `source`, `license`, `permission`: non-secret references to provenance,
  licensing terms and authorization records. `permission_status` must be
  `approved`; this is an assertion requiring independent human verification.
- Conditions use these controlled values:
  - `lighting`: `day`, `night`, `dusk`, `unknown`
  - `weather`: `clear`, `rain`, `fog`, `snow`, `unknown`
  - `distance`: `near`, `medium`, `far`, `unknown`
  - `angle`: `front`, `rear`, `side`, `oblique`, `unknown`
  - `plate_type`: `passenger`, `motorcycle`, `other`, `none`, `unknown`
  - `blur`: `none`, `mild`, `severe`, `unknown`
- `split`: blank for all rows before splitting; afterward `train`, `val` or
  `test`, consistently for every frame of a video.

Use `unknown` when a condition cannot be established; do not guess. Define
near/medium/far operational thresholds for a particular collection before
labeling and record them in the data collection notes outside the repository.
`plate_type` is a frame-level summary; use `other` for mixed types and record
each plate's actual type in its annotation.

## Annotation JSON

UTF-8 JSON has an `objects` array. Use an empty array for a reviewed negative
frame. Each object has `type` (`vehicle` or `plate`) and `bbox` as
`[x, y, width, height]`, normalized to 0–1 against the displayed image.
Coordinates must remain inside the image. Boxes should enclose visible extents;
keep separate boxes and stable video-local track IDs for separate vehicles.

Plate objects also require `transcription_status` (`readable`, `partial` or
`unreadable`) and `text`. Use an empty `text` for unreadable plates; preserve only
characters actually visible for partial plates. Never infer missing characters.
Record plate type, vehicle association, occlusion and track ID as annotation
fields when known; those supplementary fields require human review and are not
yet schema-validated by the tool. A minimal negative annotation is:

```json
{"objects": []}
```

Separate source videos and related clips by recording before assigning train,
validation and test. Exact hash checks do not prove absence of leakage between
re-encodes or related recordings. Retain original labels and review corrections
with an audit trail; never place real plate text in logs, examples, or Git.
