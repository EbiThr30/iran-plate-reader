package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleClass
import com.example.iranplatereader.core.ocr.PlateParser
import java.util.UUID

/**
 * Builds a [RecognitionPipeline] from caller-supplied stage implementations.
 *
 * The shipped on-device model is single-stage: it detects plates and glyphs but
 * not whole vehicles. [ModelBackedPipelineFactory] therefore synthesizes one
 * vehicle detection per plate and tracks plates by box overlap. It never claims
 * a vehicle extent the model did not measure, and never merges tracks by text.
 */
class ModelBackedPipelineFactory(
    private val detectPlates: (InputFrame) -> List<Detection>,
    private val detectAndCrop: PlateDetectorCropper,
    private val recognize: PlateRecognizer,
    private val validator: PlateParser,
    private val limits: PipelineLimits = PipelineLimits(),
) {
    fun create(
        projectId: ProjectId,
        source: ProjectSource,
        quality: QualityAssessor,
        tracker: VehicleTracker = OverlapPlateTracker(),
    ): RecognitionPipeline = RecognitionPipeline(
        projectId = projectId,
        source = source,
        quality = quality,
        detector = VehicleDetector { frame -> detectPlates(frame) },
        tracker = tracker,
        plateDetector = detectAndCrop,
        recognizer = recognize,
        validator = validator,
        limits = limits,
    )
}

/**
 * Assigns a stable [TrackId] to each plate detection across frames by bounding
 * box overlap only. Tracks are never merged by similar text. Stale tracks are
 * dropped after [STALE_TICKS]; within one frame each detection gets a distinct
 * track and each track appears at most once.
 */
class OverlapPlateTracker : VehicleTracker {
    private data class Active(var box: BoundingBox, var lastSeen: Long, val trackId: TrackId)

    private val active = mutableListOf<Active>()

    override fun update(frame: InputFrame, detections: List<Detection>): List<VehicleInFrame> {
        val now = frame.timestamp.ticks
        active.removeAll { now - it.lastSeen > STALE_TICKS || now < it.lastSeen }
        val used = mutableSetOf<TrackId>()
        val result = mutableListOf<VehicleInFrame>()
        for (detection in detections) {
            val match = active
                .filter { it.trackId !in used && overlaps(it.box, detection.boundingBox) }
                .maxByOrNull { overlapArea(it.box, detection.boundingBox) }
            val trackId = match?.trackId ?: TrackId.newId()
            if (match == null) {
                active += Active(detection.boundingBox, now, trackId)
            } else {
                match.box = detection.boundingBox
                match.lastSeen = now
            }
            used += trackId
            result += VehicleInFrame(trackId, detection)
        }
        if (detections.isNotEmpty()) {
            active.removeAll { it.trackId !in used }
        }
        return result
    }

    private fun overlaps(a: BoundingBox, b: BoundingBox): Boolean = overlapArea(a, b) > 0

    private fun overlapArea(a: BoundingBox, b: BoundingBox): Long {
        val left = maxOf(a.left, b.left)
        val top = maxOf(a.top, b.top)
        val right = minOf(a.left + a.width, b.left + b.width)
        val bottom = minOf(a.top + a.height, b.top + b.height)
        val w = right - left
        val h = bottom - top
        return if (w > 0 && h > 0) w.toLong() * h else 0L
    }

    private companion object {
        // ~1.5 s at the 1_000_000 ticks-per-second timebase used by media frames.
        const val STALE_TICKS = 1_500_000L
    }
}
