package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.common.DomainError
import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResultId
import java.math.BigInteger
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.UUID

enum class ExportColumn(val header: String) {
    PROJECT_ID("project_id"),
    VEHICLE_RECORD_ID("vehicle_record_id"),
    TRACK_ID("track_id"),
    PLATE_TEXT("plate_text"),
    PLATE_TEXT_RAW("plate_text_raw"),
    CONFIDENCE("confidence"),
    REVIEW_STATUS("review_status"),
    FIRST_SEEN_TIMESTAMP("first_seen_timestamp"),
    BEST_FRAME_TIMESTAMP("best_frame_timestamp"),
    LAST_SEEN_TIMESTAMP("last_seen_timestamp"),
    OBSERVATION_COUNT("observation_count"),
    VEHICLE_CLASS("vehicle_class"),
    BEST_VEHICLE_IMAGE("best_vehicle_image"),
    BEST_PLATE_CROP("best_plate_crop"),
    SOURCE_VIDEO_NAME("source_video_name"),
}

object ExportSchema {
    val columns: List<ExportColumn> = Collections.unmodifiableList(ExportColumn.entries)
    val headers: List<String> = Collections.unmodifiableList(columns.map(ExportColumn::header))
}

private val NANOS_PER_SECOND = BigInteger.valueOf(1_000_000_000)

private fun SourceTimestamp.toRoundedNanoseconds(): BigInteger {
    val numerator = BigInteger.valueOf(ticks)
        .multiply(BigInteger.valueOf(timebase.secondsPerTickNumerator))
        .multiply(NANOS_PER_SECOND)
    val denominator = BigInteger.valueOf(timebase.secondsPerTickDenominator)
    val parts = numerator.abs().divideAndRemainder(denominator)
    val roundedMagnitude = if (parts[1].shiftLeft(1) >= denominator) {
        parts[0].add(BigInteger.ONE)
    } else {
        parts[0]
    }
    return if (numerator.signum() < 0) roundedMagnitude.negate() else roundedMagnitude
}

/**
 * Keeps exact source PTS and timebase alongside the ISO-8601 representation.
 * Relative timestamps are elapsed durations; a wall-clock value is emitted only
 * when the source provides a wall-clock start in its metadata.
 */
class ExportTimestamp private constructor(
    val sourceTimestamp: SourceTimestamp,
    private val sourceWallClockStart: Instant?,
) {
    fun toIso8601Value(): String {
        val offsetNanos = sourceTimestamp.toRoundedNanoseconds()
        val wallClockStart = sourceWallClockStart
        if (wallClockStart == null) {
            val sign = if (offsetNanos.signum() < 0) "-" else ""
            val parts = offsetNanos.abs().divideAndRemainder(NANOS_PER_SECOND)
            return "$sign" + "PT${parts[0]}.${parts[1].toString().padStart(9, '0')}S"
        }

        val parts = offsetNanos.divideAndRemainder(NANOS_PER_SECOND)
        val instant = wallClockStart
            .plusSeconds(parts[0].longValueExact())
            .plusNanos(parts[1].longValueExact())
        return DateTimeFormatter.ISO_INSTANT.format(instant)
    }

    override fun toString(): String =
        "ExportTimestamp(sourceTimestamp=$sourceTimestamp, hasSourceWallClockStart=${sourceWallClockStart != null})"

    companion object {
        fun fromSource(timestamp: SourceTimestamp, source: ProjectSource): ExportTimestamp {
            require(timestamp.timebase == source.timebase) {
                "Timestamp timebase must match its source"
            }
            return ExportTimestamp(timestamp, source.metadata.wallClockStart)
        }
    }
}

@JvmInline
value class EvidenceImageId(val value: UUID) {
    override fun toString(): String = value.toString()
}

/**
 * An opaque destination supplied by the platform after an explicit user selection.
 * Implementations must not expose filesystem paths or raw URIs through logs or string forms.
 */
interface UserSelectedDestination

/**
 * Only these image identifiers may be copied to the user-selected evidence folder.
 * Image access is resolved by the owning platform/repository; this contract carries no paths or URIs.
 */
class SelectedEvidenceFolder(
    val destination: UserSelectedDestination,
    imageIds: Set<EvidenceImageId>,
) {
    val imageIds: Set<EvidenceImageId> =
        Collections.unmodifiableSet(LinkedHashSet(imageIds))

    override fun toString(): String =
        "SelectedEvidenceFolder(imageCount=${imageIds.size})"
}

data class ExportRecord(
    val projectId: ProjectId,
    val vehicleRecordId: VehicleResultId,
    val trackId: TrackId,
    val plateText: String?,
    val plateTextRaw: String?,
    val confidence: Double?,
    val reviewStatus: RecognitionStatus,
    val firstSeenTimestamp: ExportTimestamp,
    val bestFrameTimestamp: ExportTimestamp?,
    val lastSeenTimestamp: ExportTimestamp,
    val observationCount: Int,
    val vehicleClass: String?,
    val bestVehicleImage: EvidenceImageId?,
    val bestPlateCrop: EvidenceImageId?,
    val sourceVideoName: String?,
) {
    init {
        require(confidence == null || confidence.isFinite() && confidence in 0.0..1.0) {
            "Confidence must be finite and between 0 and 1"
        }
        require(observationCount >= 0) { "Observation count must not be negative" }
    }

    override fun toString(): String =
        "ExportRecord(projectId=$projectId, vehicleRecordId=$vehicleRecordId, trackId=$trackId, reviewStatus=$reviewStatus)"
}

enum class TabularExportFormat {
    CSV,
    XLSX,
}

class TabularExportRequest(
    val format: TabularExportFormat,
    val destination: UserSelectedDestination,
    records: List<ExportRecord>,
    val evidenceFolder: SelectedEvidenceFolder? = null,
) {
    val records: List<ExportRecord> = Collections.unmodifiableList(records.toList())

    init {
        val selectedEvidence = evidenceFolder?.imageIds.orEmpty()
        require(this.records.all { record ->
            listOfNotNull(record.bestVehicleImage, record.bestPlateCrop)
                .all(selectedEvidence::contains)
        }) {
            "Record image references must be included in the selected evidence set"
        }
    }

    override fun toString(): String =
        "TabularExportRequest(format=$format, recordCount=${records.size}, hasEvidenceFolder=${evidenceFolder != null})"
}

data class TabularExportReceipt(
    val format: TabularExportFormat,
    val exportedRecordCount: Int,
)

/**
 * Design-time boundary only. CSV implementations must emit a UTF-8 BOM; XLSX
 * implementations must produce a valid XLSX document. Neither writer is defined here.
 */
interface TabularExporter {
    val format: TabularExportFormat

    fun export(request: TabularExportRequest): DomainResult<TabularExportReceipt, DomainError>
}
