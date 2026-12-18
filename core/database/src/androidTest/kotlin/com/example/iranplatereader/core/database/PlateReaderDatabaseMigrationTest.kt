package com.example.iranplatereader.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
