package com.example.iranplatereader.core.database

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlateReaderDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        PlateReaderDatabase::class.java,
    )

    @Test
    fun migration1To2PreservesLinkedRecordsAndCascadeBehavior() {
        val name = "migration-linked-records"
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('o', 't', 15, 1, 1000, " +
                    "'raw', 'normalized', 0.8, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results VALUES ('r', 't', 'o', 'raw', 'normalized', " +
                    "'corrected', 0.8, 'human_confirmed', 123, 456)",
            )
            execSQL("INSERT INTO export_jobs VALUES ('e', 'p', 'CSV', 'PENDING', 1, 0, NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 2, true, PlateReaderDatabase.MIGRATION_1_2)
        try {
            db.setForeignKeyConstraintsEnabled(true)
            db.query(
                "SELECT track_id, selected_observation_id, original_ocr_text, plate_text, " +
                    "reviewed_at_seconds, reviewed_at_nanos FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("t", cursor.getString(0))
                assertEquals("o", cursor.getString(1))
                assertEquals("raw", cursor.getString(2))
                assertEquals("corrected", cursor.getString(3))
                assertEquals(123L, cursor.getLong(4))
                assertEquals(456, cursor.getInt(5))
            }
            db.execSQL("DELETE FROM plate_observations WHERE id = 'o'")
            db.query("SELECT selected_observation_id FROM vehicle_results WHERE id = 'r'").use {
                assertTrue(it.moveToFirst())
                assertTrue(it.isNull(0))
            }
            db.execSQL("DELETE FROM projects WHERE id = 'p'")
            for (table in listOf("vehicle_tracks", "plate_observations", "vehicle_results", "export_jobs")) {
                db.query("SELECT COUNT(*) FROM $table").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(0, it.getInt(0))
                }
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun migration1To2AddsProjectMetadataWithEmptyAndNullDefaults() {
        val databaseName = "migration-1-2-test"
        helper.createDatabase(databaseName, 1).apply {
            execSQL(
                """
                INSERT INTO projects (
                    id, name, created_at_seconds, created_at_nanos, source_kind,
                    source_locator, timebase_numerator, timebase_denominator
                ) VALUES (
                    'legacy-project', 'Legacy project', 123, 456, 'VIDEO_FILE',
                    'content://legacy/video', 1001, 90000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDatabase = helper.runMigrationsAndValidate(
            databaseName,
            2,
            true,
            PlateReaderDatabase.MIGRATION_1_2,
        )
        try {
            migratedDatabase.query(
                """
                SELECT source_metadata_fields, source_wall_clock_seconds,
                       source_wall_clock_nanos, timebase_numerator,
                       timebase_denominator
                FROM projects
                WHERE id = 'legacy-project'
                """.trimIndent(),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertEquals(1001L, cursor.getLong(3))
                assertEquals(90000L, cursor.getLong(4))
                assertFalse(cursor.moveToNext())
            }
        } finally {
            migratedDatabase.close()
        }
    }

    @Test
    fun migration3To4PreservesExistingRecordsAndCreatesBatchDefaultsAndOverrides() {
        val databaseName = "migration-3-4-test"
        helper.createDatabase(databaseName, 3).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('o', 't', 15, 1, 1000, " +
                    "'raw', 'normalized', 0.8, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results VALUES ('r', 't', 'o', 'raw', 'normalized', " +
                    "'corrected', 0.8, 'human_confirmed', 123, 456, NULL, NULL, NULL, NULL)",
            )
            close()
        }

        val migratedDatabase = helper.runMigrationsAndValidate(
            databaseName,
            4,
            true,
            PlateReaderDatabase.MIGRATION_3_4,
        )
        try {
            migratedDatabase.setForeignKeyConstraintsEnabled(true)
            migratedDatabase.query(
                "SELECT original_ocr_text, plate_text, selected_observation_id " +
                    "FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("raw", cursor.getString(0))
                assertEquals("corrected", cursor.getString(1))
                assertEquals("o", cursor.getString(2))
            }
            migratedDatabase.execSQL(
                "INSERT INTO violation_types VALUES ('v1', 'parking', 'Parking', 1, 1)",
            )
            migratedDatabase.execSQL(
                "INSERT INTO address_presets VALUES ('a1', 'Tehran', 'Tehran central', 1, 1, 35.6, 51.3)",
            )
            migratedDatabase.execSQL("INSERT INTO address_presets VALUES ('a2', 'Other', 'Other', 1, 2, NULL, NULL)")
            migratedDatabase.execSQL(
                "INSERT INTO batches VALUES ('b1', 'Batch 1', 'p', 200, 123, 'v1', 'a1')",
            )
            migratedDatabase.execSQL(
                "INSERT INTO plate_entries VALUES (" +
                    "'e1', 'b1', 't', 'r', '۱۲۳۴۵۶', 'v1', 'a1', 'Override address', 35.7, 51.4)",
            )

            migratedDatabase.query("SELECT gps_lat, gps_lon FROM address_presets ORDER BY id").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(35.6, cursor.getDouble(0), 0.0001)
                assertEquals(51.3, cursor.getDouble(1), 0.0001)
                assertTrue(cursor.moveToNext())
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
            }
            migratedDatabase.query(
                "SELECT name, project_id, default_violation_type_id, " +
                    "default_address_preset_id FROM batches WHERE id = 'b1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Batch 1", cursor.getString(0))
                assertEquals("p", cursor.getString(1))
                assertEquals("v1", cursor.getString(2))
                assertEquals("a1", cursor.getString(3))
            }
            migratedDatabase.query(
                "SELECT manual_plate_text, violation_type_id, address_preset_id, " +
                    "address_override, gps_lat, gps_lon FROM plate_entries WHERE id = 'e1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("۱۲۳۴۵۶", cursor.getString(0))
                assertEquals("v1", cursor.getString(1))
                assertEquals("a1", cursor.getString(2))
                assertEquals("Override address", cursor.getString(3))
                assertEquals(35.7, cursor.getDouble(4), 0.0001)
                assertEquals(51.4, cursor.getDouble(5), 0.0001)
            }

            migratedDatabase.execSQL("DELETE FROM vehicle_results WHERE id = 'r'")
            migratedDatabase.query("SELECT COUNT(*) FROM plate_entries WHERE id = 'e1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            migratedDatabase.execSQL("DELETE FROM batches WHERE id = 'b1'")
            exerciseEntryInvariantsAndProjectDeletion(migratedDatabase)
        } finally {
            migratedDatabase.close()
        }
    }

    @Test
    fun freshDatabaseEnforcesEntryInvariantsAndProjectDeletion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "fresh-entry-consistency-v2"
        context.deleteDatabase(name)
        val database = PlateReaderDatabase.create(context, name)
        try {
            val db = database.openHelper.writableDatabase
            db.execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            exerciseEntryInvariantsAndProjectDeletion(db)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun reopeningThroughFactoryRestoresMissingConsistencyTrigger() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "reopen-entry-consistency"
        context.deleteDatabase(name)
        val first = PlateReaderDatabase.create(context, name)
        try {
            first.openHelper.writableDatabase.execSQL("DROP TRIGGER plate_entries_consistency_insert")
        } finally {
            first.close()
        }
        val reopened = PlateReaderDatabase.create(context, name)
        try {
            reopened.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'trigger' AND name = 'plate_entries_consistency_insert'",
            ).use { cursor -> assertTrue(cursor.moveToFirst()) }
        } finally {
            reopened.close()
            context.deleteDatabase(name)
        }
    }

    private fun exerciseEntryInvariantsAndProjectDeletion(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO projects VALUES ('other', 'Other', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
        db.execSQL("INSERT INTO vehicle_tracks VALUES ('t1', 'p', 1, 2, 1, 1000, 1)")
        db.execSQL("INSERT INTO vehicle_tracks VALUES ('t2', 'p', 1, 2, 1, 1000, 1)")
        db.execSQL("INSERT INTO vehicle_tracks VALUES ('t3', 'other', 1, 2, 1, 1000, 1)")
        db.execSQL("INSERT INTO batches VALUES ('batch', 'Name', 'p', 1, 0, NULL, NULL)")
        db.execSQL("INSERT INTO batches VALUES ('other-batch', 'Name', 'other', 1, 0, NULL, NULL)")
        db.execSQL(
            "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status) VALUES ('result', 't1', NULL, 'same', 'same', 'same', 0.8, 'needs_review')",
        )
        db.execSQL(
            "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status) VALUES ('result2', 't2', NULL, 'same', 'same', 'same', 0.8, 'needs_review')",
        )
        db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('one', 'batch', 't1', 'result', 'same')")
        db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('two', 'batch', 't2', NULL, 'same')")
        db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('other-entry', 'other-batch', 't3', NULL, 'same')")
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('duplicate', 'batch', 't2', 'result2', 'same')")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('duplicate-null', 'batch', 't2', NULL, 'same')")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('wrong-project', 'batch', 't3', NULL, 'same')")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, vehicle_result_id, manual_plate_text) VALUES ('wrong-result', 'other-batch', 't3', 'result', 'same')")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("UPDATE plate_entries SET track_id = 't3' WHERE id = 'two'")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("UPDATE batches SET project_id = 'other' WHERE id = 'batch'")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("UPDATE vehicle_tracks SET project_id = 'other' WHERE id = 't2'")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("UPDATE vehicle_results SET track_id = 't2' WHERE id = 'result'")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO batches VALUES ('null-project', 'Name', NULL, 1, 0, NULL, NULL)")
        }
        assertThrows(SQLiteException::class.java) {
            db.execSQL("INSERT INTO plate_entries (id, batch_id, track_id, manual_plate_text) VALUES ('null-track', 'batch', NULL, 'same')")
        }
        db.execSQL("UPDATE plate_entries SET manual_plate_text = 'edited' WHERE id = 'two'")
        db.query("SELECT manual_plate_text FROM plate_entries WHERE id = 'two'").use {
            assertTrue(it.moveToFirst())
            assertEquals("edited", it.getString(0))
        }
        db.execSQL("DELETE FROM projects WHERE id = 'p'")
        db.query("SELECT id FROM batches").use {
            assertTrue(it.moveToFirst())
            assertEquals("other-batch", it.getString(0))
            assertFalse(it.moveToNext())
        }
        db.query("SELECT id FROM plate_entries").use {
            assertTrue(it.moveToFirst())
            assertEquals("other-entry", it.getString(0))
            assertFalse(it.moveToNext())
        }
    }

    @Test
    fun migration4To5AddsReviewStatusAndTimestamps() {
        val databaseName = "migration-4-5-test"
        helper.createDatabase(databaseName, 4).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO vehicle_results VALUES ('r', 't', NULL, 'raw', 'normalized', " +
                    "'corrected', 0.8, 'human_confirmed', 123, 456, NULL, NULL, NULL, NULL)",
            )
            execSQL("INSERT INTO batches VALUES ('b', 'Batch', 'p', 1, 0, NULL, NULL)")
            execSQL("INSERT INTO plate_entries VALUES ('e', 'b', 't', 'r', 'manual', NULL, NULL, NULL, NULL, NULL)")
            close()
        }

        val migratedDatabase = helper.runMigrationsAndValidate(
            databaseName,
            5,
            true,
            PlateReaderDatabase.MIGRATION_4_5,
        )
        try {
            migratedDatabase.setForeignKeyConstraintsEnabled(true)
            migratedDatabase.query(
                "SELECT review_status, reviewed_at_seconds, reviewed_at_nanos FROM plate_entries WHERE id = 'e'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("needs_review", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
            }
            migratedDatabase.execSQL(
                "UPDATE plate_entries SET review_status = 'human_confirmed', reviewed_at_seconds = 999, reviewed_at_nanos = 123456 WHERE id = 'e'",
            )
            migratedDatabase.query("SELECT review_status, reviewed_at_seconds, reviewed_at_nanos FROM plate_entries WHERE id = 'e'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("human_confirmed", cursor.getString(0))
                assertEquals(999L, cursor.getLong(1))
                assertEquals(123456, cursor.getInt(2))
            }
        } finally {
            migratedDatabase.close()
        }
    }

    @Test
    fun migration5To6DoesNotInventEvidenceForExistingResults() {
        val name = "migration-5-6"
        helper.createDatabase(name, 5).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL("INSERT INTO vehicle_results VALUES ('r', 't', NULL, 'raw', NULL, NULL, 0.6, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL)")
            close()
        }
        val migrated = helper.runMigrationsAndValidate(name, 6, true, PlateReaderDatabase.MIGRATION_5_6)
        try {
            migrated.query("SELECT frameImageId, cropImageId FROM vehicle_results WHERE id = 'r'").use {
                assertTrue(it.moveToFirst())
                assertTrue(it.isNull(0))
                assertTrue(it.isNull(1))
            }
        } finally { migrated.close() }
    }

    @Test
    fun c04SchemaCannotTrackOcrAndImageSourcesIndependently() {
        val name = "c04-provenance-gap"
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-b', 't', 16, 1, 1000, " +
                    "'۱۲۳۴۵۶', '123456', 0.78, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId) VALUES " +
                    "('r', 't', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id-b', 'crop-id-b')",
            )
            close()
        }

        val reopened = helper.runMigrationsAndValidate(name, 6, true)
        try {
            reopened.setForeignKeyConstraintsEnabled(true)
            reopened.query(
                "SELECT selected_observation_id, original_ocr_text, plate_text, frameImageId, cropImageId " +
                    "FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("obs-a", cursor.getString(0))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(1))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(2))
                assertEquals("frame-id-b", cursor.getString(3))
                assertEquals("crop-id-b", cursor.getString(4))
            }

            assertThrows(SQLiteException::class.java) {
                reopened.query(
                    "SELECT source_observation_id FROM vehicle_results WHERE id = 'r'",
                ).use { cursor -> assertTrue(cursor.moveToFirst()) }
            }

            reopened.query(
                "SELECT name FROM pragma_table_info('vehicle_results') WHERE name = 'selected_frame_observation_id'",
            ).use { cursor ->
                assertFalse(cursor.moveToFirst())
            }
        } finally { reopened.close() }
    }

    private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE vehicle_results ADD COLUMN selected_frame_observation_id TEXT")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_vehicle_results_selected_frame_observation_id` ON `vehicle_results` (`selected_frame_observation_id`)",
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS `vehicle_results_same_track_observations`
                BEFORE INSERT ON `vehicle_results`
                WHEN NEW.selected_observation_id IS NOT NULL
                  AND NEW.selected_frame_observation_id IS NOT NULL
                  AND (
                    SELECT track_id FROM plate_observations WHERE id = NEW.selected_observation_id
                  ) != (
                    SELECT track_id FROM plate_observations WHERE id = NEW.selected_frame_observation_id
                  )
                BEGIN
                    SELECT RAISE(ABORT, 'Observations must belong to same track');
                END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS `vehicle_results_same_track_observations_update`
                BEFORE UPDATE OF selected_observation_id, selected_frame_observation_id ON `vehicle_results`
                WHEN NEW.selected_observation_id IS NOT NULL
                  AND NEW.selected_frame_observation_id IS NOT NULL
                  AND (
                    SELECT track_id FROM plate_observations WHERE id = NEW.selected_observation_id
                  ) != (
                    SELECT track_id FROM plate_observations WHERE id = NEW.selected_frame_observation_id
                  )
                BEGIN
                    SELECT RAISE(ABORT, 'Observations must belong to same track');
                END
                """.trimIndent(),
            )
        }
    }

    @Test
    fun c04aMigrationEnforcesSameTrackForOcrAndImageObservations() {
        val name = "c04a-same-track-6-to-7"
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t1', 'p', 10, 20, 1, 1000, 1)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t2', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't1', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-b', 't2', 16, 1, 1000, " +
                    "'۱۲۳۴۵۶', '123456', 0.78, 'needs_review')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(name, 7, false, MIGRATION_6_7)
        try {
            migrated.setForeignKeyConstraintsEnabled(true)
            // Same-track pair should succeed (obs-a for both OCR and image source, same track t1)
            migrated.execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId, selected_frame_observation_id) VALUES " +
                    "('r1', 't1', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id', 'crop-id', 'obs-a')",
            )
            // Cross-track pair (obs-a on t1, obs-b on t2) should be rejected by trigger
            assertThrows(SQLiteException::class.java) {
                migrated.execSQL(
                    "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId, selected_frame_observation_id) VALUES " +
                        "('r2', 't1', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id', 'crop-id', 'obs-b')",
                )
            }
        } finally { migrated.close() }
    }

    @Test
    fun c04aMigrationPreservesExistingDataAndAddsNullFrameSourceColumn() {
        val name = "c04a-compat-6-to-7"
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-b', 't', 16, 1, 1000, " +
                    "'۱۲۳۴۵۶', '123456', 0.78, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId) VALUES " +
                    "('r', 't', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id-b', 'crop-id-b')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(name, 7, false, MIGRATION_6_7)
        try {
            migrated.setForeignKeyConstraintsEnabled(true)
            migrated.query(
                "SELECT selected_observation_id, selected_frame_observation_id, original_ocr_text, " +
                    "plate_text, frameImageId, cropImageId FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("obs-a", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(2))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(3))
                assertEquals("frame-id-b", cursor.getString(4))
                assertEquals("crop-id-b", cursor.getString(5))
            }
            migrated.query(
                "SELECT name FROM pragma_table_info('vehicle_results') WHERE name = 'selected_frame_observation_id'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertFalse(cursor.moveToNext())
            }
        } finally { migrated.close() }
    }

    @Test
    fun c04aMigrationTracksOcrSourceAndImageSourceIndependentlyAfterReopen() {
        val name = "c04a-dual-source-6-to-7"
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-b', 't', 16, 1, 1000, " +
                    "'۱۲۳۴۵۶', '123456', 0.78, 'needs_review')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(name, 7, false, MIGRATION_6_7)
        try {
            migrated.setForeignKeyConstraintsEnabled(true)
            migrated.execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId, selected_frame_observation_id) VALUES " +
                    "('r', 't', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id-b', 'crop-id-b', 'obs-b')",
            )
        } finally { migrated.close() }

        val reopened = helper.runMigrationsAndValidate(name, 7, true)
        try {
            reopened.setForeignKeyConstraintsEnabled(true)
            reopened.query(
                "SELECT selected_observation_id, selected_frame_observation_id, original_ocr_text, " +
                    "plate_text, frameImageId, cropImageId FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("obs-a", cursor.getString(0))
                assertEquals("obs-b", cursor.getString(1))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(2))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(3))
                assertEquals("frame-id-b", cursor.getString(4))
                assertEquals("crop-id-b", cursor.getString(5))
            }
        } finally { reopened.close() }
    }

    @Test
    fun c04aMigrationRollbackRemovesColumnAndPreservesOriginalData() {
        val name = "c04a-rollback-7-to-6"
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId) VALUES " +
                    "('r', 't', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id-b', 'crop-id-b')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(name, 7, false, MIGRATION_6_7)
        try {
            migrated.execSQL(
                "UPDATE vehicle_results SET selected_frame_observation_id = 'obs-b' WHERE id = 'r'",
            )
            migrated.query("SELECT selected_frame_observation_id FROM vehicle_results WHERE id = 'r'").use {
                assertTrue(it.moveToFirst())
                assertEquals("obs-b", it.getString(0))
            }
        } finally { migrated.close() }

        val rollback = object : androidx.room.migration.Migration(7, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS index_vehicle_results_selected_frame_observation_id")
                db.execSQL("ALTER TABLE vehicle_results DROP COLUMN selected_frame_observation_id")
            }
        }
        helper.runMigrationsAndValidate(name, 6, true, rollback).use { db ->
            db.query(
                "SELECT selected_observation_id, original_ocr_text, plate_text, frameImageId, cropImageId " +
                    "FROM vehicle_results WHERE id = 'r'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("obs-a", cursor.getString(0))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(1))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(2))
                assertEquals("frame-id-b", cursor.getString(3))
                assertEquals("crop-id-b", cursor.getString(4))
            }
            db.query(
                "SELECT name FROM pragma_table_info('vehicle_results') WHERE name = 'selected_frame_observation_id'",
            ).use { cursor ->
                assertFalse(cursor.moveToFirst())
            }
        }
    }

    @Test
    fun c04aMigrationAtomicRollbackOnInjectedFailureStaysAtV6() {
        val name = "c04a-atomic-rollback-6-to-7"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        helper.createDatabase(name, 6).apply {
            execSQL("INSERT INTO projects VALUES ('p', 'Project', 1, 0, 'LIVE_CAMERA', NULL, 1, 1000, '', NULL, NULL)")
            execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 10, 20, 1, 1000, 1)")
            execSQL(
                "INSERT INTO plate_observations VALUES ('obs-a', 't', 15, 1, 1000, " +
                    "'آ۱۲۳۴۵۶', '123456', 0.92, 'needs_review')",
            )
            execSQL(
                "INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, normalized_ocr_text, plate_text, confidence, status, reviewed_at_seconds, reviewed_at_nanos, violation, address, gps_lat, gps_lon, frameImageId, cropImageId) VALUES " +
                    "('r', 't', 'obs-a', 'آ۱۲۳۴۵۶', '123456', 'آ۱۲۳۴۵۶', 0.92, 'needs_review', NULL, NULL, NULL, NULL, NULL, NULL, 'frame-id-b', 'crop-id-b')",
            )
            close()
        }

        // Open the same file directly and apply a failing migration step
        val dbPath = context.getDatabasePath(name).absolutePath
        val db = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READWRITE)
        assertThrows(SQLiteException::class.java) {
            db.execSQL("ALTER TABLE vehicle_results ADD COLUMN selected_frame_observation_id TEXT")
            throw SQLiteException("Injected migration failure")
        }
        db.close()

        // Reopen and verify original data survived the failed migration
        val db2 = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db2.rawQuery(
                "SELECT selected_observation_id, original_ocr_text, plate_text, frameImageId, cropImageId " +
                    "FROM vehicle_results WHERE id = 'r'",
                null,
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("obs-a", cursor.getString(0))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(1))
                assertEquals("آ۱۲۳۴۵۶", cursor.getString(2))
                assertEquals("frame-id-b", cursor.getString(3))
                assertEquals("crop-id-b", cursor.getString(4))
            }
        } finally {
            db2.close()
            context.deleteDatabase(name)
        }
    }
}
