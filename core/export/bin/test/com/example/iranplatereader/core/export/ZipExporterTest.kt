package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ZipExporterTest {
    private fun record(index: Int): VehicleResult = VehicleResult(
        id = VehicleResultId.newId(),
        trackId = TrackId.newId(),
        selectedObservationId = null,
        originalOcrText = "raw-$index",
        normalizedOcrText = "plate-$index",
        plateText = "plate-$index",
        confidence = 0.8,
        status = RecognitionStatus.NEEDS_REVIEW,
        violation = "توقف دوبله",
        address = "تهران",
    )

    @Test
    fun zipContainsReportsEvidenceAndMetadata() {
        val output = ByteArrayOutputStream()
        val exporter = ZipExporter(object : ZipDestination {
            override fun openOutputStream() = output
        }, EvidenceImageSource { ExportEvidenceImage(
            EvidenceImageFormat.PNG,
            ByteArrayInputStream(byteArrayOf(1, 2, 3)),
        ) })

        val session = ExportSession(
            projectId = ProjectId.newId(),
            records = listOf(record(1), record(2), record(3)),
        )
        val result = exporter.export(session)

        val names = ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name }.toSet()
        }
        assertTrue(names.contains("PlateReport/report.csv"))
        assertTrue(names.contains("PlateReport/report.json"))
        assertTrue(names.contains("PlateReport/report.xlsx"))
        assertTrue(names.contains("PlateReport/README.txt"))
        assertTrue(names.contains("PlateReport/session/session_metadata.json"))
        assertEquals(6, names.count {
            it.startsWith("PlateReport/evidence/record_") &&
                (it.endsWith("best_frame.jpg") || it.endsWith("plate_crop.jpg"))
        })
        assertTrue(result.fileCount >= 13)

        val csv = names.joinToString()
        assertTrue(output.toByteArray().isNotEmpty())
    }

    @Test
    fun csvHasUtf8Bom() {
        val output = ByteArrayOutputStream()
        val exporter = ZipExporter(object : ZipDestination {
            override fun openOutputStream() = output
        })
        exporter.export(ExportSession(ProjectId.newId(), listOf(record(1))))
        val namesAndBytes = ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.associate { entry ->
                entry.name to zip.readBytes()
            }
        }
        val csv = namesAndBytes["PlateReport/report.csv"]!!
        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), csv.copyOfRange(0, 3))
    }

    @Test
    fun missingDestinationFails() {
        val exporter = ZipExporter(object : ZipDestination {
            override fun openOutputStream() = null
        })
        try {
            exporter.export(ExportSession(ProjectId.newId(), emptyList()))
            throw AssertionError("Expected failure")
        } catch (error: IllegalStateException) {
            assertTrue(error.message.orEmpty().contains("destination"))
        }
    }
}
