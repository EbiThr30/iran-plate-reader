package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.common.DomainError
import com.example.iranplatereader.core.common.DomainErrorCode
import com.example.iranplatereader.core.common.DomainResult
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class EvidenceImageFormat(val fileExtension: String) {
    JPEG("jpg"),
    PNG("png"),
    WEBP("webp"),
}

class ExportEvidenceImage(
    val format: EvidenceImageFormat,
    val inputStream: InputStream,
)

/** Resolves image IDs to their stored content; IDs are never treated as file paths. */
fun interface EvidenceImageSource {
    fun openImage(imageId: EvidenceImageId): ExportEvidenceImage?
}

class CsvTabularExporter(
    private val evidenceImageSource: EvidenceImageSource? = null,
) : TabularExporter {
    override val format: TabularExportFormat = TabularExportFormat.CSV

    override fun export(
        request: TabularExportRequest,
    ): DomainResult<TabularExportReceipt, DomainError> {
        if (request.format != format) return formatMismatch()
        val evidence = exportEvidence(request, evidenceImageSource)
        return try {
            val output = request.destination.openOutputStream()
                ?: return storageFailure()
            output.use { stream ->
                stream.write(CsvExportContract.utf8BomBytes)
                OutputStreamWriter(stream, StandardCharsets.UTF_8).use { writer ->
                    writer.appendLine(ExportSchema.headers.joinToString(",") { csvField(it) })
                    request.records.forEach { record ->
                        writer.appendLine(
                            record.values(evidence.exportedPaths, request.evidenceFolder != null)
                                .joinToString(",") { csvField(it.orEmpty()) },
                        )
                    }
                }
            }
            DomainResult.Success(evidence.receipt(format, request.records.size))
        } catch (_: Exception) {
            storageFailure()
        }
    }
}

/**
 * Writes a minimal OOXML workbook using only the JDK ZIP and XML facilities. Cells are inline
 * strings (except confidence and observation count), so no shared-string table is required.
 */
class XlsxTabularExporter(
    private val evidenceImageSource: EvidenceImageSource? = null,
) : TabularExporter {
    override val format: TabularExportFormat = TabularExportFormat.XLSX

    override fun export(
        request: TabularExportRequest,
    ): DomainResult<TabularExportReceipt, DomainError> {
        if (request.format != format) return formatMismatch()
        val evidence = exportEvidence(request, evidenceImageSource)
        return try {
            val output = request.destination.openOutputStream()
                ?: return storageFailure()
            ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
                zip.writeTextEntry(
                    "[Content_Types].xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""",
                )
                zip.writeTextEntry(
                    "_rels/.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""",
                )
                zip.writeTextEntry(
                    "xl/workbook.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="Export" sheetId="1" r:id="rId1"/></sheets>
</workbook>""",
                )
                zip.writeTextEntry(
                    "xl/_rels/workbook.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""",
                )
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                val writer = OutputStreamWriter(zip, StandardCharsets.UTF_8)
                writer.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                writer.append(
                    """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""",
                )
                writer.appendXlsxRow(1, ExportSchema.headers, null)
                request.records.forEachIndexed { index, record ->
                    writer.appendXlsxRow(
                        index + 2,
                        record.values(evidence.exportedPaths, request.evidenceFolder != null),
                        record,
                    )
                }
                writer.append("</sheetData></worksheet>")
                writer.flush()
                zip.closeEntry()
            }
            DomainResult.Success(evidence.receipt(format, request.records.size))
        } catch (_: Exception) {
            storageFailure()
        }
    }
}

private data class EvidenceExport(
    val exportedPaths: Map<EvidenceImageId, String>,
    val failedImageIds: List<EvidenceImageId>,
) {
    fun receipt(format: TabularExportFormat, recordCount: Int) = TabularExportReceipt(
        format = format,
        exportedRecordCount = recordCount,
        exportedEvidenceImageCount = exportedPaths.size,
        failedEvidenceImageIds = failedImageIds,
    )
}

