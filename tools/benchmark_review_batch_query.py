"""Optional 100k-row host SQL comparison for the selected review batch load.

Usage: python tools/benchmark_review_batch_query.py
Only synthetic records and committed schema; not Android/Room round-trip timing.
"""
import sqlite3
import statistics
import time
from test_dashboard_query import review_batch_queries, seed_review_batch, synthetic_db


def main():
    n = 100_000
    with synthetic_db() as db:
        ids = seed_review_batch(db, n)
        db.commit()
        sql = review_batch_queries()["r"]
        entries = db.execute("SELECT track_id,vehicle_result_id FROM plate_entries WHERE batch_id='b'").fetchall()
        tracks = {row[0] for row in db.execute("SELECT id FROM vehicle_tracks WHERE project_id='p'")}
        expected = {f"r{x}" for x in ids}

        def former():
            results = set()
            for track, result in entries:
                if result is None:
                    continue
                row = db.execute("SELECT * FROM vehicle_results WHERE id=?", (result,)).fetchone()
                # Compare identical valid associations; the former UI did not itself
                # guard inconsistent links and may have shown an unrelated result.
                if row is not None and row[1] == track and track in tracks:
                    results.add(row[0])
            return results

        def current():
            return {row[0] for row in db.execute(sql, {"batchId": "b"})}

        measurements = {"former": [], "current": []}
        for i in range(6):
            order = (("former", former), ("current", current)) if i % 2 == 0 else (("current", current), ("former", former))
            for name, run in order:
                start = time.perf_counter()
                assert run() == expected
                measurements[name].append((time.perf_counter() - start) * 1000)
        print(f"Host SQLite {sqlite3.sqlite_version}: {n} selected valid records, 1000 unrelated, 3 inconsistent/missing entries")
        print(f"Former result SELECTs: {sum(result is not None for _, result in entries)}; current result SELECTs: 1")
        for name, samples in measurements.items():
            print(f"{name} host median: {statistics.median(samples):.2f} ms (6 alternating runs)")
        print("Current plan:", [r[3] for r in db.execute("EXPLAIN QUERY PLAN " + sql, {"batchId": "b"})])


if __name__ == "__main__":
    main()
