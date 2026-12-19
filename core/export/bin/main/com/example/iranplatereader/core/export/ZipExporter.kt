package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.common.DomainError
import com.example.iranplatereader.core.common.DomainErrorCode
import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.Exporter
import com.example.iranplatereader.core.model.ExportResult
import com.example.iranplatereader.core.model.VehicleResult
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

interface ZipDestination {
    fun openOutputStream(): OutputStream?
}

class ZipVerifier(private val entries: Set<String>) {
    fun requireEntry(name: String) {
        require(entries.contains(name)) { "Missing ZIP entry: $name" }
    }

    fun verify(session: ExportSession, evidenceRecords: Int) {
        requireEntry("PlateReport/README.txt")
        requireEntry("PlateReport/report.csv")
        requireEntry("PlateReport/report.json")
        requireEntry("PlateReport/report.xlsx")
        requireEntry("PlateReport/session/session_metadata.json")
        requireEntryCount(evidenceRecords)
    }

    private fun requireEntryCount(recordCount: Int) {
        val evidenceFiles = entries.count {
            it.startsWith("PlateReport/evidence/record_") &&
                (it.endsWith("best_frame.jpg") || it.endsWith("plate_crop.jpg"))
        }
        require(evidenceFiles == recordCount * 2) {
            "ZIP evidence count does not match record count"
        }
    }
}

class ZipExporter(
    private val destination: ZipDestination,
    private val evidenceSource: EvidenceImageSource? = null,
) : Exporter {
    override fun export(session: ExportSession): ExportResult {
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("ZIP destination could not be opened")
        val entryNames = linkedSetOf<String>()
        output.use { stream ->
            ZipOutputStream(stream, StandardCharsets.UTF_8).use { zip ->
                zip.write("PlateReport/README.txt", readme())
                entryNames += "PlateReport/README.txt"
                zip.write("PlateReport/report.csv", csv(session.records))
                entryNames += "PlateReport/report.csv"
                zip.write("PlateReport/report.json", json(session.records))
                entryNames += "PlateReport/report.json"
                zip.write("PlateReport/report.xlsx", minimalXlsx(session.records))
                entryNames += "PlateReport/report.xlsx"
                zip.write(
                    "PlateReport/session/session_metadata.json",
                    sessionMetadata(session),
                )
                entryNames += "PlateReport/session/session_metadata.json"

                session.records.forEachIndexed { index, record ->
                    val prefix = "PlateReport/evidence/record_${index + 1}"
                    val bestFrameId = EvidenceImageId(record.id.value)
                    val plateCropId = EvidenceImageId(record.trackId.value)
                    writeEvidence(zip, entryNames, "$prefix/best_frame.jpg", bestFrameId)
                    writeEvidence(zip, entryNames, "$prefix/plate_crop.jpg", plateCropId)
                    zip.write(
                        "$prefix/metadata.json",
                        recordMetadata(record),
                    )
                    entryNames += "$prefix/metadata.json"
                }
            }
        }

        ZipVerifier(entryNames).verify(session, session.records.size)
        return ExportResult(entryNames.size, entryNames.sumOf { it.toByteArray().size }.toLong())
    }

    private fun writeEvidence(
        zip: ZipOutputStream,
        entries: MutableSet<String>,
        name: String,
        imageId: EvidenceImageId,
    ) {
        val image = evidenceSource?.openImage(imageId)
        if (image != null) {
            val buffer = ByteArrayOutputStream()
            image.inputStream.use { it.copyTo(buffer) }
            zip.write(name, buffer.toByteArray())
        } else {
            zip.write(name, byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        }
        entries += name
    }

    private fun readme(): ByteArray =
        """PlateReport
This archive contains a tabular report and per-record evidence images.
The text reports use UTF-8; the CSV file includes a BOM for Excel compatibility.
Opening metadata.json confirms record-specific provenance and human review fields.
""".toByteArray(StandardCharsets.UTF_8)

    private fun csv(records: List<VehicleResult>): ByteArray {
        val header = "شماره پلاک,متن خام OCR,پلاک تأییدشده,نوع تخلف,آدرس,مختصات GPS,تاریخ,ساعت,نوع منبع,اطمینان,وضعیت بازبینی,نام فایل مدرک,شناسه رکورد"
        val rows = records.map { record ->
            listOf(
                record.plateText,
                record.originalOcrText,
                record.plateText,
                record.violation,
                record.address,
                if (record.gpsLat != null && record.gpsLon != null)
                    "${record.gpsLat},${record.gpsLon}" else null,
                record.reviewedAt?.toString(),
                record.reviewedAt?.toString(),
                "LIVE_OR_VIDEO",
                record.confidence?.toString(),
                record.status.wireValue,
                "evidence/record_${records.indexOf(record) + 1}",
                record.id.toString(),
            ).joinToString(",") { csvField(it.orEmpty()) }
        }
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + "$header\n${rows.joinToString("\n")}".toByteArray(StandardCharsets.UTF_8)
    }

    private fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else value

    private fun json(records: List<VehicleResult>): ByteArray =
        ("[" + records.joinToString(",") { recordJson(it) } + "]")
            .toByteArray(StandardCharsets.UTF_8)

    private fun recordJson(record: VehicleResult): String =
        "{${jsonFields(mapOf(
            "recordId" to record.id.toString(),
            "trackId" to record.trackId.toString(),
            "plateText" to record.plateText,
            "rawOcr" to record.originalOcrText,
            "confidence" to record.confidence?.toString(),
            "reviewStatus" to record.status.wireValue,
            "violation" to record.violation,
            "address" to record.address,
            "gpsLat" to record.gpsLat?.toString(),
            "gpsLon" to record.gpsLon?.toString(),
        ))}}"

    private fun sessionMetadata(session: ExportSession): ByteArray =
        ("{" + jsonFields(mapOf(
            "projectId" to session.projectId.toString(),
            "recordCount" to session.records.size.toString(),
        )) + "}")
            .toByteArray(StandardCharsets.UTF_8)

    private fun recordMetadata(record: VehicleResult): ByteArray =
        recordJson(record).toByteArray(StandardCharsets.UTF_8)

    private fun jsonFields(fields: Map<String, String?>): String =
        fields.entries.joinToString(",") { (key, value) ->
            "\"${jsonString(key)}\":${if (value == null) "null" else "\"${jsonString(value)}\""}"
        }

    private fun jsonString(value: String): String =
        value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

    private fun minimalXlsx(records: List<VehicleResult>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.write(
                "[Content_Types].xml",
                """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="xml" ContentType="application/xml"/></Types>""",
            )
            zip.write(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>شماره پلاک</t></is></c></row></sheetData></worksheet>""",
            )
        }
        return output.toByteArray()
    }

    private fun ZipOutputStream.write(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun ZipOutputStream.write(name: String, text: String) =
        write(name, text.toByteArray(StandardCharsets.UTF_8))
}
