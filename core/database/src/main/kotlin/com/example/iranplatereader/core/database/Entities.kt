package com.example.iranplatereader.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.iranplatereader.core.model.NormalizedEvidenceBox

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
    val frameImageId: String? = null,
    val cropImageId: String? = null,
    // Coordinates of this exact stored full-frame/crop pair, not coordinates of a later observation.
    @ColumnInfo(name = "bbox_x1") val bboxX1: Double? = null,
    @ColumnInfo(name = "bbox_y1") val bboxY1: Double? = null,
    @ColumnInfo(name = "bbox_x2") val bboxX2: Double? = null,
    @ColumnInfo(name = "bbox_y2") val bboxY2: Double? = null,
) {
    init { evidenceBox() }

    /** All four values are supplied together, or all are null for unproven legacy bounds. */
    fun evidenceBox(): NormalizedEvidenceBox? {
        val coords = listOf(bboxX1, bboxY1, bboxX2, bboxY2)
        if (coords.all { it == null }) return null
        require(coords.none { it == null }) { "Incomplete evidence bounds" }
        return NormalizedEvidenceBox(requireNotNull(bboxX1), requireNotNull(bboxY1),
            requireNotNull(bboxX2), requireNotNull(bboxY2))
    }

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

@Entity(
    tableName = "violation_types",
    indices = [Index(value = ["code"], unique = true)],
)
data class ViolationTypeEntity(
    @PrimaryKey val id: String,
    val code: String,
    val label: String,
    @ColumnInfo(name = "is_active", defaultValue = "1") val isActive: Boolean = true,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
) {
    override fun toString(): String = "ViolationTypeEntity(id=$id)"
}

@Entity(
    tableName = "address_presets",
    indices = [Index(value = ["label"])],
)
data class AddressPresetEntity(
    @PrimaryKey val id: String,
    val label: String,
    val address: String,
    @ColumnInfo(name = "is_active", defaultValue = "1") val isActive: Boolean = true,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "gps_lat") val gpsLat: Double? = null,
    @ColumnInfo(name = "gps_lon") val gpsLon: Double? = null,
) {
    override fun toString(): String = "AddressPresetEntity(id=$id)"
}

@Entity(
    tableName = "batches",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ViolationTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["default_violation_type_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AddressPresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["default_address_preset_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("project_id"),
        Index("default_violation_type_id"),
        Index("default_address_preset_id"),
    ],
)
data class BatchEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "created_at_seconds") val createdAtSeconds: Long,
    @ColumnInfo(name = "created_at_nanos") val createdAtNanos: Int,
    @ColumnInfo(name = "default_violation_type_id") val defaultViolationTypeId: String? = null,
    @ColumnInfo(name = "default_address_preset_id") val defaultAddressPresetId: String? = null,
) {
    override fun toString(): String = "BatchEntity(id=$id)"
}

@Entity(
    tableName = "plate_entries",
    foreignKeys = [
        ForeignKey(
            entity = BatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batch_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VehicleTrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VehicleResultEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicle_result_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ViolationTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["violation_type_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AddressPresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["address_preset_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["batch_id", "track_id"], unique = true),
        Index("track_id"),
        Index("vehicle_result_id"),
        Index("violation_type_id"),
        Index("address_preset_id"),
    ],
)
data class PlateEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "batch_id") val batchId: String,
    @ColumnInfo(name = "track_id") val trackId: String,
    @ColumnInfo(name = "vehicle_result_id") val vehicleResultId: String?,
    @ColumnInfo(name = "manual_plate_text") val manualPlateText: String? = null,
    @ColumnInfo(name = "violation_type_id") val violationTypeId: String? = null,
    @ColumnInfo(name = "address_preset_id") val addressPresetId: String? = null,
    @ColumnInfo(name = "address_override") val addressOverride: String? = null,
    @ColumnInfo(name = "gps_lat") val gpsLat: Double? = null,
    @ColumnInfo(name = "gps_lon") val gpsLon: Double? = null,
    @ColumnInfo(name = "review_status", defaultValue = "'needs_review'") val reviewStatus: String = "needs_review",
    @ColumnInfo(name = "reviewed_at_seconds") val reviewedAtSeconds: Long? = null,
    @ColumnInfo(name = "reviewed_at_nanos") val reviewedAtNanos: Int? = null,
) {
    override fun toString(): String = "PlateEntryEntity(id=$id)"
}
