# Local export history preflight

The exporter's 64 MiB staging cap bounds the actual output file, but cannot by itself
bound a Room history snapshot or its compressed ZIP/XLSX representation. The local
export path still needs both typed history rows (for CSV sidecars) and the legacy JSON
history string (for existing tabular reports and Excel continuation cells). It therefore
rejects oversized history before fetching all the observation rows.

The snapshot-work budget is **33,554,432 units** (half the file stage limit). It charges
512 units per actual observation row plus 12 units per byte of its stored ID, raw
text, normalized text and status; 256 units per selected endpoint of each duplicate
decision; and 12 units per UTF-16 code unit of any compatibility-only compact decision
string. These are conservative work/serialization allowances for typed rows and escaped
history strings, not a measured JVM heap bound or a guarantee of available device RAM.
The row count and text-byte sum come from a small SQLite aggregate over each selected
track, using BLOB length to include embedded NULs, in the same Room transaction and
selection snapshot as the subsequent full history read. The separate duplicate-decision
store also applies the budget while scanning, before retaining selected events.

The limit is based on actual history, not an arbitrary number of selected records;
ordinary large selections can fit, while even one extremely long track can exceed it.
When exceeded, the app asks the operator to select fewer records, does not truncate
history or open/rewrite the selected destination, and does not delete any user file.
If one track alone exceeds the limit, a single local export of that track's entire
history is currently unsupported. The independent 64 MiB output-stage cap, evidence
validation, CSV escaping, Excel cell splitting and archive CRC verification still apply.

This preflight bounds the history materialization work without changing archive format,
selection scoping, history order, atomic snapshot semantics or staging guarantees. A
fully streamed snapshot would require redesign of Excel overflow-column projection and
the legacy JSON-in-report format; no device heap or latency measurements are claimed.
