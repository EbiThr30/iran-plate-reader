package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceMetadata
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.util.UUID

class ExportSchemaTest {
    private val sourceTimebase = SourceTimebase(1, 90_000)
    private val source = ProjectSource(
        kind = SourceKind.VIDEO_FILE,
        locator = "content://private/video",
        timebase = sourceTimebase,
    )

    @Test
    fun `schema columns have the required order`() {
        assertEquals(
            listOf(
                "project_id",
                "vehicle_record_id",
                "track_id",
                "plate_text",
                "plate_text_raw",
                "confidence",
                "review_status",
                "first_seen_timestamp",
                "best_frame_timestamp",
                "last_seen_timestamp",
                "observation_count",
                "vehicle_class",
                "best_vehicle_image",
                "best_plate_crop",
                "source_video_name",
            ),
            ExportSchema.headers,
        )
    }

    @Test
    fun `CSV contract requires UTF-8 BOM bytes and cannot be mutated`() {
        val expected = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val bytes = CsvExportContract.utf8BomBytes

        assertArrayEquals(expected, bytes)
        bytes[0] = 0
        assertArrayEquals(expected, CsvExportContract.utf8BomBytes)
    }

    @Test
    fun `relative timestamps stay elapsed ISO durations with original source ticks`() {
        val sourceTimestamp = SourceTimestamp(12_345, sourceTimebase)
        val timestamp = ExportTimestamp.fromSource(sourceTimestamp, source)

        assertEquals(sourceTimestamp, timestamp.sourceTimestamp)
        assertEquals(12_345L, timestamp.sourceTimestamp.ticks)
        assertEquals(sourceTimebase, timestamp.sourceTimestamp.timebase)
        assertEquals("PT0.137S", timestamp.toIso8601Value())
        assertFalse(timestamp.toIso8601Value().contains("2026"))
        assertEquals(
            "-PT0.001S",
            ExportTimestamp.fromSource(SourceTimestamp(-45, sourceTimebase), source).toIso8601Value(),
        )
    }

    @Test
    fun `wall clock timestamps require a source metadata anchor`() {
        val timestamp = SourceTimestamp(90_000, sourceTimebase)
        val relative = ExportTimestamp.fromSource(timestamp, source)
        val anchoredSource = ProjectSource(
            kind = SourceKind.VIDEO_FILE,
            locator = "content://private/video",
            timebase = sourceTimebase,
            metadata = SourceMetadata(wallClockStart = Instant.parse("2026-01-02T03:04:05Z")),
        )
        val anchored = ExportTimestamp.fromSource(timestamp, anchoredSource)

        assertEquals("PT1.000S", relative.toIso8601Value())
        assertEquals("2026-01-02T03:04:06.000Z", anchored.toIso8601Value())
        assertEquals(
            "2026-01-02T03:04:05.137Z",
            ExportTimestamp.fromSource(SourceTimestamp(12_345, sourceTimebase), anchoredSource).toIso8601Value(),
        )
    }

    @Test
    fun `anchored timestamps round exact source PTS to milliseconds`() {
        val timebase = SourceTimebase(1, 10_000_000_000L)
        val anchoredSource = ProjectSource(
            kind = SourceKind.VIDEO_FILE,
            locator = "content://private/video",
            timebase = timebase,
            metadata = SourceMetadata(wallClockStart = Instant.parse("1970-01-01T00:00:00Z")),
        )

        fun format(ticks: Long): String =
            ExportTimestamp.fromSource(SourceTimestamp(ticks, timebase), anchoredSource).toIso8601Value()

        assertEquals("1970-01-01T00:00:00.000Z", format(4_999_999))
        assertEquals("1970-01-01T00:00:00.001Z", format(5_000_000))
        assertEquals("1970-01-01T00:00:00.000Z", format(-5_000_000))
        assertEquals("1969-12-31T23:59:59.999Z", format(-5_000_001))
        assertEquals("1970-01-01T00:00:01.000Z", format(9_995_000_000))
    }

    @Test
    fun `anchored rounding includes fractional source wall clock`() {
        val anchoredSource = ProjectSource(
            kind = SourceKind.VIDEO_FILE,
            locator = "content://private/video",
            timebase = sourceTimebase,
            metadata = SourceMetadata(wallClockStart = Instant.parse("2026-01-02T03:04:05.999500Z")),
        )

        assertEquals(
            "2026-01-02T03:04:06.000Z",
            ExportTimestamp.fromSource(SourceTimestamp(0, sourceTimebase), anchoredSource).toIso8601Value(),
        )
    }

    @Test
    fun `timestamp source timebase must match its project source`() {
        assertThrows(IllegalArgumentException::class.java) {
            ExportTimestamp.fromSource(
                SourceTimestamp(1, SourceTimebase(1, 1_000)),
                source,
            )
        }
    }

