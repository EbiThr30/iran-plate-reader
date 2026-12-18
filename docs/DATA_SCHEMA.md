# Data schema

Status: foundation contracts are implemented; production processing, review,
evidence persistence and export writers are not yet integrated.

## Domain identifiers and source time

Project, track, observation, result and export-job identifiers are UUID-backed
typed IDs. Video/camera timestamps preserve source presentation ticks and a
timebase expressed as seconds-per-tick numerator/denominator. They are not frame
indices and are not converted to wall-clock time unless the source supplies a
wall-clock start. Relative export values use ISO-8601 durations; anchored
timestamps use ISO-8601 instants, formatted to milliseconds. Exact ticks and
timebase remain available in the domain.

Project creation and review times are `Instant` values stored as epoch seconds
plus nanoseconds. Source metadata contains string fields and an optional
wall-clock start. Source locators are opaque strings (for example, SAF content
URIs), not filesystem paths; they must not be logged. URI permission retention
and end-to-end SAF persistence are not yet wired to this database.

## Room database

Room database version 2 defines five tables:

| Table | Contents and relations |
|---|---|
| `projects` | UUID, name, creation instant, source kind/locator, source timebase, encoded metadata fields, optional source wall-clock start. |
| `vehicle_tracks` | UUID, project ID, first/last source ticks with timebase, observation count. Project deletion cascades. |
| `plate_observations` | UUID, track ID, source timestamp/timebase, raw OCR text, optional normalized OCR text, confidence and recognition status. Track deletion cascades. Indexed by track and timestamp. |
| `vehicle_results` | UUID, track ID, optional selected observation, original/normalized/current plate text, confidence, review status and optional review instant. Track deletion cascades; deleting the selected observation sets its reference to null. |
| `export_jobs` | UUID, project ID, format/status, creation instant and optional destination URI. Project deletion cascades. |

Recognition status wire values are `auto_confirmed`, `needs_review`,
`human_confirmed` and `rejected`. Domain constructors validate confidence as
finite and within 0..1; the current SQLite schema does not add a database
`CHECK` constraint for confidence or status.

Source metadata fields are encoded deterministically as sorted newline-separated
key/value entries, each encoded with URL-safe Base64 without padding. An empty
string represents no fields. The Room `source_metadata_fields` column defaults
to empty for migrated rows; source wall-clock columns default to null.

The checked-in Room schema snapshots are
[`v1`](../core/database/schemas/com.example.iranplatereader.core.database.PlateReaderDatabase/1.json)
and
[`v2`](../core/database/schemas/com.example.iranplatereader.core.database.PlateReaderDatabase/2.json).
`MIGRATION_1_2` adds the three project metadata columns. A
`MigrationTestHelper` tests check project metadata defaults, linked record
preservation and foreign-key deletion behavior; they compile but still need
execution on an emulator/device.

DAOs provide basic insert/upsert, lookup, ordered project/track queries and
delete operations. These are storage foundations, not repositories or a
complete application data flow.

The mappers reject incomplete optional instant pairs and nanoseconds outside
`0..999999999`, rather than silently dropping or normalizing corrupted values.

## Export contract

CSV/XLSX headers are fixed, in order:

`project_id`, `vehicle_record_id`, `track_id`, `plate_text`, `plate_text_raw`,
`confidence`, `review_status`, `first_seen_timestamp`, `best_frame_timestamp`,
`last_seen_timestamp`, `observation_count`, `vehicle_class`,
`best_vehicle_image`, `best_plate_crop`, `source_video_name`.

CSV output begins with the UTF-8 BOM bytes `EF BB BF`, uses UTF-8 and RFC 4180
field quoting, and keeps source timestamps as elapsed ISO durations unless a
source wall-clock anchor is available. The dependency-free core exporters write
CSV and a minimal XLSX workbook. Evidence adapters resolve opaque image IDs and
copy only selected images to generated relative names; receipts report per-image
failures while still allowing the tabular export to complete. Empty exports
contain the fixed header row. Android destination/source adapters, ZIP output,
and application integration remain unimplemented.

## Known gaps

- ADR-0003 remains proposed and P4 has no GO decision. Production persistence
  and review integration must not be enabled until the documented gates and
  review-workflow acceptance criteria are resolved.
- Foreign keys link tracks to projects, observations to tracks, and results
  to tracks and optionally observations. They do not ensure that a result's
  selected observation belongs to the same track, or that timestamp timebases
  agree with the source. DAOs expose upserts and deletes that do not preserve
  immutable OCR/evidence history by themselves.
- There is no append-only review-edit audit table. Raw OCR is represented in
  observations and the result holds an original reading, but edit history is
  not yet persisted.
- Officer decisions, violation codes, batch assignments and their audit records
  have no persisted model or transactional repository operations.
- Best vehicle/plate evidence IDs, best-frame timestamps and vehicle class are
  present in the export contract but are not stored in the Room entities.
- There are no frame/evidence records or derived-file ownership/deletion
  mechanism. Database cascades alone cannot remove image files.
- There is no persisted processing checkpoint or recovery repository for
  interrupted processing, and no transaction coordinating multi-row updates.
- SAF URI permission management, repository/use-case integration, migrations
  beyond 1→2, and full export implementation remain future work.
- No detector/OCR output is currently being written to this database.
