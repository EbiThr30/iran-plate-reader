package com.example.iranplatereader.core.database

import com.example.iranplatereader.core.model.ExportFormat
import com.example.iranplatereader.core.model.ExportJob
import com.example.iranplatereader.core.model.ExportJobId
import com.example.iranplatereader.core.model.ExportJobStatus
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.Project
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceMetadata
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import com.example.iranplatereader.core.model.VehicleTrack
import java.time.Instant
import java.util.Base64 as JavaBase64

fun Project.toEntity(): ProjectEntity {
    val wallClock = source.metadata.wallClockStart
    return ProjectEntity(
        id = id.toString(),
        name = name,
        createdAtSeconds = createdAt.epochSecond,
        createdAtNanos = createdAt.nano,
        sourceKind = source.kind.name,
        sourceLocator = source.locator,
        timebaseNumerator = source.timebase.secondsPerTickNumerator,
        timebaseDenominator = source.timebase.secondsPerTickDenominator,
        sourceMetadataFields = MetadataFieldsCodec.encode(source.metadata.fields),
        sourceWallClockSeconds = wallClock?.epochSecond,
        sourceWallClockNanos = wallClock?.nano,
    )
}

fun ProjectEntity.toDomain(): Project {
    val wallClock = optionalInstant(sourceWallClockSeconds, sourceWallClockNanos)
    return Project(
        id = ProjectId.parse(id),
        name = name,
        createdAt = Instant.ofEpochSecond(createdAtSeconds, createdAtNanos.toLong()),
        source = ProjectSource(
            kind = SourceKind.valueOf(sourceKind),
            locator = sourceLocator,
            timebase = SourceTimebase(timebaseNumerator, timebaseDenominator),
            metadata = SourceMetadata(
                fields = MetadataFieldsCodec.decode(sourceMetadataFields),
                wallClockStart = wallClock,
            ),
        ),
    )
}

fun VehicleTrack.toEntity(): VehicleTrackEntity {
    require(firstSeen.timebase == lastSeen.timebase) {
        "Track timestamps must share a timebase"
    }
    return VehicleTrackEntity(
        id = id.toString(),
        projectId = projectId.toString(),
        firstSeenTicks = firstSeen.ticks,
        lastSeenTicks = lastSeen.ticks,
        timebaseNumerator = firstSeen.timebase.secondsPerTickNumerator,
        timebaseDenominator = firstSeen.timebase.secondsPerTickDenominator,
        observationCount = observationCount,
    )
}

fun VehicleTrackEntity.toDomain(): VehicleTrack {
    val timebase = SourceTimebase(timebaseNumerator, timebaseDenominator)
    return VehicleTrack(
        id = TrackId.parse(id),
        projectId = ProjectId.parse(projectId),
        firstSeen = SourceTimestamp(firstSeenTicks, timebase),
        lastSeen = SourceTimestamp(lastSeenTicks, timebase),
        observationCount = observationCount,
    )
}

fun PlateObservation.toEntity() = PlateObservationEntity(
    id = id.toString(),
    trackId = trackId.toString(),
    timestampTicks = timestamp.ticks,
    timebaseNumerator = timestamp.timebase.secondsPerTickNumerator,
    timebaseDenominator = timestamp.timebase.secondsPerTickDenominator,
    rawOcrText = rawOcrText,
    normalizedOcrText = normalizedOcrText,
    confidence = confidence,
    status = status.wireValue,
)

fun PlateObservationEntity.toDomain() = PlateObservation(
    id = ObservationId.parse(id),
    trackId = TrackId.parse(trackId),
    timestamp = SourceTimestamp(
        timestampTicks,
        SourceTimebase(timebaseNumerator, timebaseDenominator),
    ),
    rawOcrText = rawOcrText,
    normalizedOcrText = normalizedOcrText,
    confidence = confidence,
    status = RecognitionStatus.entries.single { it.wireValue == status },
)

fun VehicleResult.toEntity() = VehicleResultEntity(
    id = id.toString(),
    trackId = trackId.toString(),
    selectedObservationId = selectedObservationId?.toString(),
    originalOcrText = originalOcrText,
    normalizedOcrText = normalizedOcrText,
    plateText = plateText,
    confidence = confidence,
    status = status.wireValue,
    reviewedAtSeconds = reviewedAt?.epochSecond,
    reviewedAtNanos = reviewedAt?.nano,
    violation = violation,
    address = address,
    gps_lat = gpsLat,
    gps_lon = gpsLon,
    frameImageId = frameImageId,
    cropImageId = cropImageId,
    bboxX1 = evidenceBox?.x1,
    bboxY1 = evidenceBox?.y1,
    bboxX2 = evidenceBox?.x2,
    bboxY2 = evidenceBox?.y2,
)

fun VehicleResultEntity.toDomain() = VehicleResult(
    id = VehicleResultId.parse(id),
    trackId = TrackId.parse(trackId),
    selectedObservationId = selectedObservationId?.let(ObservationId::parse),
    originalOcrText = originalOcrText,
    normalizedOcrText = normalizedOcrText,
    plateText = plateText,
    confidence = confidence,
    status = RecognitionStatus.entries.single { it.wireValue == status },
    reviewedAt = optionalInstant(reviewedAtSeconds, reviewedAtNanos),
    violation = violation,
    address = address,
    gpsLat = gps_lat,
    gpsLon = gps_lon,
    frameImageId = frameImageId,
    cropImageId = cropImageId,
    evidenceBox = evidenceBox(),
)

private fun optionalInstant(seconds: Long?, nanos: Int?): Instant? {
    require((seconds == null) == (nanos == null)) { "Incomplete stored instant" }
    if (seconds == null) return null
    requireNotNull(nanos)
    require(nanos in 0..999_999_999) { "Invalid stored instant nanoseconds" }
    return Instant.ofEpochSecond(seconds, nanos.toLong())
}

fun ExportJob.toEntity() = ExportJobEntity(
    id = id.toString(),
    projectId = projectId.toString(),
    format = format.name,
    status = status.name,
    createdAtSeconds = createdAt.epochSecond,
    createdAtNanos = createdAt.nano,
    destinationUri = destinationUri,
)

fun ExportJobEntity.toDomain() = ExportJob(
    id = ExportJobId.parse(id),
    projectId = ProjectId.parse(projectId),
    format = ExportFormat.valueOf(format),
    status = ExportJobStatus.valueOf(status),
    createdAt = Instant.ofEpochSecond(createdAtSeconds, createdAtNanos.toLong()),
    destinationUri = destinationUri,
)

private object MetadataFieldsCodec {
    private val encoder = JavaBase64.getUrlEncoder().withoutPadding()
    private val decoder = JavaBase64.getUrlDecoder()

    fun encode(fields: Map<String, String>): String =
        fields.entries.sortedBy { it.key }.joinToString("\n") { (key, value) ->
            "${encodeText(key)}:${encodeText(value)}"
        }

    fun decode(encoded: String): Map<String, String> {
        if (encoded.isEmpty()) return emptyMap()
        return encoded.split('\n').associate { entry ->
            val separator = entry.indexOf(':')
            require(separator >= 0) { "Invalid source metadata encoding" }
            val key = decodeText(entry.substring(0, separator))
            val value = decodeText(entry.substring(separator + 1))
            require(key.isNotBlank()) { "Metadata keys must not be blank" }
            key to value
        }
    }

    private fun encodeText(value: String): String =
        encoder.encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeText(value: String): String =
        decoder.decode(value).toString(Charsets.UTF_8)
}
