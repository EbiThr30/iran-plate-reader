package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.ocr.PlateParser
import java.util.Collections
import java.util.UUID

data class PipelineLimits(
    val maxFrames: Int = 1_000,
    val maxTracks: Int = 100,
    val maxCrops: Int = 2_000,
    val maxOcrAlternatives: Int = 16,
    val maxOcrTextLength: Int = 1_024,
) {
    init {
        require(maxFrames > 0 && maxTracks > 0 && maxCrops > 0 &&
            maxOcrAlternatives >= 0 && maxOcrTextLength > 0)
    }
}

class PipelineCapacityException(message: String) : IllegalStateException(message)

/**
 * One serial, in-memory session for one source. Tracker IDs must never be reused within it.
 * The caller owns lifecycle and image persistence; evidence IDs must be resolved externally.
 * Only bounded metadata, not image bytes, is retained. Adapters must not retain image data here.
 * After a stage throws, discard the session: stateful stages cannot be rolled back.
 */
class RecognitionPipeline(
    private val projectId: ProjectId,
    private val source: ProjectSource,
    private val quality: QualityAssessor,
    private val detector: VehicleDetector,
    private val tracker: VehicleTracker,
    private val plateDetector: PlateDetectorCropper,
    private val recognizer: PlateRecognizer,
    private val validator: PlateParser,
    private val fusion: TrackFusion = TemporalTrackFusion(),
    private val bestEvidenceSelector: BestEvidenceSelector = TemporalBestEvidenceSelector(),
    private val limits: PipelineLimits = PipelineLimits(),
) {
    private val histories = linkedMapOf<TrackId, TrackSnapshot>()
    private val frameIds = mutableSetOf<UUID>()
    private val cropIds = mutableSetOf<UUID>()
    private var lastTicks: Long? = null
    private var failed = false

    /** Returns updated tracks only, including tracks with no plate or OCR result. */
    fun process(frame: InputFrame): List<TrackSnapshot> {
        check(!failed) { "A failed pipeline session must be discarded" }
        require(frame.projectId == projectId && frame.source == source) { "Wrong source" }
        require(frame.timestamp.timebase == source.timebase) { "Wrong source timebase" }
        require(lastTicks == null || frame.timestamp.ticks >= requireNotNull(lastTicks)) {
            "Frames must be in source timestamp order"
        }
        require(frame.id !in frameIds) { "Frame IDs must be unique within a session" }

        try {
            if (frameIds.size >= limits.maxFrames) {
                throw PipelineCapacityException("Frame limit reached")
            }
            val frameQuality = quality.assess(frame.image)
            val detections = detector.detect(frame).toList()
            detections.forEach { requireWithin(it.boundingBox, frame.image) }
            val vehicles = tracker.update(frame, detections).toList()
            require(vehicles.map { it.trackId }.distinct().size == vehicles.size) {
                "A track may appear only once in a frame"
            }
            require(vehicles.all { it.detection in detections }) {
                "Tracker results must refer to detections from this frame"
            }
            val newTrackCount = vehicles.count { it.trackId !in histories }
            if (histories.size.toLong() + newTrackCount > limits.maxTracks) {
                throw PipelineCapacityException("Track limit reached")
            }
            val newCropIds = mutableSetOf<UUID>()
            val frameReference = FrameReference(
                frame.id, projectId, source, frame.timestamp, frame.image.metadata(),
            )
            val updates = vehicles.map { vehicle ->
                val old = histories[vehicle.trackId]
                val vehicleEvidence = VehicleEvidence(frameReference, vehicle, frameQuality)
                val crops = plateDetector.detectAndCrop(frame, vehicle)
                if (cropIds.size.toLong() + newCropIds.size + crops.size > limits.maxCrops) {
                    throw PipelineCapacityException("Crop limit reached")
                }
                val newPlates = crops.map { crop ->
                    requireWithin(crop.bounds, frame.image)
                    require(crop.id !in cropIds && newCropIds.add(crop.id)) {
                        "Crop IDs must be unique within a session"
                    }
                    val cropQuality = quality.assess(crop.image)
                    val ocr = recognizer.recognize(crop)?.let {
                        if (it.alternatives.size > limits.maxOcrAlternatives ||
                            it.rawText.length > limits.maxOcrTextLength ||
                            (it.normalizedText?.length ?: 0) > limits.maxOcrTextLength ||
                            it.alternatives.any { alternative ->
                                alternative.length > limits.maxOcrTextLength
                            }
                        ) {
                            throw PipelineCapacityException("OCR result limit reached")
                        }
                        it.copy(alternatives = Collections.unmodifiableList(it.alternatives.toList()))
                    }
                    val validation = ocr?.let(validator::parse)
                    val observation = ocr?.let {
                        PlateObservation(
                            id = ObservationId.newId(),
                            trackId = vehicle.trackId,
                            timestamp = frame.timestamp,
                            rawOcrText = it.rawText,
                            normalizedOcrText = validation?.primary?.normalizedText
                                ?.takeIf { text -> text.isNotBlank() },
                            confidence = it.confidence.toDouble(),
                            status = RecognitionStatus.NEEDS_REVIEW,
                        )
                    }
                    PlateEvidence(
                        frame.id,
                        CropReference(crop.id, crop.bounds, crop.image.metadata()),
                        cropQuality, ocr, validation, observation,
                    )
                }
                val allVehicles = old?.vehicles.orEmpty() + vehicleEvidence
                val allPlates = old?.plates.orEmpty() + newPlates
                val outcome = preserveAlternativeUncertainty(fusion.fuse(allPlates), allPlates)
                val selection = bestEvidenceSelector.select(allVehicles, allPlates)
                validateOutcome(vehicle.trackId, allVehicles, allPlates, outcome, selection)
                TrackSnapshot(vehicle.trackId, allVehicles, allPlates, outcome, selection)
            }
            updates.forEach { histories[it.trackId] = it }
            frameIds.add(frame.id)
            cropIds.addAll(newCropIds)
            lastTicks = frame.timestamp.ticks
            return updates
        } catch (failure: Exception) {
            failed = true
            throw failure
        }
    }

    private fun ImageData.metadata() = ImageMetadata(width, height, format)

    private fun preserveAlternativeUncertainty(
        outcome: com.example.iranplatereader.core.fusion.TemporalFusionOutcome,
        plates: List<PlateEvidence>,
    ): com.example.iranplatereader.core.fusion.TemporalFusionOutcome {
        val uncertain = outcome.uncertainCharacterPositions.toMutableSet()
        var conflictingAlternative = false
        plates.forEach { plate ->
            val parsed = plate.validation ?: return@forEach
            val primary = parsed.primary.normalizedText
            parsed.alternatives.forEach { alternative ->
                val candidate = alternative.normalizedText
                if (candidate != primary) {
                    conflictingAlternative = true
                    for (index in 0 until maxOf(primary.length, candidate.length)) {
                        if (primary.getOrNull(index) != candidate.getOrNull(index)) uncertain.add(index)
                    }
                }
            }
        }
        val rawAlternatives = plates.flatMap { plate ->
            plate.ocr?.let { listOf(it.rawText) + it.alternatives }.orEmpty()
        }.distinct()
        return outcome.copy(
            result = if (conflictingAlternative) {
                outcome.result.copy(selectedText = null, confidence = 0f, needsReview = true, disagreement = true)
            } else {
                outcome.result
            },
            alternatives = rawAlternatives,
            uncertainCharacterPositions = uncertain.sorted(),
            consensusWasObserved = outcome.consensusWasObserved && !conflictingAlternative,
        )
    }

    fun snapshots(): List<TrackSnapshot> = histories.values.toList()
}

