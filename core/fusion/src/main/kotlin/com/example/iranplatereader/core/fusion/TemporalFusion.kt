package com.example.iranplatereader.core.fusion

import com.example.iranplatereader.core.model.Fusion
import com.example.iranplatereader.core.model.FusionResult
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import java.util.UUID

/**
 * Optional, normalized image-quality signals. Every supplied value must be in `0.0..1.0`, with
 * higher values meaning better quality (including blur, occlusion, and perspective).
 */
data class QualitySignals(
    val sharpness: Double? = null,
    val size: Double? = null,
    val blur: Double? = null,
    val exposure: Double? = null,
    val occlusion: Double? = null,
    val perspective: Double? = null,
) {
    init {
        listOf(sharpness, size, blur, exposure, occlusion, perspective)
            .filterNotNull()
            .forEach { value ->
                require(value.isFinite() && value in 0.0..1.0) {
                    "Quality signals must be finite and between 0 and 1"
                }
            }
    }

    internal fun score(weights: QualityWeights): Double? {
        val weightedValues = listOf(
            sharpness to weights.sharpness,
            size to weights.size,
            blur to weights.blur,
            exposure to weights.exposure,
            occlusion to weights.occlusion,
            perspective to weights.perspective,
        )
        val available = weightedValues.filter { (value, weight) -> value != null && weight > 0.0 }
        val totalWeight = available.sumOf { it.second }
        if (totalWeight == 0.0) return null
        return available.sumOf { (value, weight) -> requireNotNull(value) * weight } / totalWeight
    }
}

data class QualityWeights(
    val sharpness: Double = 1.0,
    val size: Double = 1.0,
    val blur: Double = 1.0,
    val exposure: Double = 1.0,
    val occlusion: Double = 1.0,
    val perspective: Double = 1.0,
) {
    init {
        val weights = listOf(sharpness, size, blur, exposure, occlusion, perspective)
        weights.forEach { weight ->
            require(weight.isFinite() && weight >= 0.0) {
                "Quality weights must be finite and non-negative"
            }
        }
        require(weights.sum().isFinite()) { "Total quality weight must be finite" }
    }
}

data class TemporalFusionConfig(
    val confidenceWeight: Double = 1.0,
    val qualityWeight: Double = 1.0,
    val qualityWeights: QualityWeights = QualityWeights(),
    /**
     * This controls only the draft [FusionResult.needsReview] label. It never approves or
     * persists a reading. A missing threshold keeps every result in review by default.
     */
    val draftReviewThreshold: Double? = null,
    val tieTolerance: Double = 1e-12,
) {
    init {
        require(confidenceWeight.isFinite() && confidenceWeight >= 0.0) {
            "Confidence weight must be finite and non-negative"
        }
        require(qualityWeight.isFinite() && qualityWeight >= 0.0) {
            "Quality weight must be finite and non-negative"
        }
        require((confidenceWeight + qualityWeight).isFinite()) {
            "Total fusion weight must be finite"
        }
        require(confidenceWeight > 0.0 || qualityWeight > 0.0) {
            "At least one fusion weight must be positive"
        }
        require(
            draftReviewThreshold == null ||
                draftReviewThreshold.isFinite() && draftReviewThreshold in 0.0..1.0,
        ) {
            "Draft review threshold must be finite and between 0 and 1"
        }
        require(tieTolerance.isFinite() && tieTolerance >= 0.0) {
            "Tie tolerance must be finite and non-negative"
        }
    }
}

data class TemporalObservation(
    val observation: PlateObservation,
    val quality: QualitySignals? = null,
)

/**
 * A caller-supplied vehicle-frame reference and its explicitly measured quality. It contains no
 * path or URI; references are returned only when selected from this input.
 */
data class VehicleFrameEvidence(
    val trackId: TrackId,
    val timestamp: SourceTimestamp,
    val evidenceId: UUID,
    val quality: QualitySignals,
)

data class VehicleFrameSelection(
    val evidenceId: UUID,
    val timestamp: SourceTimestamp,
)