private fun exportEvidence(
    request: TabularExportRequest,
    imageSource: EvidenceImageSource?,
): EvidenceExport {
    val folder = request.evidenceFolder ?: return EvidenceExport(emptyMap(), emptyList())
    val imageIds = request.records.flatMap { record ->
        listOfNotNull(record.bestVehicleImage, record.bestPlateCrop)
    }.distinct()
    val destination = folder.destination as? UserSelectedEvidenceDestination
    val paths = LinkedHashMap<EvidenceImageId, String>()
    val failures = linkedSetOf<EvidenceImageId>()
    imageIds.forEach { imageId ->
        val source = imageSource
        if (source == null || destination == null) {
            failures += imageId
            return@forEach
        }
        try {
            val image = source.openImage(imageId)
            if (image == null) {
                failures += imageId
                return@forEach
            }
            val relativePath = "evidence/${imageId.value}.${image.format.fileExtension}"
            image.inputStream.use { input ->
                val output = destination.openOutputStream(relativePath)
                if (output == null) {
                    failures += imageId
                    return@forEach
                }
                output.use { input.copyTo(it) }
            }
            paths[imageId] = relativePath
        } catch (_: Exception) {
            failures += imageId
        }
    }
    return EvidenceExport(paths, failures.toList())
}

private fun ExportRecord.values(
    exportedEvidencePaths: Map<EvidenceImageId, String>,
    evidenceFolderSelected: Boolean,
): List<String?> = listOf(
    projectId.toString(),
    vehicleRecordId.toString(),
    trackId.toString(),
    plateText,
    plateTextRaw,
    confidence?.toString(),
    reviewStatus.wireValue,
    firstSeenTimestamp.toIso8601Value(),
    bestFrameTimestamp?.toIso8601Value(),
    lastSeenTimestamp.toIso8601Value(),
    observationCount.toString(),
    vehicleClass,
    bestVehicleImage?.let { exportedEvidencePaths[it] ?: if (evidenceFolderSelected) null else it.toString() },
    bestPlateCrop?.let { exportedEvidencePaths[it] ?: if (evidenceFolderSelected) null else it.toString() },
    sourceVideoName,
)

private fun csvField(value: String): String {
    val prefixIndex = value.indexOfFirst { it > ' ' }
    val formulaRisk = prefixIndex >= 0 && value[prefixIndex] in "=+-@"
    val safeValue = if (formulaRisk) "'$value" else value
    return if (safeValue.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
        "\"${safeValue.replace("\"", "\"\"")}\""
    } else {
        safeValue
    }
}

private fun ZipOutputStream.writeTextEntry(name: String, text: String) {
    putNextEntry(ZipEntry(name))
    write(text.toByteArray(StandardCharsets.UTF_8))
    closeEntry()
}

private fun OutputStreamWriter.appendXlsxRow(
    rowNumber: Int,
    values: List<String?>,
    record: ExportRecord?,
) {
    append("<row r=\"$rowNumber\">")
    values.forEachIndexed { index, value ->
        if (value != null) {
            val reference = "${columnName(index + 1)}$rowNumber"
            val isNumber = record != null &&
                (index == ExportColumn.CONFIDENCE.ordinal || index == ExportColumn.OBSERVATION_COUNT.ordinal)
            if (isNumber) {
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
            codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
                codePoint in 0x20..0xD7FF ||
                codePoint in 0xE000..0xFFFD || codePoint in 0x10000..0x10FFFF ->
                result.appendCodePoint(codePoint)
        }
    }
    return result.toString()
}

private fun formatMismatch(): DomainResult.Failure<DomainError> =
    DomainResult.Failure(DomainError.OperationUnavailable(DomainErrorCode.OPERATION_UNAVAILABLE))

private fun storageFailure(): DomainResult.Failure<DomainError> =
    DomainResult.Failure(DomainError.OperationUnavailable(DomainErrorCode.STORAGE_FAILURE))
