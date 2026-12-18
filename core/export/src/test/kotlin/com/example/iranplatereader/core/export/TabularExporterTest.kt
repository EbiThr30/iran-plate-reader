package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipInputStream

class TabularExporterTest {
    private val timebase = SourceTimebase(1, 1_000)
    private val source = ProjectSource(SourceKind.VIDEO_FILE, "private", timebase)

    @Test
    fun `CSV emits BOM header Persian text and RFC 4180 escaped values`() {
        val destination = MemoryDestination()
        val row = record().copy(
            plateText = "الف, \"ب\"\nج",
            plateTextRaw = "خام",
            firstSeenTimestamp = ExportTimestamp.fromSource(SourceTimestamp(1_234, timebase), source),
        )

        val result = CsvTabularExporter().export(
            TabularExportRequest(TabularExportFormat.CSV, destination, listOf(row)),
        )

        assertTrue(result is DomainResult.Success)
        val bytes = destination.bytes.toByteArray()
        assertArrayEquals(CsvExportContract.utf8BomBytes, bytes.copyOfRange(0, 3))
        val csv = String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        assertTrue(csv.startsWith(ExportSchema.headers.joinToString(",") + "\n"))
        assertTrue(csv.contains("\"الف, \"\"ب\"\"\nج\""))
        assertTrue(csv.contains("PT1.234S"))
        assertTrue(csv.contains("خام"))
    }

