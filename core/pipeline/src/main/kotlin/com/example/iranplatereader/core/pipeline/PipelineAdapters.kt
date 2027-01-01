package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.ocr.PlateParser
import java.math.BigInteger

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
 * box overlap only. Tracks are never merged by similar text. A match must be
 * unique in both directions across a whole frame; ambiguous associations start
 * new tracks rather than accidentally combining two plates' observations.
 * Unseen tracks remain eligible for a short missing-detection gap (1.5 seconds).
 */
class OverlapPlateTracker : VehicleTracker {
    private data class Active(val box: BoundingBox, val lastSeen: SourceTimestamp, val trackId: TrackId)

    private val active = mutableListOf<Active>()

    override fun update(frame: InputFrame, detections: List<Detection>): List<VehicleInFrame> {
        val now = frame.timestamp
        active.removeAll { isStale(it.lastSeen, now) }

        // Snapshot all candidate edges before any assignment. A newly created
        // track cannot be a candidate in its own frame.
        val candidates = detections.map { detection ->
            active.filter { overlaps(it.box, detection.boundingBox) }
        }
        val usage = mutableMapOf<TrackId, Int>()
        candidates.forEach { matches ->
            matches.forEach { match -> usage[match.trackId] = (usage[match.trackId] ?: 0) + 1 }
        }

        // Keep only genuinely unseen old tracks. Competing tracks are retired
        // so an ambiguous overlap cannot later attach to obsolete geometry.
        active.removeAll { it.trackId in usage }
        return detections.mapIndexed { index, detection ->
            val previous = candidates[index].singleOrNull()?.takeIf { usage[it.trackId] == 1 }
            val trackId = previous?.trackId ?: TrackId.newId()
            active += Active(detection.boundingBox, now, trackId)
            VehicleInFrame(trackId, detection)
        }
    }

    private fun overlaps(a: BoundingBox, b: BoundingBox): Boolean =
        minOf(a.left.toLong() + a.width, b.left.toLong() + b.width) > maxOf(a.left, b.left).toLong() &&
            minOf(a.top.toLong() + a.height, b.top.toLong() + b.height) > maxOf(a.top, b.top).toLong()

    private fun isStale(last: SourceTimestamp, now: SourceTimestamp): Boolean {
        if (last.timebase != now.timebase || now.ticks < last.ticks) return true
        // Compare elapsed real source time to 3/2 seconds exactly, regardless
        // of tick units and without overflow near the Long bounds.
        val elapsed = BigInteger.valueOf(now.ticks).subtract(BigInteger.valueOf(last.ticks))
        val twiceElapsed = elapsed.multiply(BigInteger.valueOf(now.timebase.secondsPerTickNumerator))
            .shiftLeft(1)
        val limit = BigInteger.valueOf(now.timebase.secondsPerTickDenominator)
            .multiply(BigInteger.valueOf(3L))
        return twiceElapsed > limit
    }
}
