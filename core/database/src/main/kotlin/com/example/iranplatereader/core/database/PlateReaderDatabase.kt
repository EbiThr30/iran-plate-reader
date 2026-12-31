package com.example.iranplatereader.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        VehicleTrackEntity::class,
        PlateObservationEntity::class,
        VehicleResultEntity::class,
        ExportJobEntity::class,
        ViolationTypeEntity::class,
        AddressPresetEntity::class,
        BatchEntity::class,
        PlateEntryEntity::class,
    ],
    // Schema 7 was an unshipped experiment, retained solely for its separate tests.
    // The last shipped schema (6) migrates directly to the new schema 8.
    version = 8,
    exportSchema = true,
)
abstract class PlateReaderDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun vehicleTrackDao(): VehicleTrackDao
    abstract fun plateObservationDao(): PlateObservationDao
    abstract fun vehicleResultDao(): VehicleResultDao
    abstract fun exportJobDao(): ExportJobDao
    abstract fun violationTypeDao(): ViolationTypeDao
    abstract fun addressPresetDao(): AddressPresetDao
    abstract fun batchDao(): BatchDao
    abstract fun plateEntryDao(): PlateEntryDao

    companion object {
        fun create(
            context: Context,
            name: String = "plate-reader.db",
        ): PlateReaderDatabase =
            Room.databaseBuilder(context, PlateReaderDatabase::class.java, name)
                .addMigrations(*migrations())
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // Ordinary reopens should not issue schema-write statements.
                        // Keep the original creation/repair path for missing triggers.
                        if (!plateEntryConsistencyTriggersPresent(db)) createPlateEntryConsistencyTriggers(db)
                    }
                })
                .build()

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    ALTER TABLE projects
                    ADD COLUMN source_metadata_fields TEXT NOT NULL DEFAULT ''
                    """.trimIndent(),
                )
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN source_wall_clock_seconds INTEGER",
                )
                db.execSQL(
                    "ALTER TABLE projects ADD COLUMN source_wall_clock_nanos INTEGER",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN violation TEXT")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN address TEXT")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN gps_lat REAL")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN gps_lon REAL")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `violation_types` (
                        `id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL DEFAULT 1,
                        `sort_order` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_violation_types_code` " +
                        "ON `violation_types` (`code`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `address_presets` (
                        `id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL DEFAULT 1,
                        `sort_order` INTEGER NOT NULL DEFAULT 0,
                        `gps_lat` REAL,
                        `gps_lon` REAL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_address_presets_label` " +
                        "ON `address_presets` (`label`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `batches` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `created_at_seconds` INTEGER NOT NULL,
                        `created_at_nanos` INTEGER NOT NULL,
                        `default_violation_type_id` TEXT,
                        `default_address_preset_id` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`default_violation_type_id`) REFERENCES `violation_types`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`default_address_preset_id`) REFERENCES `address_presets`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_batches_project_id` ON `batches` (`project_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_batches_default_violation_type_id` " +
                        "ON `batches` (`default_violation_type_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_batches_default_address_preset_id` " +
                        "ON `batches` (`default_address_preset_id`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `plate_entries` (
                        `id` TEXT NOT NULL,
                        `batch_id` TEXT NOT NULL,
                        `track_id` TEXT NOT NULL,
                        `vehicle_result_id` TEXT,
                        `manual_plate_text` TEXT,
                        `violation_type_id` TEXT,
                        `address_preset_id` TEXT,
                        `address_override` TEXT,
                        `gps_lat` REAL,
                        `gps_lon` REAL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`batch_id`) REFERENCES `batches`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`track_id`) REFERENCES `vehicle_tracks`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`vehicle_result_id`) REFERENCES `vehicle_results`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`violation_type_id`) REFERENCES `violation_types`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`address_preset_id`) REFERENCES `address_presets`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_plate_entries_batch_id_track_id` " +
                        "ON `plate_entries` (`batch_id`, `track_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plate_entries_track_id` " +
                        "ON `plate_entries` (`track_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plate_entries_vehicle_result_id` " +
                        "ON `plate_entries` (`vehicle_result_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plate_entries_violation_type_id` " +
                        "ON `plate_entries` (`violation_type_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plate_entries_address_preset_id` " +
                        "ON `plate_entries` (`address_preset_id`)",
                )
                createPlateEntryConsistencyTriggers(db)
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plate_entries ADD COLUMN review_status TEXT NOT NULL DEFAULT 'needs_review'")
                db.execSQL("ALTER TABLE plate_entries ADD COLUMN reviewed_at_seconds INTEGER")
                db.execSQL("ALTER TABLE plate_entries ADD COLUMN reviewed_at_nanos INTEGER")
            }
        }

        private fun plateEntryConsistencyTriggersPresent(db: SupportSQLiteDatabase): Boolean =
            db.query("""
                SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name IN (
                    'plate_entries_consistency_insert', 'plate_entries_consistency_update',
                    'batches_project_consistency_update', 'tracks_project_consistency_update',
                    'results_track_consistency_update')
            """.trimIndent()).use { it.moveToFirst() && it.getInt(0) == 5 }

        private fun createPlateEntryConsistencyTriggers(db: SupportSQLiteDatabase) {
            for (operation in listOf("INSERT", "UPDATE")) {
                db.execSQL(
                    """
                    CREATE TRIGGER IF NOT EXISTS `plate_entries_consistency_${operation.lowercase()}`
                    BEFORE $operation ON `plate_entries`
                    WHEN NOT EXISTS (
                        SELECT 1 FROM batches b
                        JOIN vehicle_tracks t ON t.id = NEW.track_id
                        WHERE b.id = NEW.batch_id AND b.project_id = t.project_id
                    ) OR (
                        NEW.vehicle_result_id IS NOT NULL AND NOT EXISTS (
                            SELECT 1 FROM vehicle_results r
                            WHERE r.id = NEW.vehicle_result_id AND r.track_id = NEW.track_id
                        )
                    )
                    BEGIN
                        SELECT RAISE(ABORT, 'Inconsistent plate entry links');
                    END
                    """.trimIndent(),
                )
            }
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS `batches_project_consistency_update`
                BEFORE UPDATE OF project_id ON `batches`
                WHEN EXISTS (
                    SELECT 1 FROM plate_entries e JOIN vehicle_tracks t ON t.id = e.track_id
                    WHERE e.batch_id = OLD.id AND t.project_id != NEW.project_id
                )
                BEGIN
                    SELECT RAISE(ABORT, 'Batch project conflicts with plate entries');
                END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS `tracks_project_consistency_update`
                BEFORE UPDATE OF project_id ON `vehicle_tracks`
                WHEN EXISTS (
                    SELECT 1 FROM plate_entries e JOIN batches b ON b.id = e.batch_id
                    WHERE e.track_id = OLD.id AND b.project_id != NEW.project_id
                )
                BEGIN
                    SELECT RAISE(ABORT, 'Track project conflicts with plate entries');
                END
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS `results_track_consistency_update`
                BEFORE UPDATE OF track_id ON `vehicle_results`
                WHEN EXISTS (
                    SELECT 1 FROM plate_entries e
                    WHERE e.vehicle_result_id = OLD.id AND e.track_id != NEW.track_id
                )
                BEGIN
                    SELECT RAISE(ABORT, 'Result track conflicts with plate entries');
                END
                """.trimIndent(),
            )
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN frameImageId TEXT")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN cropImageId TEXT")
            }
        }

        val MIGRATION_6_8 = object : Migration(6, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Older image pairs have no reliable normalized bounds; never guess them.
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN bbox_x1 REAL")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN bbox_y1 REAL")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN bbox_x2 REAL")
                db.execSQL("ALTER TABLE vehicle_results ADD COLUMN bbox_y2 REAL")
            }
        }

        fun migrations(): Array<Migration> =
            arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_8)
    }
}