data class TemporalFusionOutcome(
    val trackId: TrackId?,
    val sourceTimebase: SourceTimebase?,
    val result: FusionResult,
    /** The observation ID identifies a source observation, not a crop path or image ID. */
    val bestPlateObservationId: ObservationId?,
    val bestPlateTimestamp: SourceTimestamp?,
    val bestVehicleFrame: VehicleFrameSelection?,
) {
    override fun toString(): String =
        "TemporalFusionOutcome(hasTrack=${trackId != null}, " +
            "hasSourceTimebase=${sourceTimebase != null}, " +
            "needsReview=${result.needsReview}, disagreement=${result.disagreement}, " +
            "hasBestPlateObservation=${bestPlateObservationId != null}, " +
            "hasBestVehicleFrame=${bestVehicleFrame != null})"
}

/**
 * Deterministic voting for exactly one track and one source timebase.
 *
 * [PlateObservation] currently exposes OCR confidence and timestamps, but no crop reference,
 * vehicle-frame reference, or image-quality measurements. In that case voting uses confidence
 * alone. Best-plate selection is independent of the winning OCR vote and can therefore reference
 * an observation with a different reading; it considers only observations eligible to vote.
 * It returns an observation ID for caller-side crop lookup, not a crop ID. A best vehicle frame
 * is returned only when the caller supplies explicit frame evidence and quality, and the caller
 * remains responsible for associating that evidence with the correct track and time span.
 *
 * Track-local timestamps must use exactly equal [SourceTimebase] representations; equivalent
 * rates expressed by different numerator/denominator pairs are not compared. Missing quality
 * signals are not inferred. The returned confidence is an uncalibrated heuristic, not a
 * probability. The implementation does not merge tracks, rewrite source observations, or
 * approve/persist results.
 */
