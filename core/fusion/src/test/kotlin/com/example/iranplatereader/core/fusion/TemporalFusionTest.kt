package com.example.iranplatereader.core.fusion

import com.example.iranplatereader.core.model.FusionResult
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class TemporalFusionTest {
    private val trackId = track("00000000-0000-0000-0000-000000000001")
    private val reviewThresholdConfig = TemporalFusionConfig(draftReviewThreshold = 0.0)

    @Test
    fun `repeated frames vote by confidence while preserving conflict for review`() {
        val observations = listOf(
            temporal(trackId, 10, "A", 0.75),
            temporal(trackId, 20, "A", 0.75),
            temporal(trackId, 30, "A", 0.75),
            temporal(trackId, 40, "B", 0.9),
        )

        val outcome = TemporalFusion().fuse(observations)

        assertEquals("A", outcome.result.selectedText)
        assertTrue(outcome.result.disagreement)
        assertTrue(outcome.result.needsReview)
        assertEquals(0.75f * (2.25f / 3.15f), outcome.result.confidence, 0.0001f)
        assertEquals(observations.last().observation.id, outcome.bestPlateObservationId)
        assertTrue(
            observations.last().observation.normalizedOcrText != outcome.result.selectedText,
        )
        assertNull(outcome.bestVehicleFrame)
    }

    @Test
    fun `contradictory OCR selects weighted leader but always requests review`() {
        val outcome = TemporalFusion(reviewThresholdConfig).fuse(
            listOf(
                temporal(trackId, 10, "FIRST", 0.8),
                temporal(trackId, 20, "SECOND", 0.9),
            ),
        )

        assertEquals("SECOND", outcome.result.selectedText)
        assertTrue(outcome.result.disagreement)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `Fusion contract returns a draft result without automatic approval`() {
        val source = observation(trackId, timestamp(10), "A", 0.9)

        val result = TemporalFusion().merge(listOf(source))

        assertEquals("A", result.selectedText)
        assertEquals(0.9f, result.confidence, 0.0001f)
        assertTrue(result.needsReview)
        assertFalse(result.disagreement)
    }

    @Test
    fun `quality weighted votes and independent best evidence selectors`() {
        val config = TemporalFusionConfig(
            confidenceWeight = 1.0,
            qualityWeight = 1.0,
            qualityWeights = QualityWeights(
                sharpness = 1.0,
                size = 0.0,
                blur = 0.0,
                exposure = 0.0,
                occlusion = 0.0,
                perspective = 0.0,
            ),
            draftReviewThreshold = 0.0,
        )
        val plateA = temporal(trackId, 100, "A", 0.8, sharpness = 0.0)
        val plateB = temporal(trackId, 110, "B", 0.6, sharpness = 1.0)
        val vehicleFrame = VehicleFrameEvidence(
            trackId = trackId,
            timestamp = timestamp(200),
            evidenceId = uuid("10000000-0000-0000-0000-000000000001"),
            quality = QualitySignals(sharpness = 1.0),
        )
        val lowerQualityFrame = VehicleFrameEvidence(
            trackId = trackId,
            timestamp = timestamp(300),
            evidenceId = uuid("10000000-0000-0000-0000-000000000002"),
            quality = QualitySignals(sharpness = 0.5),
        )

        val outcome = TemporalFusion(config).fuse(
            listOf(plateA, plateB),
            listOf(lowerQualityFrame, vehicleFrame),
        )

        assertEquals("B", outcome.result.selectedText)
        assertEquals(plateB.observation.id, outcome.bestPlateObservationId)
        assertEquals(plateB.observation.timestamp, outcome.bestPlateTimestamp)
        assertEquals(vehicleFrame.evidenceId, outcome.bestVehicleFrame?.evidenceId)
        assertEquals(vehicleFrame.timestamp, outcome.bestVehicleFrame?.timestamp)
    }

    @Test
    fun `votes each character by OCR confidence times measured quality`() {
        val config = TemporalFusionConfig(
            confidenceWeight = 1.0,
            qualityWeight = 1.0,
            qualityWeights = QualityWeights(
                sharpness = 1.0,
                size = 0.0,
                blur = 0.0,
                exposure = 0.0,
                occlusion = 0.0,
                perspective = 0.0,
            ),
        )
        val outcome = TemporalFusion(config).fuse(
            listOf(
                temporal(trackId, 10, "A", 0.9, sharpness = 0.4),
                temporal(trackId, 20, "B", 0.6, sharpness = 0.5),
            ),
        )

        assertEquals("A", outcome.result.selectedText)
        assertEquals(listOf(0), outcome.uncertainCharacterPositions)
        assertTrue(outcome.result.disagreement)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `character consensus retains raw alternatives and flags an unobserved combination`() {
        val readings = listOf(
            temporal(trackId, 10, "000", 0.29),
            temporal(trackId, 20, "011", 0.27),
            temporal(trackId, 30, "101", 0.20),
            temporal(trackId, 40, "110", 0.24),
        )

        val outcome = TemporalFusion().fuse(readings)

        assertNull(outcome.result.selectedText)
        assertEquals(0f, outcome.result.confidence)
        assertEquals(listOf("000", "011", "101", "110"), outcome.alternatives)
        assertEquals(listOf(0, 1, 2), outcome.uncertainCharacterPositions)
        assertFalse(outcome.consensusWasObserved)
        assertTrue(outcome.result.disagreement)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `rejected reading cannot legitimize an unobserved character consensus`() {
        val readings = listOf(
            temporal(trackId, 10, "000", 0.29),
            temporal(trackId, 20, "011", 0.27),
            temporal(trackId, 30, "101", 0.20),
            temporal(trackId, 40, "110", 0.24),
            temporal(trackId, 50, "010", 1.0, status = RecognitionStatus.REJECTED),
        )

        val outcome = TemporalFusion().fuse(readings)

        assertNull(outcome.result.selectedText)
        assertFalse(outcome.consensusWasObserved)
        assertTrue("010" in outcome.alternatives)
        assertTrue(outcome.result.disagreement)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `legacy merge suppresses selected text on disputed or missing characters`() {
        val engine = TemporalFusion()
        val conflicting = listOf(
            observation(trackId, timestamp(10), "AB", 0.9),
            observation(trackId, timestamp(20), "AC", 0.2),
        )
        val missing = listOf(
            observation(trackId, timestamp(10), "AB", 0.9),
            observation(trackId, timestamp(20), "A", 0.2),
        )
        for (observations in listOf(conflicting, missing)) {
            val detailed = engine.fuse(observations.map { TemporalObservation(it) })
            assertEquals("AB", detailed.result.selectedText)
            assertEquals(listOf(1), detailed.uncertainCharacterPositions)
            assertEquals(2, detailed.alternatives.size)
            val legacy = engine.merge(observations)
            assertNull(legacy.selectedText)
            assertEquals(0f, legacy.confidence)
            assertTrue(legacy.needsReview)
            assertTrue(legacy.disagreement)
        }
    }

    @Test
    fun `quality only weights still require positive OCR confidence`() {
        val engine = TemporalFusion(TemporalFusionConfig(confidenceWeight = 0.0))
        val zero = temporal(trackId, 10, "ZERO", 0.0, sharpness = 1.0)
        val positive = temporal(trackId, 20, "GOOD", 0.2, sharpness = 0.5)

        val emptyVote = engine.fuse(listOf(zero))
        assertNull(emptyVote.result.selectedText)
        assertNull(emptyVote.bestPlateObservationId)
        val outcome = engine.fuse(listOf(zero, positive))
        assertEquals("GOOD", outcome.result.selectedText)
        assertEquals(positive.observation.id, outcome.bestPlateObservationId)
        assertEquals(listOf("ZERO", "GOOD"), outcome.alternatives)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `large finite weights cannot overflow vote totals or confidence`() {
        val engine = TemporalFusion(
            TemporalFusionConfig(
                confidenceWeight = 1e307,
                qualityWeight = 1e307,
                qualityWeights = QualityWeights(
                    sharpness = 1e307,
                    size = 1e307,
                    blur = 0.0,
                    exposure = 0.0,
                    occlusion = 0.0,
                    perspective = 0.0,
                ),
            ),
        )
        val outcome = engine.fuse(
            listOf(
                temporal(trackId, 10, "A", 0.9, sharpness = 0.4),
                temporal(trackId, 20, "B", 0.6, sharpness = 0.5),
            ),
        )

        assertEquals("A", outcome.result.selectedText)
        assertTrue(outcome.result.confidence.isFinite())
        assertTrue(outcome.result.confidence > 0f)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `draft confidence thresholds never remove mandatory human review`() {
        val outcome = TemporalFusion(TemporalFusionConfig(draftReviewThreshold = 0.0)).fuse(
            listOf(temporal(trackId, 10, "NONSTANDARD", 1.0)),
        )

        assertEquals("NONSTANDARD", outcome.result.selectedText)
        assertTrue(outcome.consensusWasObserved)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `best plate selection excludes rejected and blank OCR observations`() {
        val rejected = temporal(
            trackId,
            10,
            "REJECTED-READING",
            0.99,
            status = RecognitionStatus.REJECTED,
        )
        val blank = temporal(trackId, 20, "   ", 0.98)
        val eligible = temporal(trackId, 30, "ELIGIBLE", 0.5)

        val outcome = TemporalFusion(reviewThresholdConfig).fuse(
            listOf(rejected, blank, eligible),
        )

        assertEquals("ELIGIBLE", outcome.result.selectedText)
        assertEquals(eligible.observation.id, outcome.bestPlateObservationId)
        assertTrue(outcome.result.needsReview)
    }

    @Test
    fun `identical readings on different tracks remain separate`() {
        val firstTrack = track("00000000-0000-0000-0000-000000000010")
        val secondTrack = track("00000000-0000-0000-0000-000000000020")
        val first = TemporalFusion(reviewThresholdConfig).fuse(
            listOf(temporal(firstTrack, 10, "SAME", 0.9)),
        )
        val second = TemporalFusion(reviewThresholdConfig).fuse(
            listOf(temporal(secondTrack, 10, "SAME", 0.9)),
        )

        assertEquals("SAME", first.result.selectedText)
        assertEquals("SAME", second.result.selectedText)
        assertEquals(firstTrack, first.trackId)
        assertEquals(secondTrack, second.trackId)
        assertThrows(IllegalArgumentException::class.java) {
            TemporalFusion().fuse(
                listOf(
                    temporal(firstTrack, 10, "SAME", 0.9),
                    temporal(secondTrack, 10, "SAME", 0.9),
                ),
            )
        }
    }

    @Test
    fun `ties and empty input have no selected reading and remain in review`() {
        val tied = TemporalFusion(reviewThresholdConfig).fuse(
            listOf(
                temporal(trackId, 10, "A", 0.8),
                temporal(trackId, 20, "B", 0.8),
            ),
        )
        val empty = TemporalFusion().fuse(emptyList())

        assertNull(tied.result.selectedText)
        assertEquals(0f, tied.result.confidence)
        assertTrue(tied.result.disagreement)
        assertTrue(tied.result.needsReview)
        assertNull(tied.bestPlateObservationId)

        assertEquals(FusionResult(null, 0f, true, false), empty.result)
        assertNull(empty.trackId)
        assertNull(empty.sourceTimebase)
        assertNull(empty.bestPlateObservationId)
        assertNull(empty.bestVehicleFrame)
    }

    @Test
    fun `invalid readings and rejected observations cannot silently produce a clean result`() {
        val invalid = listOf(
            temporal(trackId, 10, null, 0.99),
            temporal(trackId, 20, "   ", 0.99),
            temporal(trackId, 30, "REJECTED", 0.99, status = RecognitionStatus.REJECTED),
        )

        val outcome = TemporalFusion(reviewThresholdConfig).fuse(invalid)

        assertNull(outcome.result.selectedText)
        assertEquals(0f, outcome.result.confidence)
        assertTrue(outcome.result.needsReview)
        assertFalse(outcome.result.disagreement)
        assertNull(outcome.bestPlateObservationId)
        assertNull(outcome.bestPlateTimestamp)
    }

    @Test
    fun `zero vote weight yields no selected reading or best plate evidence`() {
        val engine = TemporalFusion(
            TemporalFusionConfig(
                confidenceWeight = 0.0,
                qualityWeight = 1.0,
                draftReviewThreshold = 0.0,
            ),
        )
        val candidate = TemporalObservation(
            observation = observation(trackId, timestamp(10), "ZERO-WEIGHT", 0.99),
            quality = QualitySignals(sharpness = 0.0),
        )

        val outcome = engine.fuse(listOf(candidate))

        assertNull(outcome.result.selectedText)
        assertTrue(outcome.result.needsReview)
        assertNull(outcome.bestPlateObservationId)
    }

    @Test
    fun `input permutations produce the same fusion and evidence selections`() {
        val observations = listOf(
            temporal(trackId, 10, "A", 0.8, sharpness = 0.7),
            temporal(trackId, 20, "A", 0.75, sharpness = 0.8),
            temporal(trackId, 30, "B", 0.9, sharpness = 0.2),
        )
        val vehicleFrames = listOf(
            VehicleFrameEvidence(
                trackId,
                timestamp(100),
                uuid("20000000-0000-0000-0000-000000000001"),
                QualitySignals(sharpness = 0.6),
            ),
            VehicleFrameEvidence(
                trackId,
                timestamp(200),
                uuid("20000000-0000-0000-0000-000000000002"),
                QualitySignals(sharpness = 0.9),
            ),
        )
        val engine = TemporalFusion()

        val forward = engine.fuse(observations, vehicleFrames)
        val reversed = engine.fuse(observations.reversed(), vehicleFrames.reversed())

        assertEquals(forward, reversed)
    }

    @Test
    fun `outcome string representation does not expose selected plate text`() {
        val privateReading = "PRIVATE-PLATE-991"
        val outcome = TemporalFusion().fuse(
            listOf(temporal(trackId, 10, privateReading, 0.9)),
        )

        assertFalse(outcome.toString().contains(privateReading))
    }

    @Test
    fun `mixed tracks timebases duplicate IDs and invalid quality are rejected`() {
        val first = temporal(trackId, 10, "A", 0.9)
        val secondTrack = temporal(
            track("00000000-0000-0000-0000-000000000030"),
            20,
            "B",
            0.9,
        )
        val differentTimebase = temporal(
            trackId,
            20,
            "B",
            0.9,
        ).copy(
            observation = observation(
                trackId,
                timestamp(20, SourceTimebase(1, 1_000)),
                "B",
                0.9,
            ),
        )

        assertThrows(IllegalArgumentException::class.java) {
            TemporalFusion().fuse(listOf(first, secondTrack))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TemporalFusion().fuse(listOf(first, differentTimebase))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TemporalFusion().fuse(listOf(first, first))
        }
        assertThrows(IllegalArgumentException::class.java) {
            QualitySignals(blur = Double.NaN)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TemporalFusionConfig(draftReviewThreshold = Double.POSITIVE_INFINITY)
        }
    }

    @Test
    fun `same-timebase source timestamps and observations are not rewritten`() {
        val source = listOf(temporal(trackId, 1234, "ORIGINAL", 0.9))
        val originalObservation = source.single().observation
        val outcome = TemporalFusion().fuse(source)

        assertEquals(originalObservation, source.single().observation)
        assertEquals(originalObservation.timestamp, outcome.bestPlateTimestamp)
        assertEquals(originalObservation.timestamp, source.single().observation.timestamp)
    }

    private fun temporal(
        trackId: TrackId,
        ticks: Long,
        text: String?,
        confidence: Double,
        sharpness: Double? = null,
        status: RecognitionStatus = RecognitionStatus.NEEDS_REVIEW,
    ) = TemporalObservation(
        observation = observation(trackId, timestamp(ticks), text, confidence, status),
        quality = sharpness?.let { QualitySignals(sharpness = it) },
    )

    private fun observation(
        trackId: TrackId,
        timestamp: SourceTimestamp,
        text: String?,
        confidence: Double,
        status: RecognitionStatus = RecognitionStatus.NEEDS_REVIEW,
    ) = PlateObservation(
        id = ObservationId.newId(),
        trackId = trackId,
        timestamp = timestamp,
        rawOcrText = text ?: "",
        normalizedOcrText = text,
        confidence = confidence,
        status = status,
    )

    private fun timestamp(
        ticks: Long,
        timebase: SourceTimebase = SourceTimebase.NANOSECONDS,
    ) =
        SourceTimestamp(ticks, timebase)

    private fun track(value: String) = TrackId.parse(value)

    private fun uuid(value: String) = UUID.fromString(value)
}
