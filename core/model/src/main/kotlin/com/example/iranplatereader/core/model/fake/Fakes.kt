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
    override fun merge(observations: List<PlateObservation>): FusionResult {
        if (observations.isEmpty()) return FusionResult(null, 0f, true, false)
        val selected = observations.maxWithOrNull(
            compareBy<PlateObservation> { it.confidence }
                .thenBy { it.timestamp.ticks },
        )
        val disagreement = observations.map { it.normalizedOcrText }.toSet().size > 1
        val confidence = selected?.confidence?.toFloat() ?: 0f
        return FusionResult(
            selectedText = selected?.normalizedOcrText,
            confidence = confidence,
            needsReview = disagreement || confidence < 0.7f,
            disagreement = disagreement,
        )
    }
}

object FakeExporter : Exporter {
    override fun export(session: ExportSession): ExportResult =
        ExportResult(fileCount = session.recordList.size + 4, sizeBytes = 1024L)
}