class TemporalFusion(
    private val config: TemporalFusionConfig = TemporalFusionConfig(),
) : Fusion {
    override fun merge(observations: List<PlateObservation>): FusionResult =
        fuse(observations.map { TemporalObservation(it) }).result

    fun fuse(
        observations: List<TemporalObservation>,
        vehicleFrames: List<VehicleFrameEvidence> = emptyList(),
    ): TemporalFusionOutcome {
        val observationCopies = observations.toList()
        val frameCopies = vehicleFrames.toList()
        val trackIds = observationCopies.map { it.observation.trackId } +
            frameCopies.map { it.trackId }
        val timebases = observationCopies.map { it.observation.timestamp.timebase } +
            frameCopies.map { it.timestamp.timebase }

        require(trackIds.distinct().size <= 1) {
            "Temporal fusion accepts observations from one track only"
        }
        require(timebases.distinct().size <= 1) {
            "Temporal fusion accepts one source timebase only"
        }
        require(
            observationCopies.map { it.observation.id }.distinct().size == observationCopies.size,
        ) {
            "Temporal fusion observations must have unique IDs"
        }
        require(frameCopies.map { it.evidenceId }.distinct().size == frameCopies.size) {
            "Vehicle frame evidence IDs must be unique"
        }

        val trackId = trackIds.firstOrNull()
        val timebase = timebases.firstOrNull()
        if (observationCopies.isEmpty()) {
            return TemporalFusionOutcome(
                trackId = trackId,
                sourceTimebase = timebase,
                result = FusionResult(null, 0f, true, false),
                bestPlateObservationId = null,
                bestPlateTimestamp = null,
                bestVehicleFrame = selectBestVehicleFrame(frameCopies),
            )
        }

        val ordered = observationCopies.sortedWith(
            compareBy<TemporalObservation> { it.observation.timestamp.ticks }
                .thenBy { it.observation.id.value.toString() },
        )
        val tallies = linkedMapOf<String, Tally>()
        var invalidOrRejectedInput = false
        val observedReadings = linkedSetOf<String>()

        ordered.forEach { item ->
            val observation = item.observation
            val reading = observation.normalizedOcrText
            if (reading.isNullOrBlank() || observation.rawOcrText.isBlank()) {
                invalidOrRejectedInput = true
            } else {
                observedReadings += reading
            }

            when {
                observation.status == RecognitionStatus.REJECTED -> {
                    invalidOrRejectedInput = true
                }
                isEligibleObservation(item) -> {
                    val voteWeight = effectiveWeight(observation.confidence, item.quality)
                    val tally = tallies.getOrPut(requireNotNull(reading)) { Tally() }
                    tally.weight += voteWeight
                    tally.weightedConfidence += voteWeight * observation.confidence
                }
                else -> {
                    invalidOrRejectedInput = true
                }
            }
        }

        val totalWeight = tallies.values.sumOf { it.weight }
        val ranking = tallies.entries.sortedWith(
            compareByDescending<Map.Entry<String, Tally>> { it.value.weight }
                .thenBy { it.key },
        )
        val top = ranking.firstOrNull()
        val tied = top != null && ranking.getOrNull(1)?.let { second ->
            kotlin.math.abs(top.value.weight - second.value.weight) <=
                config.tieTolerance * maxOf(1.0, top.value.weight, second.value.weight)
        } == true
        val selected = top?.takeUnless { tied }
        val disagreement = observedReadings.size > 1
        val confidence = if (selected == null || totalWeight <= 0.0) {
            0f
        } else {
            val support = selected.value.weight / totalWeight
            val meanOcrConfidence = selected.value.weightedConfidence / selected.value.weight
            (support * meanOcrConfidence).toFloat().coerceIn(0f, 1f)
        }
        val needsReview = selected == null ||
            disagreement ||
            invalidOrRejectedInput ||
            config.draftReviewThreshold == null ||
            confidence.toDouble() < requireNotNull(config.draftReviewThreshold)

        val bestPlate = selectBestPlateObservation(ordered)
        return TemporalFusionOutcome(
            trackId = trackId,
            sourceTimebase = timebase,
            result = FusionResult(
                selectedText = selected?.key,
                confidence = confidence,
                needsReview = needsReview,
                disagreement = disagreement,
            ),
            bestPlateObservationId = bestPlate?.observation?.id,
            bestPlateTimestamp = bestPlate?.observation?.timestamp,
            bestVehicleFrame = selectBestVehicleFrame(frameCopies),
        )
    }

    private fun effectiveWeight(confidence: Double, quality: QualitySignals?): Double {
        val qualityScore = quality?.score(config.qualityWeights)
        var weightedTotal = confidence * config.confidenceWeight
        var availableWeight = config.confidenceWeight
        if (qualityScore != null && config.qualityWeight > 0.0) {
            weightedTotal += qualityScore * config.qualityWeight
            availableWeight += config.qualityWeight
        }
        return if (availableWeight == 0.0) 0.0 else weightedTotal / availableWeight
    }

    private fun isEligibleObservation(item: TemporalObservation): Boolean {
        val observation = item.observation
        return observation.status != RecognitionStatus.REJECTED &&
            !observation.normalizedOcrText.isNullOrBlank() &&
            observation.rawOcrText.isNotBlank() &&
            effectiveWeight(observation.confidence, item.quality) > 0.0
    }

    private fun selectBestPlateObservation(
        observations: List<TemporalObservation>,
    ): TemporalObservation? {
        val ranked = observations
            .filter(::isEligibleObservation)
            .map { it to effectiveWeight(it.observation.confidence, it.quality) }
            .sortedWith(
                compareByDescending<Pair<TemporalObservation, Double>> { it.second }
                    .thenBy { it.first.observation.timestamp.ticks }
                    .thenBy { it.first.observation.id.value.toString() },
            )
        val best = ranked.firstOrNull() ?: return null
        val second = ranked.getOrNull(1) ?: return best.first
        val tied = kotlin.math.abs(best.second - second.second) <=
            config.tieTolerance * maxOf(1.0, best.second, second.second)
        return best.first.takeUnless { tied }
    }

    private fun selectBestVehicleFrame(
        vehicleFrames: List<VehicleFrameEvidence>,
    ): VehicleFrameSelection? {
        val ranked = vehicleFrames.mapNotNull { frame ->
            frame.quality.score(config.qualityWeights)?.let { score -> frame to score }
        }.sortedWith(
            compareByDescending<Pair<VehicleFrameEvidence, Double>> { it.second }
                .thenBy { it.first.timestamp.ticks }
                .thenBy { it.first.evidenceId.toString() },
        )
        val best = ranked.firstOrNull() ?: return null
        val second = ranked.getOrNull(1) ?: return best.first.toSelection()
        val tied = kotlin.math.abs(best.second - second.second) <=
            config.tieTolerance * maxOf(1.0, best.second, second.second)
        return best.first.takeUnless { tied }?.toSelection()
    }

    private fun VehicleFrameEvidence.toSelection() =
        VehicleFrameSelection(evidenceId = evidenceId, timestamp = timestamp)

    private data class Tally(
        var weight: Double = 0.0,
        var weightedConfidence: Double = 0.0,
    )
}
