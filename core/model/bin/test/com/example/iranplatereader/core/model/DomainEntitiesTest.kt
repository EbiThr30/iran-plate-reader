package com.example.iranplatereader.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

class DomainEntitiesTest {
    private val projectId = ProjectId.from(UUID.fromString("00000000-0000-0000-0000-000000000001"))
    private val trackId = TrackId.from(UUID.fromString("00000000-0000-0000-0000-000000000002"))
    private val timebase = SourceTimebase(1, 90_000)
    private val timestamp = SourceTimestamp(90_000, timebase)

    @Test
    fun `confidence accepts boundaries and rejects out of range and non-finite values`() {
        listOf(0.0, 1.0).forEach { confidence ->
            observation(confidence = confidence)
        }
        listOf(-0.001, 1.001, Double.NaN, Double.POSITIVE_INFINITY).forEach { confidence ->
            assertThrows(IllegalArgumentException::class.java) {
                observation(confidence = confidence)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            result(confidence = Double.NEGATIVE_INFINITY)
        }
    }

    @Test
    fun `track counts and timestamp ordering are validated`() {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleTrack(
                id = trackId,
                projectId = projectId,
                firstSeen = timestamp,
                lastSeen = timestamp,
                observationCount = -1,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            VehicleTrack(
                id = trackId,
                projectId = projectId,
                firstSeen = SourceTimestamp(2, timebase),
                lastSeen = SourceTimestamp(1, timebase),
                observationCount = 0,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            VehicleTrack(
                id = trackId,
                projectId = projectId,
                firstSeen = timestamp,
                lastSeen = SourceTimestamp(90, SourceTimebase(1, 1)),
                observationCount = 0,
            )
        }
    }

    @Test
    fun `source time retains exact ticks and formats elapsed duration without wall clock`() {
        val elapsed = SourceTimestamp(123_456, timebase)

        assertEquals(123_456L, elapsed.ticks)
        assertEquals(timebase, elapsed.timebase)
        assertEquals("PT1.372S", elapsed.toIso8601Duration())
        assertEquals("PT0.000S", SourceTimestamp(0, timebase).toIso8601Duration())
        assertEquals("PT0.000S", SourceTimestamp(-1, SourceTimebase.NANOSECONDS).toIso8601Duration())
        assertEquals("-PT0.001S", SourceTimestamp(-1, SourceTimebase(1, 1_000)).toIso8601Duration())
    }

    @Test
    fun `metadata is copied and wall clock is only stored when supplied`() {
        val mutableFields = mutableMapOf("rotation" to "90")
        val metadata = SourceMetadata(mutableFields)
        mutableFields["rotation"] = "180"

        assertEquals("90", metadata["rotation"])
        assertTrue(metadata.wallClockStart == null)
        assertThrows(UnsupportedOperationException::class.java) {
            (metadata.fields as MutableMap)["new"] = "value"
        }
        assertFalse(metadata.toString().contains("90"))
    }

    @Test
    fun `ids round trip as stable UUIDs and reject malformed values`() {
        val id = ProjectId.newId()

        assertEquals(id, ProjectId.parse(id.toString()))
        assertThrows(IllegalArgumentException::class.java) {
            ProjectId.parse("not-an-id")
        }
    }

    @Test
    fun `status values preserve the specified wire names`() {
        assertEquals(
            listOf("auto_confirmed", "needs_review", "human_confirmed", "rejected"),
            RecognitionStatus.entries.map(RecognitionStatus::wireValue),
        )
    }

    @Test
    fun `sensitive OCR and URI values are excluded from entity string forms`() {
        val plate = "PLATE-PRIVATE-123"
        val uri = "content://private/video"
        val project = Project(
            id = projectId,
            name = "Test",
            createdAt = Instant.parse("2026-01-01T00:00:00Z"),
            source = ProjectSource(SourceKind.VIDEO_FILE, uri, timebase),
        )
        val projectLogText = project.toString() + project.source.toString()

        assertFalse(projectLogText.contains(uri))
        assertFalse(observation(rawOcrText = plate).toString().contains(plate))
        assertFalse(result(originalOcrText = plate, plateText = plate).toString().contains(plate))
    }

    private fun observation(
        confidence: Double = 0.5,
        rawOcrText: String = "raw",
    ) = PlateObservation(
        id = ObservationId.newId(),
        trackId = trackId,
        timestamp = timestamp,
        rawOcrText = rawOcrText,
        normalizedOcrText = "normalized",
        confidence = confidence,
        status = RecognitionStatus.NEEDS_REVIEW,
    )

    private fun result(
        confidence: Double? = 0.5,
        originalOcrText: String? = "raw",
        plateText: String? = "normalized",
    ) = VehicleResult(
        id = VehicleResultId.newId(),
        trackId = trackId,
        selectedObservationId = null,
        originalOcrText = originalOcrText,
        normalizedOcrText = plateText,
        plateText = plateText,
        confidence = confidence,
        status = RecognitionStatus.NEEDS_REVIEW,
    )
}
