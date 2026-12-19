package com.example.iranplatereader.core.model

import com.example.iranplatereader.core.model.fake.FakeDetector
import com.example.iranplatereader.core.model.fake.FakeExporter
import com.example.iranplatereader.core.model.fake.FakeFusion
import com.example.iranplatereader.core.model.fake.FakeOcr
import com.example.iranplatereader.core.model.fake.FakeTracker
import org.junit.Assert.assertEquals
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
    fun `fake exporter returns a bounded receipt`() {
        val projectId = ProjectId.newId()
        val result = FakeExporter.export(
            ExportSession(projectId, listOf()),
        )
        assertEquals(4, result.fileCount)
        assertTrue(result.sizeBytes > 0)
    }

    @Test
    fun `export session is a defensive copy`() {
        val mutable = mutableListOf<VehicleResult>()
        val session = ExportSession(ProjectId.newId(), mutable)
        mutable.add(VehicleResult(
            VehicleResultId.newId(), TrackId.newId(), null, null, null, null,
            null, RecognitionStatus.NEEDS_REVIEW,
        ))
        assertTrue(session.recordList.isEmpty())
    }
}
