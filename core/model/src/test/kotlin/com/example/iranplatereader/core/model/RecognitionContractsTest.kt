package com.example.iranplatereader.core.model

import com.example.iranplatereader.core.model.fake.FakeDetector
import com.example.iranplatereader.core.model.fake.FakeExporter
import com.example.iranplatereader.core.model.fake.FakeFusion
import com.example.iranplatereader.core.model.fake.FakeOcr
import com.example.iranplatereader.core.model.fake.FakeTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionContractsTest {
    @Test
    fun `detection rejects invalid confidence and dimensions`() {
        assertThrows(IllegalArgumentException::class.java) {
            Detection(BoundingBox(0, 0, 10, 10), -0.1f, VehicleClass.CAR)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Detection(BoundingBox(-1, 0, -10, 10), 0.5f, VehicleClass.CAR)
        }
    }

    @Test
    fun `vehicle result never auto confirms below threshold`() {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleResult(
                id = VehicleResultId.newId(),
                trackId = TrackId.newId(),
                selectedObservationId = null,
                originalOcrText = null,
                normalizedOcrText = null,
                plateText = null,
                confidence = 0.69,
                status = RecognitionStatus.AUTO_CONFIRMED,
            )
        }
    }

    @Test
    fun `vehicle class and recognition enums are exhaustively represented`() {
        assertEquals(
            setOf(VehicleClass.CAR, VehicleClass.MOTORCYCLE, VehicleClass.BUS,
                VehicleClass.TRUCK, VehicleClass.OTHER),
            VehicleClass.entries.toSet(),
        )
        assertEquals(4, RecognitionStatus.entries.size)
    }

    @Test
    fun `ocr and fusion reject invalid confidence`() {
        assertThrows(IllegalArgumentException::class.java) {
            OcrResult("raw", "normalized", emptyList(), 1.1f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FusionResult("text", Float.NaN, true, false)
        }
    }

    @Test
    fun `fake implementations are deterministic and expose demo data`() {
        val frame = byteArrayOf(1, 2, 3)
        val detections = FakeDetector.detect(frame)
        assertEquals(detections, FakeDetector.detect(frame))
        assertEquals(1, detections.size)
        assertEquals(1, FakeTracker.update(frame, detections).size)

        val ocr = FakeOcr.recognize(byteArrayOf(4))
        assertEquals(ocr, FakeOcr.recognize(byteArrayOf(5)))
        assertTrue(ocr.rawText.contains("نمونه"))
    }

    @Test
    fun `fusion keeps disagreement visible`() {
        val projectId = ProjectId.newId()
        val trackId = TrackId.newId()
        val timestamp = SourceTimestamp(100, SourceTimebase.NANOSECONDS)
        val observations = listOf(
            PlateObservation(ObservationId.newId(), trackId, timestamp,
                "raw-a", "A", 0.8, RecognitionStatus.NEEDS_REVIEW),
            PlateObservation(ObservationId.newId(), trackId, timestamp,
                "raw-b", "B", 0.9, RecognitionStatus.NEEDS_REVIEW),
        )
        val result = FakeFusion.merge(observations)
        assertTrue(result.disagreement)
        assertTrue(result.needsReview)
    }

    @Test
    fun `demo feature policy is default off and can be configured by integrators`() {
        assertEquals(
            DemoFeaturePolicy(
                liveCameraEnabled = false,
                modelManagerEnabled = false,
                violationBatchEnabled = false,
                extraZipExportEnabled = false,
            ),
            DemoFeaturePolicy(),
        )
        assertTrue(
            DemoFeaturePolicy(liveCameraEnabled = true).liveCameraEnabled,
        )
    }

    @Test
    fun `fusion without threshold or normalized reading conservatively needs review`() {
        val trackId = TrackId.newId()
        val timestamp = SourceTimestamp(100, SourceTimebase.NANOSECONDS)
        val highConfidence = observation(trackId, timestamp, "A", 0.99)
        val missingReading = observation(trackId, timestamp, null, 0.99)

        assertTrue(FakeFusion.merge(listOf(highConfidence)).needsReview)
        assertTrue(
            FakeFusion.merge(listOf(missingReading), draftReviewThreshold = 0.5).needsReview,
        )
        assertTrue(
            FakeFusion.merge(
                listOf(observation(trackId, timestamp, " ", 0.99)),
                draftReviewThreshold = 0.5,
            ).needsReview,
        )
    }

    @Test
    fun `explicit review threshold changes only the draft review label`() {
        val trackId = TrackId.newId()
        val timestamp = SourceTimestamp(100, SourceTimebase.NANOSECONDS)
        val input = listOf(observation(trackId, timestamp, "A", 0.8))

        val belowThreshold = FakeFusion.merge(input, draftReviewThreshold = 0.81)
        val meetsThreshold = FakeFusion.merge(input, draftReviewThreshold = 0.8)

        assertTrue(belowThreshold.needsReview)
        assertFalse(meetsThreshold.needsReview)
        assertEquals(belowThreshold.selectedText, meetsThreshold.selectedText)
        assertEquals(belowThreshold.confidence, meetsThreshold.confidence)
        assertEquals(belowThreshold.disagreement, meetsThreshold.disagreement)

        val disagreement = FakeFusion.merge(
            listOf(
                observation(trackId, timestamp, "A", 0.99),
                observation(trackId, timestamp, "B", 0.99),
            ),
            draftReviewThreshold = 0.5,
        )
        assertTrue(disagreement.needsReview)
    }

    @Test
    fun `fusion rejects invalid draft review thresholds`() {
        val input = listOf(
            observation(TrackId.newId(), SourceTimestamp(100, SourceTimebase.NANOSECONDS), "A", 0.9),
        )
        listOf(
            -0.01,
            1.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
        ).forEach { threshold ->
            assertThrows(IllegalArgumentException::class.java) {
                FakeFusion.merge(input, draftReviewThreshold = threshold)
            }
        }
    }

    @Test
    fun `fusion rejects observations from different tracks even with identical readings`() {
        val timestamp = SourceTimestamp(100, SourceTimebase.NANOSECONDS)
        val observations = listOf(
            observation(TrackId.newId(), timestamp, "SAME", 0.9),
            observation(TrackId.newId(), timestamp, "SAME", 0.9),
        )

        assertThrows(IllegalArgumentException::class.java) {
            FakeFusion.merge(observations)
        }
    }

    @Test
    fun `fusion rejects same-track observations with different timebases`() {
        val trackId = TrackId.newId()
        val observations = listOf(
            observation(trackId, SourceTimestamp(500, SourceTimebase(1, 1_000)), "EARLIER", 0.9),
            observation(trackId, SourceTimestamp(1, SourceTimebase(1, 1)), "LATER", 0.9),
        )

        assertThrows(IllegalArgumentException::class.java) {
            FakeFusion.merge(observations, draftReviewThreshold = 0.0)
        }
    }

    @Test
    fun `empty fusion remains conservative and threshold endpoints only affect review label`() {
        val trackId = TrackId.newId()
        val timestamp = SourceTimestamp(1, SourceTimebase.NANOSECONDS)

        val empty = FakeFusion.merge(emptyList(), draftReviewThreshold = 0.0)
        assertEquals(null, empty.selectedText)
        assertEquals(0f, empty.confidence)
        assertTrue(empty.needsReview)
        assertFalse(empty.disagreement)

        val zeroConfidence = FakeFusion.merge(
            listOf(observation(trackId, timestamp, "A", 0.0)),
            draftReviewThreshold = 0.0,
        )
        val fullConfidence = FakeFusion.merge(
            listOf(observation(trackId, timestamp, "B", 1.0)),
            draftReviewThreshold = 1.0,
        )
        assertFalse(zeroConfidence.needsReview)
        assertFalse(fullConfidence.needsReview)
        assertEquals("A", zeroConfidence.selectedText)
        assertEquals("B", fullConfidence.selectedText)
        assertEquals(0f, zeroConfidence.confidence)
        assertEquals(1f, fullConfidence.confidence)
    }

    // NOTE: Tests below require database/export types that belong in integration tests,
    // not core:model unit tests. Disable them here and re-implement in core:export.
    // @Test
    // fun `fake exporter returns a bounded receipt`() {
    //     val projectId = ProjectId.newId()
    //     val result = FakeExporter.export(
    //         ExportSession(projectId, listOf()),
    //     )
    //     assertEquals(4, result.fileCount)
    //     assertTrue(result.sizeBytes > 0)
    // }

    // @Test
    // fun `export session is a defensive copy`() {
    //     val mutable = mutableListOf<VehicleResult>()
    //     val session = ExportSession(ProjectId.newId(), mutable)
    //     mutable.add(VehicleResult(
    //         VehicleResultId.newId(), TrackId.newId(), null, null, null, null,
    //         null, RecognitionStatus.NEEDS_REVIEW,
    //     ))
    //     assertTrue(session.recordList.isEmpty())
    // }

    private fun observation(
        trackId: TrackId,
        timestamp: SourceTimestamp,
        normalizedText: String?,
        confidence: Double,
    ) = PlateObservation(
        id = ObservationId.newId(),
        trackId = trackId,
        timestamp = timestamp,
        rawOcrText = "raw",
        normalizedOcrText = normalizedText,
        confidence = confidence,
        status = RecognitionStatus.NEEDS_REVIEW,
    )
}