    @Test
    fun `empty CSV and XLSX still produce valid header-only documents`() {
        val csvDestination = MemoryDestination()
        val csvResult = CsvTabularExporter().export(
            TabularExportRequest(TabularExportFormat.CSV, csvDestination, emptyList()),
        )
        assertEquals(0, (csvResult as DomainResult.Success).value.exportedRecordCount)
        assertTrue(
            String(csvDestination.bytes.toByteArray(), 3, csvDestination.bytes.size() - 3, StandardCharsets.UTF_8)
                .trimEnd()
                .endsWith(ExportSchema.headers.joinToString(",")),
        )

        val xlsxDestination = MemoryDestination()
        val xlsxResult = XlsxTabularExporter().export(
            TabularExportRequest(TabularExportFormat.XLSX, xlsxDestination, emptyList()),
        )
        assertEquals(0, (xlsxResult as DomainResult.Success).value.exportedRecordCount)
        val entries = unzip(xlsxDestination.bytes.toByteArray())
        assertTrue(entries.keys.containsAll(listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/worksheets/sheet1.xml",
        )))
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("project_id"))
        assertFalse(sheet.contains("<row r=\"2\">"))
    }

    @Test
    fun `XLSX inline strings preserve Persian XML text and numeric cells`() {
        val destination = MemoryDestination()
        val result = XlsxTabularExporter().export(
            TabularExportRequest(
                TabularExportFormat.XLSX,
                destination,
                listOf(record().copy(plateText = "الف & <ب>", confidence = 0.75)),
            ),
        )

        assertTrue(result is DomainResult.Success)
        val sheet = unzip(destination.bytes.toByteArray()).getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("الف &amp; &lt;ب&gt;"))
        assertTrue(sheet.contains("""<c r="F2"><v>0.75</v></c>"""))
        assertTrue(sheet.contains("""<c r="K2"><v>1</v></c>"""))
        assertTrue(sheet.contains("first_seen_timestamp"))
    }

    @Test
    fun `CSV neutralizes spreadsheet formulas and XLSX strips invalid XML controls`() {
        val csvDestination = MemoryDestination()
        val csvResult = CsvTabularExporter().export(
            TabularExportRequest(
                TabularExportFormat.CSV,
                csvDestination,
                listOf(
                    record().copy(sourceVideoName = "=HYPERLINK(\"evil\")"),
                    record().copy(sourceVideoName = "+SUM(1,1)"),
                    record().copy(sourceVideoName = "-2+3"),
                    record().copy(sourceVideoName = "@SUM(1,1)"),
                    record().copy(sourceVideoName = "\t=SUM(1,1)"),
                    record().copy(sourceVideoName = "\r=SUM(1,1)"),
                ),
            ),
        )
        assertTrue(csvResult is DomainResult.Success)
        val csv = String(csvDestination.bytes.toByteArray(), 3, csvDestination.bytes.size() - 3, StandardCharsets.UTF_8)
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"evil\"\")\""))
        assertTrue(csv.contains("'+SUM(1,1)"))
        assertTrue(csv.contains("'-2+3"))
        assertTrue(csv.contains("'@SUM(1,1)"))
        assertTrue(csv.contains("'\t=SUM(1,1)"))
        assertTrue(csv.contains("\"'\r=SUM(1,1)\""))

        val xlsxDestination = MemoryDestination()
        val xlsxResult = XlsxTabularExporter().export(
            TabularExportRequest(
                TabularExportFormat.XLSX,
                xlsxDestination,
                listOf(record().copy(sourceVideoName = "bad\u000bname")),
            ),
        )
        assertTrue(xlsxResult is DomainResult.Success)
        val sheet = unzip(xlsxDestination.bytes.toByteArray()).getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("badname"))
        assertFalse(sheet.contains("\u000b"))
    }

    @Test
    fun `selected evidence is copied once and failed images are reported without failing the table`() {
        val vehicle = EvidenceImageId(UUID.randomUUID())
        val plate = EvidenceImageId(UUID.randomUUID())
        val tabularDestination = MemoryDestination()
        val evidenceDestination = MemoryEvidenceDestination()
        val selectedFolder = SelectedEvidenceFolder(evidenceDestination, setOf(vehicle, plate))
        val request = TabularExportRequest(
            TabularExportFormat.CSV,
            tabularDestination,
            listOf(
                record().copy(bestVehicleImage = vehicle, bestPlateCrop = plate),
                record().copy(bestVehicleImage = vehicle),
            ),
            selectedFolder,
        )
        val exporter = CsvTabularExporter(
            EvidenceImageSource { id ->
                if (id == vehicle) {
                    ExportEvidenceImage(EvidenceImageFormat.PNG, ByteArrayInputStream(byteArrayOf(1, 2, 3)))
                } else {
                    null
                }
            },
        )

        val result = exporter.export(request) as DomainResult.Success

        assertEquals(1, result.value.exportedEvidenceImageCount)
        assertEquals(listOf(plate), result.value.failedEvidenceImageIds)
        assertArrayEquals(
            byteArrayOf(1, 2, 3),
            evidenceDestination.files.getValue("evidence/${vehicle.value}.png").toByteArray(),
        )
        val csv = String(tabularDestination.bytes.toByteArray(), 3, tabularDestination.bytes.size() - 3, StandardCharsets.UTF_8)
        assertTrue(csv.contains("evidence/${vehicle.value}.png"))
        assertFalse(csv.contains("evidence/${plate.value}."))
    }

    private fun record() = ExportRecord(
        projectId = ProjectId.newId(),
        vehicleRecordId = VehicleResultId.newId(),
        trackId = TrackId.newId(),
        plateText = "normalized",
        plateTextRaw = "raw",
        confidence = 0.5,
        reviewStatus = RecognitionStatus.NEEDS_REVIEW,
        firstSeenTimestamp = ExportTimestamp.fromSource(SourceTimestamp(0, timebase), source),
        bestFrameTimestamp = null,
        lastSeenTimestamp = ExportTimestamp.fromSource(SourceTimestamp(90, timebase), source),
        observationCount = 1,
        vehicleClass = "car",
        bestVehicleImage = null,
        bestPlateCrop = null,
        sourceVideoName = "video.mp4",
    )

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes), StandardCharsets.UTF_8).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(StandardCharsets.UTF_8)
            }
        }
        return entries
    }

    private class MemoryDestination : UserSelectedDestination {
        val bytes = ByteArrayOutputStream()

        override fun openOutputStream() = bytes
    }

    private class MemoryEvidenceDestination : UserSelectedEvidenceDestination {
        val files = linkedMapOf<String, ByteArrayOutputStream>()

        override fun openOutputStream() = ByteArrayOutputStream()

        override fun openOutputStream(relativePath: String): ByteArrayOutputStream {
            val output = ByteArrayOutputStream()
            files[relativePath] = output
            return output
        }
    }
}
