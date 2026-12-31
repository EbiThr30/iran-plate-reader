package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.fusion.QualitySignals
import com.example.iranplatereader.core.fusion.TemporalFusion
import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.FusionResult
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleClass
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation
import java.util.IdentityHashMap
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionPipelineTest {
    private val project = ProjectId.newId()
    private val first = TrackId.newId()
    private val second = TrackId.newId()
    private val detection = Detection(BoundingBox(0, 0, 10, 10), 0.9f, VehicleClass.CAR)
    private val timebase = SourceTimebase(1, 25)

    @Test
    fun `both source kinds keep tracks separate and retain independent evidence and uncertainty`() {
        for (kind in SourceKind.values()) {
            val source = source(kind)
            val pipeline = pipeline(source)
            val frame1 = frame(source, 1, 10)
            val frame2 = frame(source, 2, 20)
            val frame3 = frame(source, 3, 90)
            val initial = pipeline.process(frame1)
            assertEquals(2, initial.size)
            assertEquals(first, initial[0].trackId)
            assertEquals(second, initial[1].trackId)
            assertEquals(initial[0].fusion.result.selectedText, initial[1].fusion.result.selectedText)

            pipeline.process(frame2)
            val updated = pipeline.process(frame3).single()
            val untouched = pipeline.snapshots().single { it.trackId == second }
            assertEquals(3, updated.plates.size)
            assertEquals(1, untouched.plates.size)
            assertEquals("12ب34567", updated.fusion.result.selectedText)
            assertTrue(updated.fusion.result.disagreement)
            assertTrue(updated.fusion.uncertainCharacterPositions.isNotEmpty())
            assertTrue(updated.fusion.result.needsReview)
            assertTrue(updated.plates.all { it.observation?.status == RecognitionStatus.NEEDS_REVIEW })
            assertEquals(listOf("۱۲ب۳۴۵۶۷", "12ب34567", "12ب34568"), updated.fusion.alternatives)
            assertEquals("۱۲ب۳۴۵۶۷", updated.plates[0].ocr?.rawText)
            assertEquals("upstream", updated.plates[0].ocr?.normalizedText)
            assertEquals(listOf("12ب34567"), updated.plates[0].ocr?.alternatives)
            assertEquals(frame1.id, updated.plates[0].frameId)
            assertEquals(frame1.timestamp, updated.plates[0].observation?.timestamp)
            assertEquals(source, updated.vehicles[0].frame.source)
            assertEquals(frame3.id, updated.bestEvidence.vehicleFrameId)
            assertEquals(updated.plates[2].crop.id, updated.bestEvidence.plateCropId)
            assertEquals(updated.plates[2].observation?.id, updated.bestEvidence.plateObservationId)
            assertNotEquals(updated.fusion.result.selectedText, updated.plates[2].observation?.normalizedOcrText)
        }
    }

    @Test
    fun `missing and nonstandard OCR remain evidence and nonstandard text remains reviewable`() {
        val source = source(SourceKind.LIVE_CAMERA)
        val pipeline = pipeline(source, readings = mapOf(4L to null, 5L to OcrResult("bad", "claimed", confidence = 0.9f)))
        val noOcr = pipeline.process(frame(source, 4, 20)).single()
        assertNull(noOcr.plates.single().observation)
        assertNull(noOcr.fusion.result.selectedText)
        assertNull(noOcr.bestEvidence.plateCropId)
        val invalid = pipeline.process(frame(source, 5, 30)).single()
        assertEquals(PlateValidation.INVALID, invalid.plates.last().validation?.validation)
        assertEquals("bad", invalid.plates.last().observation?.rawOcrText)
        assertEquals("BAD", invalid.plates.last().observation?.normalizedOcrText)
        assertEquals("BAD", invalid.fusion.result.selectedText)
        assertEquals(invalid.plates.last().crop.id, invalid.bestEvidence.plateCropId)
        assertTrue(invalid.fusion.result.needsReview)
    }

    @Test
    fun `conflicting OCR alternative suppresses definitive selection and preserves evidence`() {
        val source = source(SourceKind.LIVE_CAMERA)
        val pipeline = pipeline(source, readings = mapOf(
            2L to OcrResult("12ب34567", null, listOf("12ب34568"), 0.99f),
            3L to OcrResult("12ب34567", null, confidence = 0.99f),
        ))
        pipeline.process(frame(source, 2, 20))
        val track = pipeline.process(frame(source, 3, 30)).single()
        assertNull(track.fusion.result.selectedText)
        assertTrue(track.fusion.result.disagreement)
        assertTrue(track.fusion.result.needsReview)
        assertTrue(7 in track.fusion.uncertainCharacterPositions)
        assertEquals(listOf("12ب34567", "12ب34568"), track.fusion.alternatives)
        assertEquals(listOf("12ب34568"), track.plates.first().ocr?.alternatives)
    }

    @Test
    fun `empty frames and vehicles without plates do not create readings`() {
        val source = source(SourceKind.LIVE_CAMERA)
        val pipeline = RecognitionPipeline(
            project,
            source,
            QualityAssessor { QualitySignals(sharpness = 0.7) },
            VehicleDetector { if (it.timestamp.ticks == 1L) emptyList() else listOf(detection) },
            VehicleTracker { _, detections -> detections.map { VehicleInFrame(first, it) } },
            PlateDetectorCropper { _, _ -> emptyList() },
            PlateRecognizer { error("No crop should be recognized") },
            ConfigurablePlateParser(),
        )
        assertTrue(pipeline.process(frame(source, 1, 10)).isEmpty())
        val track = pipeline.process(frame(source, 2, 20)).single()
        assertTrue(track.plates.isEmpty())
        assertNull(track.fusion.result.selectedText)
        assertTrue(track.fusion.result.needsReview)
        assertNull(track.bestEvidence.plateCropId)
    }

    @Test
    fun `source identity timestamps duplicate IDs and input byte ownership are enforced`() {
        val source = source(SourceKind.VIDEO_FILE)
        val pipeline = pipeline(source)
        val bytes = byteArrayOf(10)
        val image = ImageData(bytes, 10, 10, "test")
        val frame = InputFrame(UUID.randomUUID(), project, source, timestamp(1), image)
        bytes[0] = 99
        image.bytes[0] = 88
        pipeline.process(frame)
        assertArrayEquals(byteArrayOf(10), frame.image.bytes)
        assertEquals(ImageMetadata(10, 10, "test"), pipeline.snapshots()[0].vehicles[0].frame.image)
        assertNoImagesOrByteArrays(pipeline.snapshots())
        assertThrows(IllegalArgumentException::class.java) { pipeline.process(frame) }
        assertThrows(IllegalArgumentException::class.java) { pipeline.process(frame(source, 0, 10)) }
        assertThrows(IllegalArgumentException::class.java) {
            pipeline.process(frame(source(SourceKind.LIVE_CAMERA), 2, 10))
        }
        assertEquals(1, pipeline.process(frame(source, 2, 10)).size)
    }

    @Test
    fun `frame track crop and OCR limits fail closed without partial updates`() {
        val source = source(SourceKind.LIVE_CAMERA)
        val frames = pipeline(source, limits = PipelineLimits(maxFrames = 1))
        frames.process(frame(source, 2, 20))
        assertThrows(PipelineCapacityException::class.java) { frames.process(frame(source, 3, 20)) }
        assertEquals(1, frames.snapshots().single().plates.size)
        assertThrows(IllegalStateException::class.java) { frames.process(frame(source, 4, 20)) }

        val tracks = pipeline(source, limits = PipelineLimits(maxTracks = 1))
        assertThrows(PipelineCapacityException::class.java) { tracks.process(frame(source, 1, 20)) }
        assertTrue(tracks.snapshots().isEmpty())

        val crops = pipeline(source, limits = PipelineLimits(maxCrops = 1))
        assertThrows(PipelineCapacityException::class.java) { crops.process(frame(source, 1, 20)) }
        assertTrue(crops.snapshots().isEmpty())

        val text = pipeline(source, limits = PipelineLimits(maxOcrTextLength = 3))
        assertThrows(PipelineCapacityException::class.java) { text.process(frame(source, 2, 20)) }
        assertTrue(text.snapshots().isEmpty())
    }

    @Test
    fun `fabricated fusion fails and the session cannot resume after stage failure`() {
        val source = source(SourceKind.LIVE_CAMERA)
        val dishonest = TrackFusion { plates ->
            TemporalFusion().fuse(emptyList()).copy(
                trackId = plates.single().observation?.trackId,
                result = FusionResult("not observed", 1f, true, false),
                consensusWasObserved = true,
            )
        }
        val pipeline = pipeline(source, fusion = dishonest)
        assertThrows(IllegalArgumentException::class.java) { pipeline.process(frame(source, 2, 20)) }
        assertTrue(pipeline.snapshots().isEmpty())
        assertThrows(IllegalStateException::class.java) { pipeline.process(frame(source, 3, 20)) }
    }

    private fun pipeline(
        source: ProjectSource,
        readings: Map<Long, OcrResult?> = mapOf(
            1L to OcrResult("۱۲ب۳۴۵۶۷", "upstream", listOf("12ب34567"), 0.8f),
            2L to OcrResult("۱۲ب۳۴۵۶۷", null, confidence = 0.8f),
            3L to OcrResult("12ب34568", null, confidence = 0.9f),
        ),
        fusion: TrackFusion = TemporalTrackFusion(),
        limits: PipelineLimits = PipelineLimits(),
    ): RecognitionPipeline {
        val timesByCrop = mutableMapOf<UUID, Long>()
        return RecognitionPipeline(
            projectId = project,
            source = source,
            quality = QualityAssessor { image -> QualitySignals(sharpness = image.bytes[0].toInt() / 100.0) },
            detector = VehicleDetector { listOf(detection) },
            tracker = VehicleTracker { frame, _ ->
                val tracks = if (frame.timestamp.ticks == 1L) listOf(first, second) else listOf(first)
                tracks.map { VehicleInFrame(it, detection) }
            },
            plateDetector = PlateDetectorCropper { frame, _ ->
                val id = UUID.randomUUID()
                timesByCrop[id] = frame.timestamp.ticks
                listOf(PlateCrop(id, BoundingBox(0, 0, 5, 5), ImageData(byteArrayOf(100), 5, 5, "test")))
            },
            recognizer = PlateRecognizer { readings[timesByCrop.getValue(it.id)] },
            validator = ConfigurablePlateParser(),
            fusion = fusion,
            limits = limits,
        )
    }

    private fun assertNoImagesOrByteArrays(root: Any) {
        val visited = IdentityHashMap<Any, Boolean>()
        fun inspect(value: Any?) {
            if (value == null || visited.put(value, true) != null) return
            assertFalse(value is ImageData)
            assertFalse(value is ByteArray)
            when (value) {
                is Iterable<*> -> value.forEach(::inspect)
                else -> if (value.javaClass.name.startsWith("com.example.iranplatereader.")) {
                    value.javaClass.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
                        .forEach { field ->
                            field.isAccessible = true
                            inspect(field.get(value))
                        }
                }
            }
        }
        inspect(root)
    }

    private fun source(kind: SourceKind) = ProjectSource(
        kind, if (kind == SourceKind.VIDEO_FILE) "video" else null, timebase,
    )

    private fun frame(source: ProjectSource, ticks: Long, quality: Byte) =
        InputFrame(UUID.randomUUID(), project, source, timestamp(ticks), ImageData(byteArrayOf(quality), 10, 10, "test"))

    private fun timestamp(ticks: Long) = SourceTimestamp(ticks, timebase)
}
