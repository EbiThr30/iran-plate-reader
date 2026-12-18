package com.example.iranplatereader.core.database

import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.testing.MigrationTestHelper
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
        PlateReaderDatabase::class.java.canonicalName!!,
        FrameworkSQLiteOpenHelperFactory(),
    )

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
