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
     * Reserved for a future calibrated review policy. It never changes the current always-review
     * behavior and cannot approve or persist a reading.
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
    /** Original OCR strings from this track, retained in timestamp order for review. */
    val alternatives: List<String> = emptyList(),
    /** Zero-based UTF-16 character positions with competing or missing observations. */
    val uncertainCharacterPositions: List<Int> = emptyList(),
    /** True only when the consensus is an eligible, non-rejected normalized OCR reading. */
    val consensusWasObserved: Boolean = false,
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
 * signals are not inferred; when quality is available, each OCR vote is weighted by its product
 * with OCR confidence. The returned confidence is an uncalibrated heuristic, not a
 * probability. The implementation does not merge tracks, rewrite source observations, or
 * approve/persist results. Synthesized consensus strings are never selected. [merge] also
 * suppresses selection whenever character positions are disputed or missing because its legacy
 * result does not carry position-level uncertainty or raw alternatives.
 */
class TemporalFusion(
    private val config: TemporalFusionConfig = TemporalFusionConfig(),
) : Fusion {
    override fun merge(observations: List<PlateObservation>): FusionResult {
        val outcome = fuse(observations.map { TemporalObservation(it) })
        return if (outcome.uncertainCharacterPositions.isNotEmpty()) {
            outcome.result.copy(selectedText = null, confidence = 0f, needsReview = true)
        } else {
            outcome.result
        }
    }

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
                alternatives = emptyList(),
            )
        }

        val ordered = observationCopies.sortedWith(
            compareBy<TemporalObservation> { it.observation.timestamp.ticks }
                .thenBy { it.observation.id.value.toString() },
        )
        val observedReadings = linkedSetOf<String>()
        val rawAlternatives = linkedSetOf<String>()
        val eligible = mutableListOf<Pair<TemporalObservation, Double>>()
        val eligibleReadings = mutableSetOf<String>()

        ordered.forEach { item ->
            val observation = item.observation
            val reading = observation.normalizedOcrText
            if (observation.rawOcrText.isNotBlank()) rawAlternatives += observation.rawOcrText
            if (!reading.isNullOrBlank() && observation.rawOcrText.isNotBlank()) {
                observedReadings += reading
            }

            when {
                observation.status == RecognitionStatus.REJECTED -> Unit
                isEligibleObservation(item) -> {
                    val voteWeight = effectiveWeight(observation.confidence, item.quality)
                    eligible += item to voteWeight
                    eligibleReadings += requireNotNull(reading)
                }
                else -> Unit
            }
        }

        val maxLength = eligible.maxOfOrNull {
            requireNotNull(it.first.observation.normalizedOcrText).length
        } ?: 0
        val consensus = StringBuilder(maxLength)
        val uncertainPositions = mutableListOf<Int>()
        var confidenceTotal = 0.0
        var hasCharacterTie = false

        for (position in 0 until maxLength) {
            val characterWeights = linkedMapOf<Char, Tally>()
            var observationsAtPosition = 0
            eligible.forEach { (item, voteWeight) ->
                val reading = requireNotNull(item.observation.normalizedOcrText)
                if (position < reading.length) {
                    observationsAtPosition++
                    val tally = characterWeights.getOrPut(reading[position]) { Tally() }
                    tally.weight += voteWeight
                    tally.weightedConfidence += voteWeight * item.observation.confidence
                }
            }
            val rankedCharacters = characterWeights.entries.sortedWith(
                compareByDescending<Map.Entry<Char, Tally>> { it.value.weight }
                    .thenBy { it.key },
            )
            val top = rankedCharacters.firstOrNull() ?: continue
            val tied = rankedCharacters.getOrNull(1)?.let { second ->
                kotlin.math.abs(top.value.weight - second.value.weight) <=
                    config.tieTolerance * maxOf(1.0, top.value.weight, second.value.weight)
            } == true
            if (tied) {
                hasCharacterTie = true
            } else {
                consensus.append(top.key)
                val totalPositionWeight = characterWeights.values.sumOf { it.weight }
                if (totalPositionWeight > 0.0) {
                    val support = top.value.weight / totalPositionWeight
                    val meanOcrConfidence = top.value.weightedConfidence / top.value.weight
                    confidenceTotal += support * meanOcrConfidence
                }
            }
            if (tied || characterWeights.size > 1 || observationsAtPosition != eligible.size) {
                uncertainPositions += position
            }
        }

        val consensusText = consensus.toString().takeUnless { hasCharacterTie || it.isEmpty() }
        val consensusWasObserved = consensusText != null && consensusText in eligibleReadings
        val disagreement = observedReadings.size > 1 ||
            uncertainPositions.isNotEmpty() ||
            consensusText != null && !consensusWasObserved
        val confidence = if (!consensusWasObserved || maxLength == 0) 0f else {
            (confidenceTotal / maxLength).toFloat().coerceIn(0f, 1f)
        }
        // These scores and draft thresholds are not calibrated for automatic confirmation.
        val needsReview = true

        val bestPlate = selectBestPlateObservation(ordered)
        return TemporalFusionOutcome(
            trackId = trackId,
            sourceTimebase = timebase,
            result = FusionResult(
                selectedText = consensusText.takeIf { consensusWasObserved },
                confidence = confidence,
                needsReview = needsReview,
                disagreement = disagreement,
            ),
            bestPlateObservationId = bestPlate?.observation?.id,
            bestPlateTimestamp = bestPlate?.observation?.timestamp,
            bestVehicleFrame = selectBestVehicleFrame(frameCopies),
            alternatives = rawAlternatives.toList(),
            uncertainCharacterPositions = uncertainPositions.toList(),
            consensusWasObserved = consensusWasObserved,
        )
    }

    private fun effectiveWeight(confidence: Double, quality: QualitySignals?): Double {
        val qualityScore = quality?.score(config.qualityWeights)
        val hasConfidenceWeight = config.confidenceWeight > 0.0
        val hasQualityWeight = qualityScore != null && config.qualityWeight > 0.0
        val confidenceFactor = config.confidenceWeight / maxOf(1.0, config.confidenceWeight)
        val qualityScale = maxOf(1.0, config.qualityWeight)
        val qualityFactor = config.qualityWeight / qualityScale
        return when {
            hasConfidenceWeight && hasQualityWeight ->
                confidence * confidenceFactor * requireNotNull(qualityScore) * qualityFactor
            hasConfidenceWeight -> confidence * confidenceFactor / qualityScale
            hasQualityWeight -> confidence * requireNotNull(qualityScore) * qualityFactor
            else -> 0.0
        }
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
