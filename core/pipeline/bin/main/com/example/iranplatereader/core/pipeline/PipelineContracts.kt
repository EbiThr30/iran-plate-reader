package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.fusion.QualitySignals
import com.example.iranplatereader.core.fusion.TemporalFusionOutcome
import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.ocr.PlateParseResult
import java.util.Collections
import java.util.UUID

/** Opaque pixels/encoded image data; adapters must agree on [format]. */
class ImageData(bytes: ByteArray, val width: Int, val height: Int, val format: String) {
    private val content = bytes.copyOf()
    val bytes: ByteArray get() = content.copyOf()

    init {
        require(width > 0 && height > 0 && format.isNotBlank() && format.length <= 128)
    }

    override fun toString(): String = "ImageData(width=$width, height=$height, format=$format)"
}

data class InputFrame(
    val id: UUID,
    val projectId: ProjectId,
    val source: ProjectSource,
    val timestamp: SourceTimestamp,
    val image: ImageData,
) {
    override fun toString(): String = "InputFrame(id=$id, projectId=$projectId, timestamp=$timestamp)"
}

data class VehicleInFrame(val trackId: TrackId, val detection: Detection)

/** A crop ID identifies the actual supplied crop, not its observation or source frame. */
data class PlateCrop(val id: UUID, val bounds: BoundingBox, val image: ImageData)

data class ImageMetadata(val width: Int, val height: Int, val format: String)

data class FrameReference(
    val id: UUID,
    val projectId: ProjectId,
    val source: ProjectSource,
    val timestamp: SourceTimestamp,
    val image: ImageMetadata,
)

data class CropReference(val id: UUID, val bounds: BoundingBox, val image: ImageMetadata)

fun interface QualityAssessor {
    fun assess(image: ImageData): QualitySignals
}

fun interface VehicleDetector {
    fun detect(frame: InputFrame): List<Detection>
}

/** Implementations must keep IDs stable and distinct within a pipeline session. */
fun interface VehicleTracker {
    fun update(frame: InputFrame, detections: List<Detection>): List<VehicleInFrame>
}

fun interface PlateDetectorCropper {
    fun detectAndCrop(frame: InputFrame, vehicle: VehicleInFrame): List<PlateCrop>
}

/** Null means no reading; it must not be replaced by invented text. */
fun interface PlateRecognizer {
    fun recognize(crop: PlateCrop): OcrResult?
}

data class VehicleEvidence(
    val frame: FrameReference,
    val vehicle: VehicleInFrame,
    val quality: QualitySignals,
)

class PlateEvidence(
    val frameId: UUID,
    val crop: CropReference,
    val quality: QualitySignals,
    val ocr: OcrResult?,
    val validation: PlateParseResult?,
    val observation: PlateObservation?,
) {
    override fun toString(): String =
        "PlateEvidence(frameId=$frameId, cropId=${crop.id}, hasObservation=${observation != null})"
}

data class BestEvidence(
    val vehicleFrameId: UUID?,
    val plateObservationId: ObservationId?,
    val plateCropId: UUID?,
)

fun interface TrackFusion {
    fun fuse(plates: List<PlateEvidence>): TemporalFusionOutcome
}

fun interface BestEvidenceSelector {
    fun select(vehicles: List<VehicleEvidence>, plates: List<PlateEvidence>): BestEvidence
}

class TrackSnapshot(
    val trackId: TrackId,
    vehicles: List<VehicleEvidence>,
    plates: List<PlateEvidence>,
    val fusion: TemporalFusionOutcome,
    val bestEvidence: BestEvidence,
) {
    val vehicles: List<VehicleEvidence> = Collections.unmodifiableList(vehicles.toList())
    val plates: List<PlateEvidence> = Collections.unmodifiableList(plates.toList())

    override fun toString(): String =
        "TrackSnapshot(trackId=$trackId, vehicles=${vehicles.size}, plates=${plates.size})"
}
