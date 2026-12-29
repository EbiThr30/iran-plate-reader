package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.Exporter
import com.example.iranplatereader.core.model.ExportResult
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

interface ZipDestination {
    fun openOutputStream(): OutputStream?
}

/**
 * IDs and roles must come from the authoritative record owner. The exporter cannot verify
 * that a supplied image depicts the record or that the caller has not swapped its roles.
 */
data class ZipEvidenceAssociation(
    val bestFrame: EvidenceImageId,
    val plateCrop: EvidenceImageId,
)

/** Limits bound the in-memory evidence retained while constructing the embedded workbook. */
object ZipExportLimits {
    const val MAX_IMAGE_BYTES: Int = 2 * 1024 * 1024
    const val MAX_TOTAL_IMAGE_BYTES: Int = 8 * 1024 * 1024
}

private fun evidencePrefix(index: Int): String =
    "evidence/record_${(index + 1).toString().padStart(4, '0')}"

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
        (0 until evidenceRecords).forEach { index ->
            val prefix = "PlateReport/${evidencePrefix(index)}"
            requireEntry("$prefix/best_frame.jpg")
            requireEntry("$prefix/plate_crop.jpg")
            requireEntry("$prefix/metadata.json")
        }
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
    evidenceAssociations: Map<VehicleResultId, ZipEvidenceAssociation> = emptyMap(),
    private val isCancelled: () -> Boolean = { false },
    private val onFailure: () -> Unit = {},
) : Exporter {
    private val evidenceAssociations = evidenceAssociations.toMap()

    override fun export(session: ExportSession): ExportResult {
        val records = session.recordList
        val recordIds = records.map { it.id }
        require(recordIds.toSet().size == recordIds.size) { "Duplicate record IDs cannot be exported" }
        require(evidenceAssociations.keys == recordIds.toSet()) {
            "Each exported record requires an explicit evidence association and no extra associations"
        }
        val imageIds = records.flatMap { record ->
            val association = evidenceAssociations.getValue(record.id)
            listOf(association.bestFrame, association.plateCrop)
        }
        require(imageIds.toSet().size == imageIds.size) {
            "Evidence IDs must be unique across records and image roles"
        }
        records.forEach { record ->
            listOf(
                record.plateText,
                record.originalOcrText,
                record.violation,
                record.address,
            ).filterNotNull().forEach(::xmlText)
        }
        var totalImageBytes = 0
        fun load(index: Int, id: EvidenceImageId, name: String): ByteArray {
            val image = loadJpeg(index, id, name, ZipExportLimits.MAX_TOTAL_IMAGE_BYTES - totalImageBytes)
            totalImageBytes += image.size
            return image
        }
        val evidence = records.mapIndexed { index, record ->
            if (isCancelled()) throw CancellationException("Export cancelled")
            val prefix = evidencePrefix(index)
            val association = evidenceAssociations.getValue(record.id)
            RecordEvidence(
                bestFramePath = "$prefix/best_frame.jpg",
                plateCropPath = "$prefix/plate_crop.jpg",
                bestFrame = load(index, association.bestFrame, "best_frame.jpg"),
                plateCrop = load(index, association.plateCrop, "plate_crop.jpg"),
            )
        }
        if (isCancelled()) throw CancellationException("Export cancelled")
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("ZIP destination could not be opened")
        val entryNames = linkedSetOf<String>()
        var archiveSize = 0L
        var opened = false
        try {
            output.use { stream ->
                opened = true
                val countingOutput = CountingOutputStream(stream)
                ZipOutputStream(countingOutput, StandardCharsets.UTF_8).use { zip ->
                    zip.write("PlateReport/README.txt", readme())
                    entryNames += "PlateReport/README.txt"
                    zip.write("PlateReport/report.csv", csv(records, evidence))
                    entryNames += "PlateReport/report.csv"
                    zip.write("PlateReport/report.json", json(records, evidence))
                    entryNames += "PlateReport/report.json"
                    zip.write("PlateReport/report.xlsx", xlsx(records, evidence))
                    entryNames += "PlateReport/report.xlsx"
                    zip.write(
                        "PlateReport/session/session_metadata.json",
                        sessionMetadata(session, records.size),
                    )
                    entryNames += "PlateReport/session/session_metadata.json"

                    records.forEachIndexed { index, record ->
                        if (isCancelled()) throw CancellationException("Export cancelled")
                        val prefix = "PlateReport/${evidencePrefix(index)}"
                        val item = evidence[index]
                        zip.write("$prefix/best_frame.jpg", item.bestFrame)
                        entryNames += "$prefix/best_frame.jpg"
                        zip.write("$prefix/plate_crop.jpg", item.plateCrop)
                        entryNames += "$prefix/plate_crop.jpg"
                        zip.write("$prefix/metadata.json", recordMetadata(record, item))
                        entryNames += "$prefix/metadata.json"
                    }
                }
                archiveSize = countingOutput.bytesWritten
            }
        } catch (e: Exception) {
            if (opened) onFailure()
            throw e
        }

        ZipVerifier(entryNames).verify(session, records.size)
        return ExportResult(entryNames.size, archiveSize)
    }

    private fun loadJpeg(
        index: Int,
        imageId: EvidenceImageId,
        fileName: String,
        remainingBytes: Int,
    ): ByteArray {
        val context = "record ${index + 1} $fileName"
        val source = evidenceSource
            ?: throw IllegalStateException("Cannot export $context: image source is unavailable")
        try {
            val image = source.openImage(imageId)
                ?: throw IllegalStateException("Cannot export $context: image was not found")
            val bytes = image.inputStream.use { input ->
                if (image.format != EvidenceImageFormat.JPEG) {
                    throw EvidenceValidationException("Cannot export $context: JPEG is required")
                }
                readBounded(input, minOf(ZipExportLimits.MAX_IMAGE_BYTES, remainingBytes), context)
            }
            if (!bytes.hasJpegMarkers()) {
                throw IllegalStateException("Cannot export $context: image is missing JPEG boundary markers")
            }
            return bytes
        } catch (error: EvidenceValidationException) {
            throw IllegalStateException(error.message)
        } catch (_: IOException) {
            throw IllegalStateException("Cannot export $context: image read failed")
        }
    }

    private fun readBounded(input: InputStream, limit: Int, context: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer, 0, minOf(buffer.size, limit - output.size() + 1))
            if (count < 0) break
            if (count == 0) {
                throw EvidenceValidationException("Cannot export $context: image stream did not make progress")
            }
            if (output.size() + count > limit) {
                throw EvidenceValidationException("Cannot export $context: evidence exceeds the per-image or total byte limit")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readme(): ByteArray =
        """PlateReport
This archive contains a tabular report and per-record evidence images.
The text reports use UTF-8; the CSV file includes a BOM for Excel compatibility.
Evidence links are relative to the PlateReport folder. Each record includes its source metadata.
Evidence IDs and image roles are supplied by the caller; JPEG boundary markers are checked, not image decoding.
Exports are limited to 2 MiB per image and 8 MiB total image bytes.
Capture date, time and source type are blank because the session does not provide them.
CSV fields beginning with formula operators or control characters are prefixed with an apostrophe;
the JSON report retains the original values.
""".toByteArray(StandardCharsets.UTF_8)

    private fun csv(records: List<VehicleResult>, evidence: List<RecordEvidence>): ByteArray {
        val header = listOf(
            "شماره پلاک",
            "متن خام OCR",
            "پلاک تأییدشده",
            "نوع تخلف",
            "آدرس",
            "مختصات GPS",
            "تاریخ",
            "ساعت",
            "نوع منبع",
            "اطمینان",
            "وضعیت بازبینی",
            "نام فایل مدرک",
            "شناسه رکورد",
        )
        val rows = records.mapIndexed { index, record ->
            recordValues(record, evidence[index]).joinToString(",") { csvField(it.orEmpty()) }
        }
        return CsvExportContract.utf8BomBytes +
            (header.joinToString(",") { csvField(it) } + "\n" + rows.joinToString("\n"))
                .toByteArray(StandardCharsets.UTF_8)
    }

    private fun recordValues(record: VehicleResult, evidence: RecordEvidence): List<String?> {
        return listOf(
            record.plateText,
            record.originalOcrText,
            record.plateText,
            record.violation,
            record.address,
            if (record.gpsLat != null && record.gpsLon != null) "${record.gpsLat},${record.gpsLon}" else null,
            null,
            null,
            null,
            record.confidence?.toString(),
            record.status.wireValue,
            "${evidence.bestFramePath};${evidence.plateCropPath}",
            record.id.toString(),
        )
    }

    private fun csvField(value: String): String {
        val firstNonSpace = value.indexOfFirst { it != ' ' }
        val risky = firstNonSpace >= 0 &&
            (value[firstNonSpace] in "=+-@" || Character.isISOControl(value[firstNonSpace]))
        val safe = if (risky) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else safe
    }

    private fun json(records: List<VehicleResult>, evidence: List<RecordEvidence>): ByteArray =
        records.mapIndexed { index, record ->
            recordMetadata(record, evidence[index]).toString(StandardCharsets.UTF_8)
        }.joinToString(prefix = "[", postfix = "]", separator = ",")
            .toByteArray(StandardCharsets.UTF_8)

    private fun sessionMetadata(session: ExportSession, recordCount: Int): ByteArray =
        """{"projectId":${jsonString(session.projectId.toString())},"recordCount":${jsonString(recordCount.toString())}}"""
            .toByteArray(StandardCharsets.UTF_8)

    private fun recordMetadata(record: VehicleResult, evidence: RecordEvidence): ByteArray {
        val fields = linkedMapOf<String, String?>(
            "recordId" to record.id.toString(),
            "trackId" to record.trackId.toString(),
            "plateText" to record.plateText,
            "normalizedOcrText" to record.normalizedOcrText,
            "rawOcr" to record.originalOcrText,
            "confidence" to record.confidence?.toString(),
            "reviewStatus" to record.status.wireValue,
            "violation" to record.violation,
            "address" to record.address,
            "gpsLat" to record.gpsLat?.toString(),
            "gpsLon" to record.gpsLon?.toString(),
            "reviewedAt" to record.reviewedAt?.toString(),
        )
        val values = fields.entries.joinToString(",") { (key, value) ->
            "${jsonString(key)}:${value?.let(::jsonString) ?: "null"}"
        }
        return """{$values,"evidence":{"bestFrame":${jsonString(evidence.bestFramePath)},"plateCrop":${jsonString(evidence.plateCropPath)}}}"""
            .toByteArray(StandardCharsets.UTF_8)
    }

    private fun jsonString(value: String): String =
        buildString(value.length + 2) {
            append('"')
            value.forEach { character ->
                when (character) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\b' -> append("\\b")
                    '\u000C' -> append("\\f")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (character < ' ') {
                        append("\\u%04x".format(character.code))
                    } else {
                        append(character)
                    }
                }
            }
            append('"')
        }

    private fun xlsx(records: List<VehicleResult>, evidence: List<RecordEvidence>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
            zip.write(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="jpg" ContentType="image/jpeg"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>
</Types>""",
            )
            zip.write(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""",
            )
            zip.write(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="Export" sheetId="1" r:id="rId1"/></sheets>
</workbook>""",
            )
            zip.write(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""",
            )
            zip.write(
                "xl/worksheets/sheet1.xml",
                worksheetXml(records, evidence),
            )
            zip.write(
                "xl/worksheets/_rels/sheet1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
</Relationships>""",
            )
            zip.write("xl/drawings/drawing1.xml", drawingXml(records.size))
            zip.write(
                "xl/drawings/_rels/drawing1.xml.rels",
                drawingRelationships(records.size),
            )
            evidence.forEachIndexed { index, item ->
                val imageNumber = index * 2 + 1
                zip.write("xl/media/image$imageNumber.jpg", item.bestFrame)
                zip.write("xl/media/image${imageNumber + 1}.jpg", item.plateCrop)
            }
        }
        return output.toByteArray()
    }

    private fun worksheetXml(records: List<VehicleResult>, evidence: List<RecordEvidence>): ByteArray {
        val headers = listOf(
            "شماره پلاک",
            "متن خام OCR",
            "پلاک تأییدشده",
            "نوع تخلف",
            "آدرس",
            "مختصات GPS",
            "تاریخ",
            "ساعت",
            "نوع منبع",
            "اطمینان",
            "وضعیت بازبینی",
            "نام فایل مدرک",
            "شناسه رکورد",
        )
        val rows = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><cols><col min="14" max="15" width="16" customWidth="1"/></cols><sheetData>""")
            appendXlsxRow(1, headers, false)
            records.forEachIndexed { index, record ->
                appendXlsxRow(index + 2, recordValues(record, evidence[index]), true)
            }
            append("</sheetData><drawing r:id=\"rId1\"/></worksheet>")
        }
        return rows.toByteArray(StandardCharsets.UTF_8)
    }

    private fun StringBuilder.appendXlsxRow(rowNumber: Int, values: List<String?>, record: Boolean) {
        append("<row r=\"$rowNumber\"")
        if (record) append(" ht=\"48\" customHeight=\"1\"")
        append(">")
        values.forEachIndexed { index, value ->
            if (value != null) {
                val reference = "${columnName(index + 1)}$rowNumber"
                if (record && index == 9) {
                    append("<c r=\"$reference\"><v>").append(xmlText(value)).append("</v></c>")
                } else {
                    append("<c r=\"$reference\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(xmlText(value))
                        .append("</t></is></c>")
                }
            }
        }
        append("</row>")
    }

    private fun drawingXml(recordCount: Int): ByteArray {
        val xml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            repeat(recordCount) { index ->
                val row = index + 1
                appendDrawingAnchor(row, index * 2 + 1, index * 2 + 1, "best_frame")
                appendDrawingAnchor(row, index * 2 + 2, index * 2 + 2, "plate_crop")
            }
            append("</xdr:wsDr>")
        }
        return xml.toByteArray(StandardCharsets.UTF_8)
    }

    private fun StringBuilder.appendDrawingAnchor(row: Int, pictureId: Int, relId: Int, label: String) {
        val column = if (label == "best_frame") 13 else 14
        append(
            """<xdr:oneCellAnchor><xdr:from><xdr:col>$column</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>$row</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:ext cx="952500" cy="571500"/><xdr:pic><xdr:nvPicPr><xdr:cNvPr id="$pictureId" name="record_${row.toString().padStart(4, '0')}_$label.jpg"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip r:embed="rId$relId"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="952500" cy="571500"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor>""",
        )
    }

    private fun drawingRelationships(recordCount: Int): ByteArray {
        val relationships = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            repeat(recordCount * 2) { index ->
                val imageNumber = index + 1
                append("""<Relationship Id="rId$imageNumber" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$imageNumber.jpg"/>""")
            }
            append("</Relationships>")
        }
        return relationships.toByteArray(StandardCharsets.UTF_8)
    }

    private fun columnName(column: Int): String {
        var value = column
        val result = StringBuilder()
        while (value > 0) {
            val remainder = (value - 1) % 26
            result.append(('A'.code + remainder).toChar())
            value = (value - 1) / 26
        }
        return result.reverse().toString()
    }

    private fun xmlText(value: String): String {
        val result = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            index += Character.charCount(codePoint)
            when {
                codePoint == '&'.code -> result.append("&amp;")
                codePoint == '<'.code -> result.append("&lt;")
                codePoint == '>'.code -> result.append("&gt;")
                codePoint == '"'.code -> result.append("&quot;")
                codePoint == '\''.code -> result.append("&apos;")
                codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
                    codePoint in 0x20..0xD7FF ||
                    codePoint in 0xE000..0xFFFD || codePoint in 0x10000..0x10FFFF ->
                    result.appendCodePoint(codePoint)
                else -> throw IllegalArgumentException("Report contains a character unsupported by XML 1.0")
            }
        }
        return result.toString()
    }

    private fun ByteArray.hasJpegMarkers(): Boolean =
        size >= 4 &&
            this[0] == 0xFF.toByte() &&
            this[1] == 0xD8.toByte() &&
            this[size - 2] == 0xFF.toByte() &&
            this[size - 1] == 0xD9.toByte()

    private fun ZipOutputStream.write(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun ZipOutputStream.write(name: String, text: String) =
        write(name, text.toByteArray(StandardCharsets.UTF_8))

    private data class RecordEvidence(
        val bestFramePath: String,
        val plateCropPath: String,
        val bestFrame: ByteArray,
        val plateCrop: ByteArray,
    )

    private class EvidenceValidationException(message: String) : IllegalStateException(message)

    private class CountingOutputStream(output: OutputStream) : OutputStream() {
        private val delegate = output
        var bytesWritten: Long = 0
            private set

        override fun write(value: Int) {
            delegate.write(value)
            bytesWritten++
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            delegate.write(buffer, offset, length)
            bytesWritten += length
        }

        override fun flush() = delegate.flush()

        override fun close() = delegate.close()
    }
}
