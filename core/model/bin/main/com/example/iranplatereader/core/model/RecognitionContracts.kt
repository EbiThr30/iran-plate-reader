package com.example.iranplatereader.core.model

data class BoundingBox(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
) {
    init {
        require(left >= 0 && top >= 0) { "Bounding box coordinates must not be negative" }
        require(width >= 0 && height >= 0) { "Bounding box dimensions must not be negative" }
    }
}

data class Detection(
    val boundingBox: BoundingBox,
    val confidence: Float,
    val vehicleClass: VehicleClass,
) {
    init {
        require(confidence.isFinite() && confidence in 0f..1f) {
            "Confidence must be finite and between 0 and 1"
        }
    }
}

data class TrackedObject(
    val localTrackId: String,
    val detection: Detection,
)

data class OcrResult(
    val rawText: String,
    val normalizedText: String?,
    val alternatives: List<String> = emptyList(),
    val confidence: Float,
) {
    init {
        require(confidence.isFinite() && confidence in 0f..1f) {
            "Confidence must be finite and between 0 and 1"
        }
    }
}

data class FusionResult(
    val selectedText: String?,
    val confidence: Float,
    val needsReview: Boolean,
    val disagreement: Boolean,
) {
    init {
        require(confidence.isFinite() && confidence in 0f..1f) {
            "Confidence must be finite and between 0 and 1"
        }
    }
}

data class ExportSession(
    val projectId: ProjectId,
    val records: List<VehicleResult>,
) {
    val recordList: List<VehicleResult> = records.toList()
}

data class ExportResult(
    val fileCount: Int,
    val sizeBytes: Long,
) {
    init {
        require(fileCount >= 0) { "File count must not be negative" }
        require(sizeBytes >= 0) { "Export size must not be negative" }
    }
}

interface Detector {
    fun detect(frame: ByteArray): List<Detection>
}

interface Tracker {
    fun update(frame: ByteArray, detections: List<Detection>): List<TrackedObject>
}

interface Ocr {
    fun recognize(plateCrop: ByteArray): OcrResult
}

interface Fusion {
    fun merge(observations: List<PlateObservation>): FusionResult
}

interface Exporter {
    fun export(session: ExportSession): ExportResult
}
