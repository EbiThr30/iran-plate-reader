package com.example.iranplatereader.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "created_at_seconds") val createdAtSeconds: Long,
    @ColumnInfo(name = "created_at_nanos") val createdAtNanos: Int,
    @ColumnInfo(name = "source_kind") val sourceKind: String,
    @ColumnInfo(name = "source_locator") val sourceLocator: String?,
    @ColumnInfo(name = "timebase_numerator") val timebaseNumerator: Long,
    @ColumnInfo(name = "timebase_denominator") val timebaseDenominator: Long,
    @ColumnInfo(name = "source_metadata_fields", defaultValue = "''")
    val sourceMetadataFields: String = "",
    @ColumnInfo(name = "source_wall_clock_seconds") val sourceWallClockSeconds: Long? = null,
    @ColumnInfo(name = "source_wall_clock_nanos") val sourceWallClockNanos: Int? = null,
) {
    override fun toString(): String = "ProjectEntity(id=$id, sourceKind=$sourceKind)"
}

@Entity(
    tableName = "vehicle_tracks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("project_id")],
)
data class VehicleTrackEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "first_seen_ticks") val firstSeenTicks: Long,
    @ColumnInfo(name = "last_seen_ticks") val lastSeenTicks: Long,
    @ColumnInfo(name = "timebase_numerator") val timebaseNumerator: Long,
    @ColumnInfo(name = "timebase_denominator") val timebaseDenominator: Long,
    @ColumnInfo(name = "observation_count") val observationCount: Int,
)

@Entity(
    tableName = "plate_observations",
    foreignKeys = [
        ForeignKey(
            entity = VehicleTrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["track_id", "timestamp_ticks"])],
)
data class PlateObservationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "track_id") val trackId: String,
    @ColumnInfo(name = "timestamp_ticks") val timestampTicks: Long,
    @ColumnInfo(name = "timebase_numerator") val timebaseNumerator: Long,
    @ColumnInfo(name = "timebase_denominator") val timebaseDenominator: Long,
    @ColumnInfo(name = "raw_ocr_text") val rawOcrText: String,
    @ColumnInfo(name = "normalized_ocr_text") val normalizedOcrText: String?,
    val confidence: Double,
    val status: String,
) {
    override fun toString(): String =
        "PlateObservationEntity(id=$id, trackId=$trackId, confidence=$confidence, status=$status)"
}

@Entity(
    tableName = "vehicle_results",
    foreignKeys = [
        ForeignKey(
            entity = VehicleTrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PlateObservationEntity::class,
            parentColumns = ["id"],
            childColumns = ["selected_observation_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("track_id"), Index("selected_observation_id")],
)
data class VehicleResultEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "track_id") val trackId: String,
    @ColumnInfo(name = "selected_observation_id") val selectedObservationId: String?,
    @ColumnInfo(name = "original_ocr_text") val originalOcrText: String?,
    @ColumnInfo(name = "normalized_ocr_text") val normalizedOcrText: String?,
    @ColumnInfo(name = "plate_text") val plateText: String?,
    val confidence: Double?,
    val status: String,
    @ColumnInfo(name = "reviewed_at_seconds") val reviewedAtSeconds: Long?,
    @ColumnInfo(name = "reviewed_at_nanos") val reviewedAtNanos: Int?,
    val violation: String? = null,
    val address: String? = null,
    val gps_lat: Double? = null,
    val gps_lon: Double? = null,
) {
    override fun toString(): String =
        "VehicleResultEntity(id=$id, trackId=$trackId, confidence=$confidence, status=$status)"
}

@Entity(
    tableName = "export_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("project_id")],
)
data class ExportJobEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "project_id") val projectId: String,
    val format: String,
    val status: String,
    @ColumnInfo(name = "created_at_seconds") val createdAtSeconds: Long,
    @ColumnInfo(name = "created_at_nanos") val createdAtNanos: Int,
    @ColumnInfo(name = "destination_uri") val destinationUri: String?,
) {
    override fun toString(): String = "ExportJobEntity(id=$id, format=$format, status=$status)"
}
