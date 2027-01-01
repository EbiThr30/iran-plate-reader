"""Exercise the production dashboard and selected review batch SQL against the committed Room schema.

No Android runtime, user history, screenshots, or random real plate strings are required.
The query-plan assertion protects the covering-index optimization rather than pinning a
wall-clock threshold that would be unreliable across CI hardware.
"""
import json
from pathlib import Path
import re
import sqlite3
import unittest

ROOT = Path(__file__).resolve().parents[1]
DAO = ROOT / "core/database/src/main/kotlin/com/example/iranplatereader/core/database/Daos.kt"
SCHEMA = ROOT / "core/database/schemas/com.example.iranplatereader.core.database.PlateReaderDatabase/8.json"


def dashboard_query():
    text = DAO.read_text(encoding="utf-8")
    match = re.search(r'@Query\("""\s*(SELECT COUNT\(\*\) AS total,.*?)"""\)\s*suspend fun dashboardCounts', text, re.S)
    if match is None:
        raise AssertionError("Production dashboard SQL not found")
    return match.group(1).strip()


def synthetic_db():
    db = sqlite3.connect(":memory:")
    db.execute("PRAGMA foreign_keys=ON")
    schema = json.loads(SCHEMA.read_text(encoding="utf-8"))["database"]
    for entity in schema["entities"]:
        table = entity["tableName"]
        db.execute(entity["createSql"].replace("${TABLE_NAME}", table))
        for index in entity.get("indices", []):
            db.execute(index["createSql"].replace("${TABLE_NAME}", table))
    return db


class DashboardQueryTest(unittest.TestCase):
    def test_empty_snapshot_and_index_based_distinct_tracks(self):
        with synthetic_db() as db:
            query = dashboard_query()
            self.assertEqual((0, 0, 0, 0, 0, 0, 0, 0), db.execute(query).fetchone())
            details = [row[3] for row in db.execute("EXPLAIN QUERY PLAN " + query)]
            self.assertTrue(any("index_plate_entries_track_id" in row and "COVERING INDEX" in row for row in details), details)
            self.assertFalse(any("TEMP B-TREE" in row.upper() for row in details), details)

    def test_large_history_counts_duplicate_tracks_across_batches_only_once(self):
        with synthetic_db() as db:
            n = 12_000
            ids = [f"{i * 982451653 % 1000000007:010d}" for i in range(n)]
            db.execute("INSERT INTO projects(id,name,created_at_seconds,created_at_nanos,source_kind,timebase_numerator,timebase_denominator) VALUES('p','synthetic',1,0,'VIDEO_FILE',1,1000000)")
            db.executemany("INSERT INTO batches(id,name,project_id,created_at_seconds,created_at_nanos) VALUES(?,'synthetic','p',1,0)", [("b",), ("b2",)])
            db.executemany("INSERT INTO vehicle_tracks VALUES(?,'p',0,1,1,1000000,1)", [(x,) for x in ids])
            db.executemany("INSERT INTO plate_observations VALUES(?,?,0,1,1000000,'SYNTHETIC',NULL,0.5,'needs_review')", [(f"o{x}", x) for x in ids])
            db.executemany("INSERT INTO plate_observations VALUES(?,?,1,1,1000000,'SYNTHETIC',NULL,0.5,'needs_review')", [(f"extra{x}", x) for x in ids[:3]])
            db.executemany("INSERT INTO vehicle_results(id,track_id,selected_observation_id,plate_text,status) VALUES(?,?,?,?,'needs_review')", [(f"r{x}", x, f"o{x}", None if i % 4 == 0 else "SYNTHETIC") for i, x in enumerate(ids)])
            db.executemany("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES(?,'b',?,?,?)", [(f"e{x}", x, f"r{x}", ("needs_review", "human_confirmed", "rejected")[i % 3]) for i, x in enumerate(ids)])
            # A second batch reuses the same 100 tracks; one empty manual override is unreadable.
            db.executemany("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,manual_plate_text,review_status) VALUES(?,'b2',?,?,?,'needs_review')", [(f"extra{x}", x, f"r{x}", "  " if i == 1 else "SYNTHETIC") for i, x in enumerate(ids[:100])])
            query = dashboard_query()
            expected = (12_100, 4_100, 4_000, 4_000, 9_099, 3_001, 12_003, 12_000)
            self.assertEqual(expected, db.execute(query).fetchone())
            # Repeated refreshes do not write history or change any count.
            changes = db.total_changes
            for _ in range(3):
                self.assertEqual(expected, db.execute(query).fetchone())
            self.assertEqual(changes, db.total_changes)


