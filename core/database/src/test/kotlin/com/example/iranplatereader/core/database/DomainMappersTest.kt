package com.example.iranplatereader.core.database

import com.example.iranplatereader.core.model.ExportFormat
import com.example.iranplatereader.core.model.ExportJob
import com.example.iranplatereader.core.model.ExportJobId
import com.example.iranplatereader.core.model.ExportJobStatus
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.NormalizedEvidenceBox
import com.example.iranplatereader.core.model.PlateObservation
import com.example.iranplatereader.core.model.Project
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceMetadata
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import com.example.iranplatereader.core.model.VehicleTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.util.UUID

class DomainMappersTest {
    @Test
    fun evidenceReferencesSurviveRoundTripWithoutInventingMissingRoles() {
        val row = VehicleResultEntity(
            UUID.randomUUID().toString(), UUID.randomUUID().toString(), null,
            null, null, null, null, "needs_review", null, null,
            frameImageId = UUID.randomUUID().toString(), cropImageId = UUID.randomUUID().toString(),
        )
        for (original in listOf(row, row.copy(frameImageId = null), row.copy(cropImageId = null),
            row.copy(frameImageId = null, cropImageId = null))) {
            assertEquals(original, original.toDomain().toEntity())
        }
    }

    @Test
    fun normalizedEvidenceBoundsRoundTripAndRejectIncompleteOrReversedValues() {
        val row = VehicleResultEntity(
            UUID.randomUUID().toString(), UUID.randomUUID().toString(), null,
            null, null, null, null, "needs_review", null, null,
            frameImageId = UUID.randomUUID().toString(), cropImageId = UUID.randomUUID().toString(),
        )
        assertEquals(null, row.toDomain().evidenceBox)
        val box = NormalizedEvidenceBox(0.0, 0.1, 0.9, 1.0)
        val withBox = row.copy(bboxX1 = box.x1, bboxY1 = box.y1, bboxX2 = box.x2, bboxY2 = box.y2)
        assertEquals(box, withBox.toDomain().evidenceBox)
        assertEquals(withBox, withBox.toDomain().toEntity())
        assertThrows(IllegalArgumentException::class.java) { row.copy(bboxX1 = 0.2) }
        assertThrows(IllegalArgumentException::class.java) { withBox.copy(bboxX1 = 0.95) }
        assertThrows(IllegalArgumentException::class.java) { withBox.copy(bboxY2 = Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { withBox.copy(bboxX1 = -0.1) }
    }

    @Test
    fun `incomplete or invalid stored optional instants are rejected`() {
        val project = Project(
            id = ProjectId.newId(),
            name = "Review",
            createdAt = Instant.EPOCH,
            source = ProjectSource(SourceKind.VIDEO_FILE, "content://provider/video", SourceTimebase(1, 1)),
        ).toEntity()
        val result = VehicleResult(
            id = VehicleResultId.newId(),
            trackId = TrackId.newId(),
            selectedObservationId = null,
            originalOcrText = null,
            normalizedOcrText = null,
            plateText = null,
            confidence = null,
            status = RecognitionStatus.NEEDS_REVIEW,
        ).toEntity()

        assertThrows(IllegalArgumentException::class.java) {
            project.copy(sourceWallClockSeconds = 1, sourceWallClockNanos = null).toDomain()
        }
        assertThrows(IllegalArgumentException::class.java) {
            project.copy(sourceWallClockSeconds = null, sourceWallClockNanos = 1).toDomain()
        }
        assertThrows(IllegalArgumentException::class.java) {
            project.copy(sourceWallClockSeconds = 1, sourceWallClockNanos = -1).toDomain()
        }
        assertThrows(IllegalArgumentException::class.java) {
            result.copy(reviewedAtSeconds = null, reviewedAtNanos = 1).toDomain()
        }
        assertThrows(IllegalArgumentException::class.java) {
            result.copy(reviewedAtSeconds = 1, reviewedAtNanos = null).toDomain()
        }
        assertThrows(IllegalArgumentException::class.java) {
            result.copy(reviewedAtSeconds = 1, reviewedAtNanos = 1_000_000_000).toDomain()
        }
    }

    @Test
    fun `project mapping preserves source timebase metadata and subsecond instants`() {
        val source = Project(
            id = ProjectId.newId(),
            name = "Review",
            createdAt = Instant.parse("2026-03-01T10:20:30.123456789Z"),
            source = ProjectSource(
                kind = SourceKind.VIDEO_FILE,
                locator = "content://provider/video",
                timebase = SourceTimebase(1001, 30_000),
                metadata = SourceMetadata(
                    fields = mapOf("rotation" to "90", "codec\nname" to "h264:main"),
                    wallClockStart = Instant.parse("2026-03-01T10:00:00.000000321Z"),
                ),
            ),
        )

        assertEquals(source, source.toEntity().toDomain())
    }

    @Test
    fun `entity string forms do not disclose source locators or OCR text`() {
        val locator = "content://private/video"
        val rawText = "PRIVATE-PLATE-123"
        val project = Project(
            id = ProjectId.newId(),
            name = "Review",
            createdAt = Instant.EPOCH,
            source = ProjectSource(
                SourceKind.VIDEO_FILE,
                locator,
                SourceTimebase(1, 1_000),
            ),
        )
        val observation = PlateObservation(
            id = ObservationId.newId(),
            trackId = TrackId.newId(),
            timestamp = SourceTimestamp(1, SourceTimebase(1, 1_000)),
            rawOcrText = rawText,
            normalizedOcrText = rawText,
            confidence = 0.5,
            status = RecognitionStatus.NEEDS_REVIEW,
        )
        val result = VehicleResult(
            id = VehicleResultId.newId(),
            trackId = observation.trackId,
            selectedObservationId = observation.id,
            originalOcrText = rawText,
            normalizedOcrText = rawText,
            plateText = rawText,
            confidence = 0.5,
            status = RecognitionStatus.NEEDS_REVIEW,
        )

        assertFalse(project.toEntity().toString().contains(locator))
        assertFalse(observation.toEntity().toString().contains(rawText))
        assertFalse(result.toEntity().toString().contains(rawText))
    }

    @Test
    fun `batch entity string forms do not disclose sensitive fields`() {
        val secret = "PRIVATE-VALUE"
        val entities = listOf(
            ViolationTypeEntity("v", secret, secret),
            AddressPresetEntity("a", secret, secret, gpsLat = 35.12345, gpsLon = 51.12345),
            BatchEntity("b", secret, "p", 1, 0),
            PlateEntryEntity("e", "b", "t", null, secret, addressOverride = secret, gpsLat = 35.12345),
        )
        entities.forEach {
            assertFalse(it.toString().contains(secret))
            assertFalse(it.toString().contains("35.12345"))
            assertFalse(it.toString().contains("51.12345"))
        }
    }

    @Test
    fun `observation mapping retains exact ticks raw OCR review status and confidence`() {
        val observation = PlateObservation(
            id = ObservationId.newId(),
            trackId = TrackId.newId(),
            timestamp = SourceTimestamp(Long.MAX_VALUE - 3, SourceTimebase(1001, 90_000)),
            rawOcrText = "  AB-۱۲  ",
            normalizedOcrText = "AB12",
            confidence = 0.9375,
            status = RecognitionStatus.NEEDS_REVIEW,
        )

        assertEquals(observation, observation.toEntity().toDomain())
    }

    @Test
    fun `track result and export mappings preserve links and review values`() {
        val projectId = ProjectId.newId()
        val track = VehicleTrack(
            id = TrackId.newId(),
            projectId = projectId,
            firstSeen = SourceTimestamp(4, SourceTimebase(1, 90_000)),
            lastSeen = SourceTimestamp(9, SourceTimebase(1, 90_000)),
            observationCount = 3,
        )
        val observationId = ObservationId.from(UUID.randomUUID())
        val result = VehicleResult(
            id = VehicleResultId.newId(),
            trackId = track.id,
            selectedObservationId = observationId,
            originalOcrText = "raw",
            normalizedOcrText = "normalized",
            plateText = "AB12",
            confidence = 0.8,
            status = RecognitionStatus.HUMAN_CONFIRMED,
            reviewedAt = Instant.parse("2026-03-01T10:20:30.123456789Z"),
        )
        val job = ExportJob(
            id = ExportJobId.newId(),
            projectId = projectId,
            format = ExportFormat.XLSX,
            status = ExportJobStatus.RUNNING,
            createdAt = Instant.parse("2026-03-01T10:20:30.123456789Z"),
            destinationUri = "content://provider/export",
        )

        assertEquals(track, track.toEntity().toDomain())
        assertEquals(result, result.toEntity().toDomain())
        assertEquals(job, job.toEntity().toDomain())
    }
}
