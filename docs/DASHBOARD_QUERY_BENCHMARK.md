# Dashboard count query: bounded host evidence

The existing dashboard performs one read-only aggregate Room statement (total, review states, recognized/unreadable, observation count, distinct represented tracks), on IO; it separately evaluates duplicate-link counts only outside active decoding. The Home history snapshot is read once on explicit request, return to foreground, navigation remount or decode-state change; it is **not** scanned periodically during decoding. Live current-video frame and review-group counts are rendered directly from the existing decode state, separate from the last global snapshot. A Compose regression advances four former three-second intervals while updating live counters and asserts no additional history reads, then verifies explicit refresh, decode-state transition and foreground-return reads. The aggregate query does not load image blobs, record objects, or file contents. The duplicate-link query still materializes record IDs/plate strings and is not included in this benchmark.

The former `COUNT(DISTINCT e.track_id)` aggregate created a temporary B-tree. Compute distinct track IDs in an uncorrelated subquery instead: SQLite can scan the existing covering `index_plate_entries_track_id` index, with no migration or change to count semantics. A track in more than one batch still counts once because `track_id` is non-null and the result join is against its unique primary key.

Host verification (SQLite 3.55.0, in-memory committed Room v8 schema, 100,000 synthetic records, 12 alternating timed reads after a warm-up):

| Query | Median | Plan |
|---|---:|---|
| Former aggregate | 98.74 ms | temporary B-tree for distinct count |
| Covering-index subquery | 59.44 ms | covering index scan, no temporary B-tree |

Both returned the exact same eight counts: `(100000, 33334, 33333, 33333, 75000, 25000, 100000, 100000)`.

Reproduce the benchmark: `python tools/benchmark_dashboard_query.py`. CI regression: `python -m unittest discover -s tools -p 'test_dashboard_query.py' -v`. It validates empty, seeded 12,100-entry history with repeated tracks, manual overrides, repeated read-only refresh, and covering-index plan. Host performance is indicative only; actual device refresh latency, allocation, thermal and memory use have not been measured. No CI wall-clock threshold is asserted.