class DashboardLegacyLinkTest(unittest.TestCase):
    def test_other_project_result_is_not_recognized(self):
        with synthetic_db() as db:
            db.executemany("INSERT INTO projects(id,name,created_at_seconds,created_at_nanos,source_kind,timebase_numerator,timebase_denominator) VALUES(?,'synthetic',1,0,'VIDEO_FILE',1,1000000)", [("p",), ("q",)])
            db.execute("INSERT INTO batches(id,name,project_id,created_at_seconds,created_at_nanos) VALUES('b','synthetic','p',1,0)")
            db.execute("INSERT INTO vehicle_tracks VALUES('foreign','q',0,1,1,1000000,0)")
            db.execute("INSERT INTO vehicle_results(id,track_id,plate_text,status) VALUES('r','foreign','SYNTHETIC','needs_review')")
            db.execute("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES('e','b','foreign','r','needs_review')")
            total, *_, recognized, unreadable, _, _ = db.execute(dashboard_query()).fetchone()
            self.assertEqual((1, 0, 1), (total, recognized, unreadable))


def review_batch_queries():
    text = DAO.read_text(encoding="utf-8")
    queries = {}
    for alias in ("t", "r"):
        match = re.search(
            rf'@Query\("""\s*(SELECT {alias}\.\* FROM plate_entries e.*?)"""\)\s*'
            r'(?:abstract )?suspend fun listForReviewBatch', text, re.S,
        )
        if match is None:
            raise AssertionError(f"Production {alias} batch query not found")
        queries[alias] = match.group(1).strip()
    return queries


def seed_review_batch(db, count, unrelated=1000):
    db.executemany("INSERT INTO projects(id,name,created_at_seconds,created_at_nanos,source_kind,timebase_numerator,timebase_denominator) VALUES(?,'synthetic',1,0,'VIDEO_FILE',1,1000000)", [("p",), ("q",)])
    db.executemany("INSERT INTO batches(id,name,project_id,created_at_seconds,created_at_nanos) VALUES(?,'synthetic',?,1,0)", [("b", "p"), ("other", "p"), ("foreign-batch", "q")])
    ids = [f"{i:08d}" for i in range(count + unrelated)]
    db.executemany("INSERT INTO vehicle_tracks VALUES(?,'p',0,1,1,1000000,1)", [(x,) for x in ids])
    db.executemany("INSERT INTO vehicle_results(id,track_id,plate_text,status) VALUES(?,?,?,'needs_review')", [(f"r{x}", x, f"synthetic-{x}") for x in ids])
    db.executemany("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES(?,?,?,?,'needs_review')", [(f"e{x}", "b" if i < count else "other", x, f"r{x}") for i, x in enumerate(ids)])
    # The published schema has FKs, but the consistency triggers are an app repair
    # callback. Simulate old data whose individually valid IDs do not agree.
    db.executemany("INSERT INTO vehicle_tracks VALUES(?,?,0,1,1,1000000,0)", [("missing", "p"), ("mismatch", "p"), ("foreign", "q")])
    db.execute("INSERT INTO vehicle_results(id,track_id,plate_text,status) VALUES('foreign-result','foreign','unrelated','needs_review')")
    db.executemany("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES(?,'b',?,?,'needs_review')", [("z-missing", "missing", None), ("z-mismatch", "mismatch", f"r{ids[0]}"), ("z-foreign", "foreign", "foreign-result")])
    db.execute("INSERT INTO plate_entries(id,batch_id,track_id,vehicle_result_id,review_status) VALUES('e-foreign','foreign-batch','foreign','foreign-result','needs_review')")
    return ids[:count]


class ReviewBatchQueryTest(unittest.TestCase):
    def test_ten_thousand_rows_one_select_per_result_and_track_set(self):
        with synthetic_db() as db:
            count = 10_000
            ids = seed_review_batch(db, count)
            queries = review_batch_queries()
            expected = {"r": {f"r{x}" for x in ids}, "t": set(ids) | {"missing", "mismatch"}}
            statements = []
            db.set_trace_callback(statements.append)
            changes = db.total_changes
            for alias, sql in queries.items():
                with self.subTest(alias=alias):
                    rows = db.execute(sql, {"batchId": "b"}).fetchall()
                    self.assertEqual(len(expected[alias]), len(rows))
                    self.assertEqual(expected[alias], {row[0] for row in rows})
            self.assertEqual(2, sum(sql.lstrip().upper().startswith("SELECT") for sql in statements))
            self.assertEqual(changes, db.total_changes)
            db.set_trace_callback(None)
            for alias, sql in queries.items():
                plan = [r[3] for r in db.execute("EXPLAIN QUERY PLAN " + sql, {"batchId": "b"})]
                # Enforce driving from the selected batch index, not all project tracks.
                self.assertTrue(plan[0].startswith("SEARCH e ") and "index_plate_entries_batch_id_track_id" in plan[0], plan)
                self.assertFalse(any(step.startswith("SCAN ") for step in plan), plan)
                self.assertEqual([], db.execute(sql, {"batchId": "absent"}).fetchall())
                self.assertEqual(1000, len(db.execute(sql, {"batchId": "other"}).fetchall()))
                self.assertEqual(1, len(db.execute(sql, {"batchId": "foreign-batch"}).fetchall()))


if __name__ == "__main__":
    unittest.main()
