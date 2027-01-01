package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.fusion.QualitySignals
import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.VehicleClass
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipelineAdaptersTest {
    private val project = ProjectId.newId()
    private val timebase = SourceTimebase(1, 1_000_000)
    private val source = ProjectSource(SourceKind.VIDEO_FILE, "video", timebase)

    private fun frame(ticks: Long) = InputFrame(
        UUID.randomUUID(), project, source,
        SourceTimestamp(ticks, timebase),
        ImageData(byteArrayOf(1), 100, 100, "JPEG"),
    )

    @Test
    fun `overlap tracker keeps one track per plate and never merges by text`() {
        val tracker = OverlapPlateTracker()
        val box = BoundingBox(10, 10, 20, 10)
        val moved = BoundingBox(14, 12, 20, 10)
        val detection = Detection(box, 0.9f, VehicleClass.OTHER)
        val movedDetection = Detection(moved, 0.9f, VehicleClass.OTHER)

        val first = tracker.update(frame(0), listOf(detection)).single()
        val second = tracker.update(frame(100_000), listOf(movedDetection)).single()
        assertEquals(first.trackId, second.trackId)

        // A second, disjoint plate gets its own track.
        val other = Detection(BoundingBox(60, 60, 20, 10), 0.8f, VehicleClass.OTHER)
        val both = tracker.update(
            frame(200_000),
            listOf(movedDetection, other),
        )
        assertEquals(2, both.size)
        assertEquals(first.trackId, both.first { it.detection.boundingBox == moved }.trackId)
        assertNotEquals(first.trackId, both.first { it.detection.boundingBox == other.boundingBox }.trackId)
    }

    @Test
    fun `overlap tracker drops stale tracks and never repeats a track in one frame`() {
        val tracker = OverlapPlateTracker()
        val detection = Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)
        tracker.update(frame(0), listOf(detection))
        // Within stale window the track persists.
        val kept = tracker.update(frame(1_000_000), listOf(detection)).single()
        // After ~1.5 s gap with no detection the track is dropped; a reappearing
        // plate at the same spot gets a NEW track id.
        val afterGap = tracker.update(frame(3_000_000), listOf(detection)).single()
        assertNotEquals(kept.trackId, afterGap.trackId)

        // Two overlapping detections in one frame must not share a track.
        val a = Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)
        val b = Detection(BoundingBox(12, 12, 20, 10), 0.9f, VehicleClass.OTHER)
        val fresh = OverlapPlateTracker()
        val result = fresh.update(frame(0), listOf(a, b))
        assertEquals(2, result.map { it.trackId }.distinct().size)
    }

    @Test
    fun `ambiguous overlaps never inherit old tracks regardless of detection order`() {
        val left = Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)
        val right = Detection(BoundingBox(35, 10, 20, 10), 0.9f, VehicleClass.OTHER)
        val bridge = Detection(BoundingBox(20, 10, 25, 10), 0.9f, VehicleClass.OTHER)
        val stillLeft = Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)

        for (next in listOf(listOf(bridge, stillLeft), listOf(stillLeft, bridge))) {
            val tracker = OverlapPlateTracker()
            val oldIds = tracker.update(frame(0), listOf(left, right)).map { it.trackId }.toSet()
            val nextIds = tracker.update(frame(100_000), next).map { it.trackId }.toSet()
            assertEquals(2, nextIds.size)
            assertTrue(oldIds.intersect(nextIds).isEmpty())
        }
    }

    @Test
    fun `brief missing frames keep unambiguous tracks and expiry uses source timebase`() {
        val tracker = OverlapPlateTracker()
        val rate = SourceTimebase(1, 1_000)
        val millisecondSource = ProjectSource(SourceKind.VIDEO_FILE, "millisecond-video", rate)
        fun millis(ticks: Long) = frame(ticks).copy(
            source = millisecondSource, timestamp = SourceTimestamp(ticks, rate),
        )
        val detection = Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)
        val first = tracker.update(millis(0), listOf(detection)).single()
        assertTrue(tracker.update(millis(500), emptyList()).isEmpty())
        val atBoundary = tracker.update(millis(1_500), listOf(detection)).single()
        assertEquals(first.trackId, atBoundary.trackId)
        assertTrue(tracker.update(millis(2_000), emptyList()).isEmpty())
        val expired = tracker.update(millis(3_001), listOf(detection)).single()
        assertNotEquals(first.trackId, expired.trackId)
    }

    @Test
    fun `factory wires stages into a working pipeline end to end`() {
        var crops = 0
        var recognized = 0
        val factory = ModelBackedPipelineFactory(
            detectPlates = { frame ->
                if (frame.timestamp.ticks == 0L) emptyList() else listOf(
                    Detection(BoundingBox(10, 10, 20, 10), 0.9f, VehicleClass.OTHER)
                )
            },
            detectAndCrop = PlateDetectorCropper { _, _ ->
                crops++
                listOf(PlateCrop(UUID.randomUUID(), BoundingBox(10, 10, 20, 10),
                    ImageData(byteArrayOf(1), 20, 10, "JPEG")))
            },
            recognize = PlateRecognizer {
                recognized++
                OcrResult("12ب34567", null, confidence = 0.9f)
            },
            validator = ConfigurablePlateParser(),
        )
        val pipeline = factory.create(
            projectId = project,
            source = source,
            quality = QualityAssessor { QualitySignals(sharpness = 0.8) },
            tracker = OverlapPlateTracker(),
        )

        assertTrue(pipeline.process(frame(0)).isEmpty())
        val snapshots = pipeline.process(frame(100_000))
        assertEquals(1, snapshots.size)
        assertEquals(1, crops)
        assertEquals(1, recognized)
        val track = snapshots.single()
        assertEquals(1, track.plates.size)
        assertEquals("12ب34567", track.fusion.result.selectedText)
        assertTrue(track.fusion.result.needsReview)
        assertEquals(track.plates.single().crop.id, track.bestEvidence.plateCropId)
    }
}