private fun requireWithin(bounds: BoundingBox, image: ImageData) {
    require(
        bounds.width > 0 && bounds.height > 0 &&
            bounds.left.toLong() + bounds.width <= image.width.toLong() &&
            bounds.top.toLong() + bounds.height <= image.height.toLong(),
    ) { "Bounds must lie within the source frame" }
}

private fun validateOutcome(
    trackId: TrackId,
    vehicles: List<VehicleEvidence>,
    plates: List<PlateEvidence>,
    outcome: com.example.iranplatereader.core.fusion.TemporalFusionOutcome,
    selection: BestEvidence,
) {
    val observations = plates.mapNotNull { it.observation }
    require(outcome.trackId == null && observations.isEmpty() || outcome.trackId == trackId)
    require(outcome.result.needsReview) { "Pipeline results always require review" }
    val text = outcome.result.selectedText
    require(text == null || outcome.consensusWasObserved && observations.any {
        it.normalizedOcrText == text && it.rawOcrText.isNotBlank()
    }) { "A selected reading must be observed" }
    require(selection.vehicleFrameId == null || vehicles.any {
        it.frame.id == selection.vehicleFrameId
    })
    require(
        selection.plateObservationId == null && selection.plateCropId == null ||
            plates.any {
                it.observation?.id == selection.plateObservationId &&
                    it.observation != null && it.crop.id == selection.plateCropId
            },
    ) { "Selected plate observation and crop must belong together" }
}
