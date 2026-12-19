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
    ],
    version = 3,
    exportSchema = true,
)
abstract class PlateReaderDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun vehicleTrackDao(): VehicleTrackDao
    abstract fun plateObservationDao(): PlateObservationDao
    abstract fun vehicleResultDao(): VehicleResultDao
    abstract fun exportJobDao(): ExportJobDao

    companion object {
        fun create(
            context: Context,
            name: String = "plate-reader.db",
        ): PlateReaderDatabase =
            Room.databaseBuilder(context, PlateReaderDatabase::class.java, name)
                .addMigrations(*migrations())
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

        fun migrations(): Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}
