"""Exercise the production dashboard's SQL against the committed Room schema.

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


if __name__ == "__main__":
    unittest.main()