    @Test
    fun `review status is the Track A enum and its wire values remain stable`() {
        assertEquals(
            listOf("auto_confirmed", "needs_review", "human_confirmed", "rejected"),
            RecognitionStatus.entries.map(RecognitionStatus::wireValue),
        )
        assertEquals(RecognitionStatus.NEEDS_REVIEW, record().reviewStatus)
    }

    @Test
    fun `confidence and observation count preserve domain constraints`() {
        listOf(0.0, 1.0, null).forEach { confidence ->
            record(confidence = confidence)
        }
        listOf(-0.001, 1.001, Double.NaN, Double.POSITIVE_INFINITY).forEach { confidence ->
            assertThrows(IllegalArgumentException::class.java) {
                record(confidence = confidence)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            record(observationCount = -1)
        }
    }

    @Test
    fun `request image references must belong to selected evidence and logs redact destination`() {
        val imageId = EvidenceImageId(UUID.fromString("00000000-0000-0000-0000-000000000003"))
        val unselectedImageId = EvidenceImageId(UUID.fromString("00000000-0000-0000-0000-000000000004"))
        val destination = object : UserSelectedDestination {
            override fun toString(): String = "content://private/selected-folder"
        }
        val folder = SelectedEvidenceFolder(destination, setOf(imageId))
        val request = TabularExportRequest(
            format = TabularExportFormat.CSV,
            destination = destination,
            records = listOf(record(bestVehicleImage = imageId)),
            evidenceFolder = folder,
        )

        assertEquals(setOf(imageId), request.evidenceFolder?.imageIds)
        assertFalse(request.toString().contains("content://"))
        assertFalse(folder.toString().contains("content://"))
        assertThrows(IllegalArgumentException::class.java) {
            TabularExportRequest(
                format = TabularExportFormat.XLSX,
                destination = destination,
                records = listOf(record(bestVehicleImage = unselectedImageId)),
                evidenceFolder = folder,
            )
        }
    }

    @Test
    fun `tabular export accepts both image references without an evidence folder`() {
        val vehicleImage = EvidenceImageId(UUID.randomUUID())
        val plateCrop = EvidenceImageId(UUID.randomUUID())
        val exportRecord = record(bestVehicleImage = vehicleImage, bestPlateCrop = plateCrop)
        val destination = object : UserSelectedDestination {}

        TabularExportFormat.entries.forEach { format ->
            val request = TabularExportRequest(format, destination, listOf(exportRecord))
            assertEquals(null, request.evidenceFolder)
            assertEquals(exportRecord, request.records.single())
        }
    }

    @Test
    fun `selected folder must cover vehicle and plate images across records`() {
        val vehicleImage = EvidenceImageId(UUID.randomUUID())
        val plateCrop = EvidenceImageId(UUID.randomUUID())
        val destination = object : UserSelectedDestination {}
        val records = listOf(
            record(bestVehicleImage = vehicleImage),
            record(bestPlateCrop = plateCrop),
        )

        listOf(emptySet(), setOf(vehicleImage), setOf(plateCrop)).forEach { selected ->
            assertThrows(IllegalArgumentException::class.java) {
                TabularExportRequest(
                    TabularExportFormat.CSV,
                    destination,
                    records,
                    SelectedEvidenceFolder(destination, selected),
                )
            }
        }
        val folder = SelectedEvidenceFolder(destination, setOf(vehicleImage, plateCrop))
        val request = TabularExportRequest(TabularExportFormat.CSV, destination, records, folder)
        assertEquals(folder, request.evidenceFolder)
    }

    private fun record(
        confidence: Double? = 0.5,
        observationCount: Int = 1,
        bestVehicleImage: EvidenceImageId? = null,
        bestPlateCrop: EvidenceImageId? = null,
    ) = ExportRecord(
        projectId = ProjectId.newId(),
        vehicleRecordId = VehicleResultId.newId(),
        trackId = TrackId.newId(),
        plateText = "normalized",
        plateTextRaw = "raw",
        confidence = confidence,
        reviewStatus = RecognitionStatus.NEEDS_REVIEW,
        firstSeenTimestamp = ExportTimestamp.fromSource(SourceTimestamp(0, sourceTimebase), source),
        bestFrameTimestamp = null,
        lastSeenTimestamp = ExportTimestamp.fromSource(SourceTimestamp(90_000, sourceTimebase), source),
        observationCount = observationCount,
        vehicleClass = "car",
        bestVehicleImage = bestVehicleImage,
        bestPlateCrop = bestPlateCrop,
        sourceVideoName = "video.mp4",
    )
}
