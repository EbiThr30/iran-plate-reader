// FAKE - DO NOT SHIP IN RELEASE
package com.example.iranplatereader.core.model.fake

import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.Detector
import com.example.iranplatereader.core.model.ExportResult
import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.Exporter
import com.example.iranplatereader.core.model.Fusion
import com.example.iranplatereader.core.model.FusionResult
import com.example.iranplatereader.core.model.Ocr
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.TrackedObject
import com.example.iranplatereader.core.model.Tracker
import com.example.iranplatereader.core.model.VehicleClass
import com.example.iranplatereader.core.model.BoundingBox

object FakeDetector : Detector {
    override fun detect(frame: ByteArray): List<Detection> = listOf(
        Detection(BoundingBox(10, 20, 120, 80), 0.75f, VehicleClass.CAR),
    )
}

object FakeTracker : Tracker {
    override fun update(frame: ByteArray, detections: List<Detection>): List<TrackedObject> =
        detections.mapIndexed { index, detection ->
            TrackedObject("fake-track-$index", detection)
        }
}

object FakeOcr : Ocr {
    override fun recognize(plateCrop: ByteArray): OcrResult = OcrResult(
        rawText = "نمونه-۱۲۳۴۵",
        normalizedText = "نمونه12345",
        alternatives = listOf("نمونه12345"),
        confidence = 0.75f,
    )
}

object FakeFusion : Fusion {
    override fun merge(observations: List<PlateObservation>): FusionResult =
        merge(observations, draftReviewThreshold = null)

    /**
     * The threshold controls the draft review label only; it never approves or persists a result.
     * Observations must belong to one track and use one timebase; mixed tracks or timebases are
     * programmer errors.
     *
     * @throws IllegalArgumentException if the threshold is invalid or observations have mixed
     * tracks or timebases.
     */
    fun merge(
        observations: List<PlateObservation>,
        draftReviewThreshold: Double?,
    ): FusionResult {
        require(
            draftReviewThreshold == null ||
                draftReviewThreshold.isFinite() && draftReviewThreshold in 0.0..1.0,
        ) {
            "Draft review threshold must be finite and between 0 and 1"
        }
        require(observations.map { it.trackId }.distinct().size <= 1) {
            "Fusion observations must belong to one track"
        }
        require(observations.map { it.timestamp.timebase }.distinct().size <= 1) {
            "Fusion observations must use one timebase"
        }
        val selected = observations.maxWithOrNull(
            compareBy<PlateObservation> { it.confidence }
                .thenBy { it.timestamp.ticks },
        ) ?: return FusionResult(null, 0f, true, false)
        val disagreement = observations.map { it.normalizedOcrText }.toSet().size > 1
        return FusionResult(
            selectedText = selected.normalizedOcrText,
            confidence = selected.confidence.toFloat(),
            needsReview = disagreement ||
                selected.normalizedOcrText.isNullOrBlank() ||
                draftReviewThreshold == null ||
                selected.confidence < draftReviewThreshold,
            disagreement = disagreement,
        )
    }
}

object FakeExporter : Exporter {
    override fun export(session: ExportSession): ExportResult =
        ExportResult(fileCount = session.recordList.size + 4, sizeBytes = 1024L)
}
