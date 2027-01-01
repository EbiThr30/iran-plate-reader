"""Optional host benchmark for the exact query and its former DISTINCT aggregate.

Usage: python tools/benchmark_dashboard_query.py
This is not an Android device benchmark or a CI timing gate.
"""
import sqlite3
import statistics
import time
from test_dashboard_query import dashboard_query, synthetic_db


def main():
    n = 100_000
    query = dashboard_query()
    former = query.replace("(SELECT COUNT(*) FROM (SELECT DISTINCT track_id FROM plate_entries)) AS tracks", "COUNT(DISTINCT e.track_id) AS tracks")
    assert former != query
    with synthetic_db() as db:
        db.execute("INSERT INTO projects(id,name,created_at_seconds,created_at_nanos,source_kind,timebase_numerator,timebase_denominator) VALUES('p','synthetic',1,0,'VIDEO_FILE',1,1000000)")
        db.execute("INSERT INTO batches(id,name,project_id,created_at_seconds,created_at_nanos) VALUES('b','synthetic','p',1,0)")
        ids = [f"{i * 982451653 % 1000000007:010d}" for i in range(n)]
        db.executemany("INSERT INTO vehicle_tracks VALUES(?,'p',0,1,1,1000000,1)", [(x,) for x in ids])
        db.executemany("INSERT INTO plate_observations VALUES(?,?,0,1,1000000,'SYNTHETIC',NULL,0.5,'needs_review')", [(f"o{x}", x) for x in ids])
        db.executemany("INSERT INTO vehicle_results(id,track_id,selected_observation_id,plate_text,status) VALUES(?,?,?,?,'needs_review')", [(f"r{x}", x, f"o{x}", None if i % 4 == 0 else "SYNTHETIC") for i, x in enumerate(ids)])
        db.executemany("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES(?,'b',?,?,?)", [(f"e{x}", x, f"r{x}", ("needs_review", "human_confirmed", "rejected")[i % 3]) for i, x in enumerate(ids)])
        db.commit()
        print(f"Host SQLite {sqlite3.sqlite_version}, synthetic records: {n}")
        expected = (100_000, 33_334, 33_333, 33_333, 75_000, 25_000, 100_000, 100_000)
        measurements = {"former": [], "current": []}
        queries = {"former": former, "current": query}
        for name, sql in queries.items():
            plan = [r[3] for r in db.execute("EXPLAIN QUERY PLAN " + sql)]
            counts = db.execute(sql).fetchone()
            assert counts == expected
            print(f"{name} plan: {plan}; counts: {counts}")
        for i in range(12):
            order = ("former", "current") if i % 2 == 0 else ("current", "former")
            for name in order:
                start = time.perf_counter()
                assert db.execute(queries[name]).fetchone() == expected
                measurements[name].append((time.perf_counter() - start) * 1000)
        for name, samples in measurements.items():
            print(f"{name} host median: {statistics.median(samples):.2f} ms (12 alternating runs)")


if __name__ == "__main__":
    main()
