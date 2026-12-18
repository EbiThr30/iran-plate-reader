# Data schema

Status: stub. Entities (projects, frames, tracks, observations, results, export jobs) are defined in P9; the export schema is agreed in P10.

Constraints already fixed by the spec:
- Store raw OCR output plus edit audit trail; never overwrite the original reading.
- Timestamps are source-video PTS, exported as ISO-8601 with milliseconds.
- Derived files (crops, thumbnails) are deleted with the project; retention period and encryption are decided in ADRs (P0 step 0.4).
