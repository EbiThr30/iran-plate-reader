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
import java.io.OutputStream
import java.time.Instant
import java.time.format.DateTimeFormatterBuilder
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

object CsvExportContract {
    /** Required initial bytes of a CSV export, returned as a fresh array. */
    val utf8BomBytes: ByteArray
        get() = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
}

private val NANOS_PER_SECOND = BigInteger.valueOf(1_000_000_000)
private val NANOS_PER_MILLISECOND = BigInteger.valueOf(1_000_000)
private val MILLIS_PER_SECOND = BigInteger.valueOf(1_000)
private val MILLIS_INSTANT_FORMATTER = DateTimeFormatterBuilder().appendInstant(3).toFormatter()

private fun SourceTimestamp.toRoundedInstant(anchor: Instant): Instant {
    val timebaseDenominator = BigInteger.valueOf(timebase.secondsPerTickDenominator)
    val anchorNanos = BigInteger.valueOf(anchor.epochSecond)
        .multiply(NANOS_PER_SECOND)
        .add(BigInteger.valueOf(anchor.nano.toLong()))
    val numerator = anchorNanos.multiply(timebaseDenominator)
        .add(
            BigInteger.valueOf(ticks)
                .multiply(BigInteger.valueOf(timebase.secondsPerTickNumerator))
                .multiply(NANOS_PER_SECOND),
        )
    val denominator = timebaseDenominator.multiply(NANOS_PER_MILLISECOND)
    val parts = numerator.divideAndRemainder(denominator)
    var millis = parts[0]
    var remainder = parts[1]
    if (remainder.signum() < 0) {
        millis = millis.subtract(BigInteger.ONE)
        remainder = remainder.add(denominator)
    }
    if (remainder.shiftLeft(1) >= denominator) {
        millis = millis.add(BigInteger.ONE)
    }
    val secondsAndMillis = millis.divideAndRemainder(MILLIS_PER_SECOND)
    return Instant.ofEpochSecond(
        secondsAndMillis[0].longValueExact(),
        secondsAndMillis[1].longValueExact() * 1_000_000,
    )
}

/**
 * Keeps exact source PTS and timebase alongside the ISO-8601 representation.
 * Values are formatted to milliseconds. Relative timestamps use the domain's
 * duration rounding; anchored instants round to the nearest millisecond, with
 * ties toward the later instant. Wall-clock values require a source-provided anchor.
 */
class ExportTimestamp private constructor(
    val sourceTimestamp: SourceTimestamp,
    private val sourceWallClockStart: Instant?,
) {
    fun toIso8601Value(): String {
        val wallClockStart = sourceWallClockStart
        if (wallClockStart == null) {
            return sourceTimestamp.toIso8601Duration()
        }

        return MILLIS_INSTANT_FORMATTER.format(sourceTimestamp.toRoundedInstant(wallClockStart))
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
interface UserSelectedDestination {
    /** Returns null when this selected destination cannot be opened for writing. */
    fun openOutputStream(): OutputStream? = null
}

/** A user-selected folder adapter that creates files under generated relative names. */
interface UserSelectedEvidenceDestination : UserSelectedDestination {
    fun openOutputStream(relativePath: String): OutputStream?
}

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

/**
 * Without an evidence folder, image references remain valid but no images are exported.
 * When a folder is supplied, its selected IDs must cover all referenced images.
 */
class TabularExportRequest(
    val format: TabularExportFormat,
    val destination: UserSelectedDestination,
    records: List<ExportRecord>,
    val evidenceFolder: SelectedEvidenceFolder? = null,
) {
    val records: List<ExportRecord> = Collections.unmodifiableList(records.toList())

    init {
        if (evidenceFolder != null) {
            require(this.records.all { record ->
                listOfNotNull(record.bestVehicleImage, record.bestPlateCrop)
                    .all(evidenceFolder.imageIds::contains)
            }) {
                "Record image references must be included in the selected evidence set"
            }
        }
    }

    override fun toString(): String =
        "TabularExportRequest(format=$format, recordCount=${records.size}, hasEvidenceFolder=${evidenceFolder != null})"
}

data class TabularExportReceipt(
    val format: TabularExportFormat,
    val exportedRecordCount: Int,
    val exportedEvidenceImageCount: Int = 0,
    val failedEvidenceImageIds: List<EvidenceImageId> = emptyList(),
)

/** Writes a tabular export; an empty record list still produces a header-only document. */
interface TabularExporter {
    val format: TabularExportFormat

    fun export(request: TabularExportRequest): DomainResult<TabularExportReceipt, DomainError>
}
