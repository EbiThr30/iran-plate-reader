package com.example.iranplatereader.core.model

import java.time.Instant

enum class SourceKind {
    VIDEO_FILE,
    LIVE_CAMERA,
}

enum class VehicleClass {
    CAR,
    MOTORCYCLE,
    BUS,
    TRUCK,
    OTHER,
}

data class ProjectSource(
    val kind: SourceKind,
    val locator: String?,
    val timebase: SourceTimebase,
    val metadata: SourceMetadata = SourceMetadata(),
) {
    init {
        require(locator == null || locator.isNotBlank()) { "Source locator must not be blank" }
        require(kind != SourceKind.VIDEO_FILE || locator != null) {
            "A video file source requires a locator"
        }
    }

    override fun toString(): String =
        "ProjectSource(kind=$kind, timebase=$timebase, metadata=$metadata)"
}

data class Project(
    val id: ProjectId,
    val name: String,
    val createdAt: Instant,
    val source: ProjectSource,
) {
    init {
        require(name.isNotBlank()) { "Project name must not be blank" }
    }

    override fun toString(): String =
        "Project(id=$id, sourceKind=${source.kind}, createdAt=$createdAt)"
}

data class VehicleTrack(
    val id: TrackId,
    val projectId: ProjectId,
    val firstSeen: SourceTimestamp,
    val lastSeen: SourceTimestamp,
    val observationCount: Int,
) {
    init {
        require(firstSeen.timebase == lastSeen.timebase) { "Track timestamps must share a timebase" }
        require(firstSeen.ticks <= lastSeen.ticks) { "Track firstSeen must not follow lastSeen" }
        require(observationCount >= 0) { "Observation count must not be negative" }
    }

    override fun toString(): String =
        "VehicleTrack(id=$id, projectId=$projectId, observationCount=$observationCount)"
}

enum class RecognitionStatus(val wireValue: String) {
    AUTO_CONFIRMED("auto_confirmed"),
    NEEDS_REVIEW("needs_review"),
    HUMAN_CONFIRMED("human_confirmed"),
    REJECTED("rejected"),
}

data class PlateObservation(
    val id: ObservationId,
    val trackId: TrackId,
    val timestamp: SourceTimestamp,
    val rawOcrText: String,
    val normalizedOcrText: String?,
    val confidence: Double,
    val status: RecognitionStatus,
) {
    init {
        require(confidence.isFinite() && confidence in 0.0..1.0) {
            "Confidence must be finite and between 0 and 1"
        }
    }

    override fun toString(): String =
        "PlateObservation(id=$id, trackId=$trackId, timestamp=$timestamp, confidence=$confidence, status=$status)"
}

/** Bounds of the selected evidence crop, relative to its full-frame image.
 * Legacy or missing coordinate provenance is represented by a null box.
 */
data class NormalizedEvidenceBox(
    val x1: Double,
    val y1: Double,
    val x2: Double,
    val y2: Double,
) {
    init {
        require(listOf(x1, y1, x2, y2).all { it.isFinite() && it in 0.0..1.0 })
        require(x1 < x2 && y1 < y2)
    }
}

data class VehicleResult(
    val id: VehicleResultId,
    val trackId: TrackId,
    val selectedObservationId: ObservationId?,
    val originalOcrText: String?,
    val normalizedOcrText: String?,
    val plateText: String?,
    val confidence: Double?,
    val status: RecognitionStatus,
    val reviewedAt: Instant? = null,
    val violation: String? = null,
    val address: String? = null,
    val gpsLat: Double? = null,
    val gpsLon: Double? = null,
    // Opaque stored links. A missing role must survive a round trip as null.
    val frameImageId: String? = null,
    val cropImageId: String? = null,
    val evidenceBox: NormalizedEvidenceBox? = null,
) {
    init {
        require(confidence == null || confidence.isFinite() && confidence in 0.0..1.0) {
            "Confidence must be finite and between 0 and 1"
        }
        require(status != RecognitionStatus.AUTO_CONFIRMED ||
            confidence != null && confidence >= 0.7) {
            "AUTO_CONFIRMED requires confidence of at least 0.7"
        }
    }

    override fun toString(): String =
        "VehicleResult(id=$id, trackId=$trackId, status=$status, confidence=$confidence)"
}

enum class ExportFormat {
    CSV,
    XLSX,
    ZIP,
}

enum class ExportJobStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class ExportJob(
    val id: ExportJobId,
    val projectId: ProjectId,
    val format: ExportFormat,
    val status: ExportJobStatus,
    val createdAt: Instant,
    val destinationUri: String? = null,
) {
    init {
        require(destinationUri == null || destinationUri.isNotBlank()) {
            "Destination URI must not be blank"
        }
    }

    override fun toString(): String =
        "ExportJob(id=$id, projectId=$projectId, format=$format, status=$status)"
}
