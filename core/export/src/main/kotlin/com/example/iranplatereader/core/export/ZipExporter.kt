package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.Exporter
import com.example.iranplatereader.core.model.ExportResult
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

interface ZipDestination {
    fun openOutputStream(): OutputStream?
}

/** An observation of the owning record's track; the caller must scope these to the selection. */
data class ZipObservationRow(
    val id: ObservationId,
    val timestamp: SourceTimestamp,
    val rawOcr: String,
    val normalizedOcr: String?,
    val confidence: Double,
    val status: String,
)

/** Pair numbers are local to the selected export; never carry an unselected partner's ID. */
data class ZipDuplicateDecisionRow(val pairNumber: Int, val action: String, val decidedAtMillis: Long) {
    init {
        require(pairNumber > 0)
        require(action in setOf("MERGE", "KEEP_SEPARATE", "UNDO"))
    }
}

/**
 * IDs and roles must come from the authoritative record owner. The exporter cannot verify
 * that a supplied image depicts the record or that the caller has not swapped its roles.
 */
data class ZipEvidenceAssociation(
    val bestFrame: EvidenceImageId,
    val plateCrop: EvidenceImageId,
    val sourceKind: com.example.iranplatereader.core.model.SourceKind? = null,
    val frameTimestamp: ExportTimestamp? = null,
    val firstSeenTimestamp: ExportTimestamp? = null,
    val lastSeenTimestamp: ExportTimestamp? = null,
    val observationCount: Int? = null,
    val duplicateDecisions: String? = null,
    val observationTimes: String? = null,
    val observations: List<ZipObservationRow> = emptyList(),
    val decisionHistory: List<ZipDuplicateDecisionRow> = emptyList(),
)

/** Limits bound the in-memory evidence retained while constructing the embedded workbook. */
object ZipExportLimits {
    const val MAX_IMAGE_BYTES: Int = 2 * 1024 * 1024
    const val MAX_TOTAL_IMAGE_BYTES: Int = 8 * 1024 * 1024
}

private const val MAX_WORKSHEET_RECORDS = 1_048_575 // Excel row count minus the header.
private const val MAX_WORKSHEET_CELL_CHARS = 32_767

private fun imageName(bestFrame: Boolean): String = if (bestFrame) "best_frame.jpg" else "plate_crop.jpg"

private fun evidencePrefix(index: Int): String =
    "evidence/record_${(index + 1).toString().padStart(4, '0')}"

class ZipVerifier(private val entries: Set<String>) {
    fun requireEntry(name: String) {
        require(entries.contains(name)) { "Missing ZIP entry: $name" }
    }

    fun verify(session: ExportSession, evidenceRecords: Int) {
        requireEntry("PlateReport/README.txt")
        requireEntry("PlateReport/report.csv")
        requireEntry("PlateReport/Observations.csv")
        requireEntry("PlateReport/DuplicateDecisions.csv")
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
    private val checkCancelled: () -> Unit = {},
) : Exporter {
    private val evidenceAssociations = evidenceAssociations.toMap()

    /** Validate the same evidence contract before writing table-only exports. */
    fun validateEvidence(session: ExportSession) {
        preflightEvidence(session.recordList)
    }

    /** Standalone local table: same reviewed row projection as ZIP, no nonexistent sidecar links. */
    fun exportCsv(session: ExportSession): Long {
        val records = session.recordList
        require(records.isNotEmpty()) { "CSV requires an explicit selection" }
        require(records.all { it.status == RecognitionStatus.HUMAN_CONFIRMED }) {
            "CSV requires manually approved records"
        }
        // Keep the existing evidence preflight and byte limits before opening the destination.
        val files = preflightEvidence(records)
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("CSV destination could not be opened")
        val counted = CountingOutputStream(output)
        counted.use { writeCsv(it, session, files, archiveLinks = false) }
        return counted.bytesWritten
    }

    fun exportWorkbook(session: ExportSession): Long {
        val records = session.recordList
        validateWorksheetCells(records)
        val evidence = prepareEvidence(records)
        checkCancelled()
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("XLSX destination could not be opened")
        val counted = CountingOutputStream(output)
        // The app supplies its private stage; avoid a second full in-memory workbook copy.
        writeWorkbook(counted, session, evidence.map { it.files }, archiveLinks = false) { index, bestFrame ->
            if (bestFrame) evidence[index].bestFrame else evidence[index].plateCrop
        }
        checkCancelled()
        return counted.bytesWritten
    }

    /**
     * Standalone reviewed workbook with the same bounded, per-image streaming contract
     * as the ZIP. Each evidence source must return a fresh stream on every open.
     * The app stages the completed workbook before writing to the selected document.
     */
    fun exportWorkbookStreaming(session: ExportSession): Long {
        val records = session.recordList
        require(records.isNotEmpty()) { "XLSX requires an explicit selection" }
        require(records.all { it.status == RecognitionStatus.HUMAN_CONFIRMED }) {
            "XLSX requires manually approved records"
        }
        validateWorksheetCells(records)
        val files = evidenceFiles(records)
        val load = preflightStreamingEvidence(files)
        checkCancelled()
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("XLSX destination could not be opened")
        val counted = CountingOutputStream(output)
        writeWorkbook(counted, session, files, archiveLinks = false, load = load)
        checkCancelled()
        return counted.bytesWritten
    }

    override fun export(session: ExportSession): ExportResult {
        validateWorksheetCells(session.recordList)
        val evidence = prepareEvidence(session.recordList)
        return writeArchive(session, evidence.map { it.files }, streaming = false) { index, bestFrame ->
            if (bestFrame) evidence[index].bestFrame else evidence[index].plateCrop
        }
    }

    /**
     * Export only the records in the supplied, already approved selection. Evidence sources must
     * return a fresh stream on each open and keep the selected image IDs readable and immutable
     * until export completes. Preflight validates all images before opening the destination.
     * Each subsequent pass retains at most one bounded JPEG at a time: the ZIP and nested XLSX
     * do not need an in-memory copy of the complete archive.
     */
    fun exportStreaming(session: ExportSession): ExportResult {
        val records = session.recordList
        require(records.isNotEmpty()) { "ZIP requires an explicit selection" }
        require(records.all { it.status == RecognitionStatus.HUMAN_CONFIRMED }) {
            "ZIP requires manually approved records"
        }
        validateWorksheetCells(records)
        val files = evidenceFiles(records)
        val load = preflightStreamingEvidence(files)
        return writeArchive(session, files, streaming = true, load)
    }

    private fun writeArchive(
        session: ExportSession,
        files: List<EvidenceFiles>,
        streaming: Boolean,
        load: (index: Int, bestFrame: Boolean) -> ByteArray,
    ): ExportResult {
        val records = session.recordList
        checkCancelled()
        val output = destination.openOutputStream()
            ?: throw IllegalStateException("ZIP destination could not be opened")
        val entryNames = linkedSetOf<String>()
        val countingOutput = CountingOutputStream(output)
        ZipOutputStream(countingOutput, StandardCharsets.UTF_8).use { zip ->
            fun entry(name: String, content: () -> Unit) {
                checkCancelled()
                zip.putNextEntry(ZipEntry(name))
                content()
                zip.closeEntry()
                entryNames += name
            }
            entry("PlateReport/README.txt") { zip.utf8(readme(streaming)) }
            entry("PlateReport/report.csv") { writeCsv(zip, session, files) }
            entry("PlateReport/Observations.csv") { writeObservationHistory(zip, session, files) }
            entry("PlateReport/DuplicateDecisions.csv") { writeDecisionHistory(zip, session, files) }
            entry("PlateReport/report.json") {
                zip.utf8("[")
                records.forEachIndexed { index, record ->
                    if (index > 0) zip.utf8(",")
                    zip.write(recordMetadata(record, files[index]))
                }
                zip.utf8("]")
            }
            entry("PlateReport/session/session_metadata.json") { zip.write(sessionMetadata(session, records.size)) }
            if (streaming) zip.setLevel(Deflater.NO_COMPRESSION)
            entry("PlateReport/report.xlsx") {
                writeWorkbook(NonClosingOutputStream(zip), session, files, load = load)
            }
            records.forEachIndexed { index, record ->
                val item = files[index]
                entry("PlateReport/${item.bestFramePath}") { zip.write(load(index, true)) }
                entry("PlateReport/${item.plateCropPath}") { zip.write(load(index, false)) }
                if (streaming) zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                entry("PlateReport/${evidencePrefix(index)}/metadata.json") {
                    zip.write(recordMetadata(record, item))
                }
                if (streaming) zip.setLevel(Deflater.NO_COMPRESSION)
            }
        }
        checkCancelled()
        ZipVerifier(entryNames).verify(session, records.size)
        return ExportResult(entryNames.size, countingOutput.bytesWritten)
    }

    /** Fixed text columns cannot exceed Excel's cell length; continue histories in
     * dedicated columns instead. Reject oversized fixed cells before opening output. */
    private fun validateWorksheetCells(records: List<VehicleResult>) {
        require(records.size <= MAX_WORKSHEET_RECORDS) { "Selection exceeds the Excel row limit" }
        records.forEach { record ->
            checkCancelled()
            require(listOf(record.plateText, record.originalOcrText, record.violation, record.address)
                .all { it == null || it.length <= MAX_WORKSHEET_CELL_CHARS }) {
                "A fixed report field exceeds the Excel cell length limit"
            }
        }
    }

    private fun evidenceFiles(records: List<VehicleResult>): List<EvidenceFiles> {
        val recordIds = records.map { it.id }.toSet()
        require(recordIds.size == records.size) { "Duplicate record IDs cannot be exported" }
        require(evidenceAssociations.keys == recordIds) {
            "Each exported record requires an explicit evidence association and no extra associations"
        }
        val imageIds = HashSet<EvidenceImageId>()
        val observationIds = HashSet<ObservationId>()
        return records.mapIndexed { index, record ->
            checkCancelled()
            val association = evidenceAssociations.getValue(record.id)
            if (association.observations.isNotEmpty()) {
                require(association.observationCount == null || association.observationCount == association.observations.size) {
                    "Observation history count does not match the record"
                }
                val selected = association.observations.singleOrNull { it.id == record.selectedObservationId }
                require(selected != null) { "Selected observation is missing or duplicated in history" }
                // Legacy callers may have no selected-frame timestamp, but a supplied one
                // must match the exact selected observation ticks AND timebase.
                require(association.frameTimestamp == null || association.frameTimestamp.sourceTimestamp == selected.timestamp) {
                    "Selected frame timestamp does not match the selected observation"
                }
                association.observations.forEach {
                    checkCancelled()
                    require(observationIds.add(it.id)) { "Duplicate observation ID in export histories" }
                }
            }
            require(imageIds.add(association.bestFrame) && imageIds.add(association.plateCrop)) {
                "Evidence IDs must be unique across records and image roles"
            }
            listOf(record.plateText, record.originalOcrText, record.violation, record.address)
                .filterNotNull().forEach(::xmlText)
            EvidenceFiles(evidencePrefix(index), association)
        }
    }

    /** Preflight the bounded images and retain only their SHA-256 fingerprints. If a
     * source reopens a different decodable JPEG, fail instead of emitting two different
     * images for the same observation (e.g. embedded workbook vs outer ZIP). */
    private fun preflightStreamingEvidence(files: List<EvidenceFiles>): (Int, Boolean) -> ByteArray {
        val fingerprints = arrayOfNulls<ByteArray>(files.size * 2)
        fun load(index: Int, bestFrame: Boolean): ByteArray {
            val bytes = loadJpeg(index, files[index].imageId(bestFrame), imageName(bestFrame), ZipExportLimits.MAX_IMAGE_BYTES)
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            val slot = index * 2 + if (bestFrame) 0 else 1
            val prior = fingerprints[slot]
            if (prior == null) fingerprints[slot] = hash
            else check(MessageDigest.isEqual(prior, hash)) { "Evidence changed after export preflight" }
            return bytes
        }
        files.indices.forEach { index ->
            load(index, true)
            load(index, false)
        }
        return ::load
    }

    /** Table-only preflight preserves the 8 MiB cumulative limit without retaining image bytes. */
    private fun preflightEvidence(records: List<VehicleResult>): List<EvidenceFiles> {
        val files = evidenceFiles(records)
        var remaining = ZipExportLimits.MAX_TOTAL_IMAGE_BYTES
        files.forEachIndexed { index, item ->
            remaining -= loadJpeg(index, item.imageId(true), imageName(true), remaining).size
            remaining -= loadJpeg(index, item.imageId(false), imageName(false), remaining).size
        }
        checkCancelled()
        return files
    }

    private fun prepareEvidence(records: List<VehicleResult>): List<RecordEvidence> {
        var totalImageBytes = 0
        fun load(index: Int, files: EvidenceFiles, bestFrame: Boolean): ByteArray {
            val image = loadJpeg(
                index, files.imageId(bestFrame), imageName(bestFrame),
                ZipExportLimits.MAX_TOTAL_IMAGE_BYTES - totalImageBytes,
            )
            totalImageBytes += image.size
            return image
        }
        return evidenceFiles(records).mapIndexed { index, files ->
            RecordEvidence(files, load(index, files, true), load(index, files, false))
        }
    }

    private fun loadJpeg(
        index: Int,
        imageId: EvidenceImageId,
        fileName: String,
        remainingBytes: Int,
    ): ByteArray {
        checkCancelled()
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
            checkCancelled()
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

    private fun readme(streaming: Boolean): String =
        """PlateReport
This archive contains a tabular report and per-record evidence images.
The text reports use UTF-8; all CSV files include a BOM for Excel compatibility.
Observations.csv contains one row per supplied observation, with the original relative timebase.
DuplicateDecisions.csv contains one row per supplied human decision per selected record, ordered
by audit sequence within the record. Pair numbers are local to this export and identify the same
comparison across selected records without revealing an unselected partner. Legacy callers with
only compact history strings retain those strings in report.csv/report.json/report.xlsx; the new
tables contain structured histories supplied by the app.
Evidence links are relative to the PlateReport folder. Each record includes its source metadata.
Evidence IDs and image roles are supplied by the caller; JPEG boundary markers are checked, not image decoding.
Exports are limited to 2 MiB per image${if (streaming) "." else " and 8 MiB total image bytes."}
Capture date and time are not asserted by this export. Frame time is the relative source timeline;
ticks and timebase preserve its exact value. Local review metadata is not capture metadata.
Standalone CSV has no sidecar links; opaque evidence IDs identify the pair.
Standalone XLSX embeds the pair and uses internal workbook entry names.
CSV fields beginning with formula operators or control characters are prefixed with an apostrophe;
the JSON report retains the original values.
"""

    private val tableHeader = listOf(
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
            "فریم ثبت‌شده",
            "برش پلاک",
            "زمان فریم در منبع",
            "تیک فریم در منبع",
            "صورت مبنای زمان",
            "مخرج مبنای زمان",
            "شناسه فریم",
            "شناسه برش",
            "شناسه پروژه",
            "شناسه مسیر",
            "اولین زمان در منبع",
            "آخرین زمان در منبع",
            "تعداد مشاهده",
            "تصمیم‌های تکراری",
            "تاریخچه مشاهدات در منبع",
        )
    private fun writeCsv(output: OutputStream, session: ExportSession, files: List<EvidenceFiles>,
                         archiveLinks: Boolean = true) {
        val records = session.recordList
        output.write(CsvExportContract.utf8BomBytes)
        output.utf8(tableHeader.joinToString(",") { csvField(it) })
        records.forEachIndexed { index, record ->
            checkCancelled()
            output.utf8("\n")
            output.utf8(recordValues(session, record, files[index],
                    if (archiveLinks) files[index].archiveReference else null).joinToString(",") { csvField(it.orEmpty()) })
        }
    }

    private fun writeHistoryHeader(output: OutputStream, columns: List<String>) {
        output.write(CsvExportContract.utf8BomBytes)
        output.utf8(columns.joinToString(",") { csvField(it) })
    }

    private fun writeHistoryRow(output: OutputStream, fields: List<String?>) {
        checkCancelled()
        output.utf8("\n")
        output.utf8(fields.joinToString(",") { csvField(it.orEmpty()) })
    }

    private fun writeObservationHistory(output: OutputStream, session: ExportSession, files: List<EvidenceFiles>) {
        writeHistoryHeader(output, listOf("recordId", "trackId", "observationId", "selected", "relativeTime",
            "ticks", "timebaseNumerator", "timebaseDenominator", "rawOcr", "normalizedOcr", "confidence", "status"))
        session.recordList.forEachIndexed { index, record ->
            files[index].association.observations.forEach { row ->
                writeHistoryRow(output, listOf(record.id.toString(), record.trackId.toString(), row.id.toString(),
                    (row.id == record.selectedObservationId).toString(), row.timestamp.toIso8601Duration(),
                    row.timestamp.ticks.toString(), row.timestamp.timebase.secondsPerTickNumerator.toString(),
                    row.timestamp.timebase.secondsPerTickDenominator.toString(), row.rawOcr, row.normalizedOcr,
                    row.confidence.toString(), row.status))
            }
        }
    }

    private fun writeDecisionHistory(output: OutputStream, session: ExportSession, files: List<EvidenceFiles>) {
        writeHistoryHeader(output, listOf("recordId", "trackId", "pair", "action", "decidedAtEpochMillis"))
        session.recordList.forEachIndexed { index, record ->
            files[index].association.decisionHistory.forEach { row ->
                writeHistoryRow(output, listOf(record.id.toString(), record.trackId.toString(),
                    "pair-${row.pairNumber}", row.action, row.decidedAtMillis.toString()))
            }
        }
    }

    /** One canonical row for reviewed local tables; only the evidence reference varies by container. */
    private fun recordValues(session: ExportSession, record: VehicleResult, evidence: EvidenceFiles,
                             reference: String?): List<String?> {
        val sourceTime = evidence.association.frameTimestamp?.sourceTimestamp
        return listOf(
            record.plateText,
            record.originalOcrText,
            record.plateText.takeIf { record.status == com.example.iranplatereader.core.model.RecognitionStatus.HUMAN_CONFIRMED },
            record.violation,
            record.address,
            if (record.gpsLat != null && record.gpsLon != null) "${record.gpsLat},${record.gpsLon}" else null,
            null,
            null,
            evidence.association.sourceKind?.name,
            record.confidence?.toString(),
            record.status.wireValue,
            reference,
            record.id.toString(),
            null, // Embedded image cell; empty in CSV.
            null, // Embedded image cell; empty in CSV.
            sourceTime?.toIso8601Duration(),
            sourceTime?.ticks?.toString(),
            sourceTime?.timebase?.secondsPerTickNumerator?.toString(),
            sourceTime?.timebase?.secondsPerTickDenominator?.toString(),
            evidence.association.bestFrame.toString(),
            evidence.association.plateCrop.toString(),
            session.projectId.toString(),
            record.trackId.toString(),
            evidence.association.firstSeenTimestamp?.sourceTimestamp?.toIso8601Duration(),
            evidence.association.lastSeenTimestamp?.sourceTimestamp?.toIso8601Duration(),
            evidence.association.observationCount?.toString(),
            evidence.association.duplicateDecisions,
            evidence.association.observationTimes,
        )
    }

    private fun csvField(value: String): String {
        fun leadingPadding(char: Char): Boolean = char.isWhitespace() || Character.isSpaceChar(char) ||
            Character.isISOControl(char) || Character.getType(char) == Character.FORMAT.toInt()
        val padding = value.takeWhile(::leadingPadding)
        val risky = padding.any { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() } ||
            (padding.length < value.length && value[padding.length] in "=+-@")
        val safe = if (risky) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else safe
    }

    private fun sessionMetadata(session: ExportSession, recordCount: Int): ByteArray =
        """{"projectId":${jsonString(session.projectId.toString())},"recordCount":${jsonString(recordCount.toString())}}"""
            .toByteArray(StandardCharsets.UTF_8)

    private fun recordMetadata(record: VehicleResult, evidence: EvidenceFiles): ByteArray {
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
            "sourceKind" to evidence.association.sourceKind?.name,
            "frameTime" to evidence.association.frameTimestamp?.sourceTimestamp?.toIso8601Duration(),
            "frameTicks" to evidence.association.frameTimestamp?.sourceTimestamp?.ticks?.toString(),
            "frameTimebaseNumerator" to evidence.association.frameTimestamp?.sourceTimestamp?.timebase?.secondsPerTickNumerator?.toString(),
            "frameTimebaseDenominator" to evidence.association.frameTimestamp?.sourceTimestamp?.timebase?.secondsPerTickDenominator?.toString(),
            "frameImageId" to evidence.association.bestFrame.toString(),
            "cropImageId" to evidence.association.plateCrop.toString(),
            "observationId" to record.selectedObservationId?.toString(),
            "duplicateDecisions" to evidence.association.duplicateDecisions,
            "observationCount" to evidence.association.observationCount?.toString(),
            "observationTimes" to evidence.association.observationTimes,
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

    private fun writeWorkbook(
        output: OutputStream,
        session: ExportSession,
        files: List<EvidenceFiles>,
        archiveLinks: Boolean = true,
        load: (index: Int, bestFrame: Boolean) -> ByteArray,
    ) {
        val records = session.recordList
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
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            writeWorksheet(zip, session, files, archiveLinks)
            zip.closeEntry()
            zip.write(
                "xl/worksheets/_rels/sheet1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
</Relationships>""",
            )
            zip.putNextEntry(ZipEntry("xl/drawings/drawing1.xml"))
            writeDrawing(zip, records.size)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/drawings/_rels/drawing1.xml.rels"))
            writeDrawingRelationships(zip, records.size)
            zip.closeEntry()
            zip.setLevel(Deflater.NO_COMPRESSION)
            files.indices.forEach { index ->
                checkCancelled()
                val imageNumber = index * 2 + 1
                zip.write("xl/media/image$imageNumber.jpg", load(index, true))
                zip.write("xl/media/image${imageNumber + 1}.jpg", load(index, false))
            }
        }
    }

    private fun writeWorksheet(output: OutputStream, session: ExportSession, files: List<EvidenceFiles>,
                               archiveLinks: Boolean) {
        output.utf8("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheetViews><sheetView workbookViewId="0" rightToLeft="1"/></sheetViews><cols><col min="14" max="15" width="16" customWidth="1"/></cols><sheetData>""")
        // Preserve the two fixed history columns and drawing anchors. Overflow
        // continues to the right in numbered columns, never past Excel's cell limit.
        val decisions = files.maxOfOrNull { it.association.duplicateDecisions?.length ?: 0 } ?: 0
        val observations = files.maxOfOrNull { it.association.observationTimes?.length ?: 0 } ?: 0
        val extraDecisions = (decisions - 1).coerceAtLeast(0) / 30000
        val extraObservations = (observations - 1).coerceAtLeast(0) / 30000
        require(tableHeader.size + extraDecisions + extraObservations <= 16384)
        val titles = tableHeader + List(extraDecisions) { "تصمیم‌ها • ${it + 2}" } +
            List(extraObservations) { "مشاهدات • ${it + 2}" }
        output.utf8(buildString { appendXlsxRow(1, titles, false) })
        session.recordList.forEachIndexed { index, record ->
            checkCancelled()
            val item = files[index]
            output.utf8(buildString {
                val reference = if (archiveLinks) item.archiveReference
                    else "xl/media/image${index * 2 + 1}.jpg;xl/media/image${index * 2 + 2}.jpg"
                val values = recordValues(session, record, item, reference).toMutableList()
                for ((column, extra) in listOf(tableHeader.size - 2 to extraDecisions, tableHeader.size - 1 to extraObservations)) {
                    val value = values[column]
                    var start = 0
                    repeat(extra + 1) { part ->
                        var end = minOf(start + 30001, value?.length ?: 0)
                        if (end > start && value != null && value[end - 1].isHighSurrogate()) end--
                        val fragment = if (end == start) null else value?.substring(start, end)
                        if (part == 0) values[column] = fragment else values.add(fragment)
                        start = end
                    }
                    check(start == (value?.length ?: 0))
                }
                appendXlsxRow(index + 2, values, true)
            })
        }
        output.utf8("</sheetData><drawing r:id=\"rId1\"/></worksheet>")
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

    private fun writeDrawing(output: OutputStream, recordCount: Int) {
        output.utf8("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        repeat(recordCount) { index ->
            checkCancelled()
            val row = index + 1
            output.utf8(buildString {
                appendDrawingAnchor(row, index * 2 + 1, index * 2 + 1, "best_frame")
                appendDrawingAnchor(row, index * 2 + 2, index * 2 + 2, "plate_crop")
            })
        }
        output.utf8("</xdr:wsDr>")
    }

    private fun StringBuilder.appendDrawingAnchor(row: Int, pictureId: Int, relId: Int, label: String) {
        val column = if (label == "best_frame") 13 else 14
        append(
            """<xdr:oneCellAnchor><xdr:from><xdr:col>$column</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>$row</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:ext cx="952500" cy="571500"/><xdr:pic><xdr:nvPicPr><xdr:cNvPr id="$pictureId" name="record_${row.toString().padStart(4, '0')}_$label.jpg"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip r:embed="rId$relId"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="952500" cy="571500"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor>""",
        )
    }

    private fun writeDrawingRelationships(output: OutputStream, recordCount: Int) {
        output.utf8("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        repeat(recordCount * 2) { index ->
            checkCancelled()
            val imageNumber = index + 1
            output.utf8("""<Relationship Id="rId$imageNumber" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$imageNumber.jpg"/>""")
        }
        output.utf8("</Relationships>")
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
                // Literal carriage returns are normalized to LF by XML parsers.
                codePoint == 0xD -> result.append("&#13;")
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

    private fun OutputStream.utf8(text: String) = write(text.toByteArray(StandardCharsets.UTF_8))

    private data class EvidenceFiles(val prefix: String, val association: ZipEvidenceAssociation) {
        val bestFramePath get() = "$prefix/${imageName(true)}"
        val plateCropPath get() = "$prefix/${imageName(false)}"
        val archiveReference get() = "$bestFramePath;$plateCropPath"
        fun imageId(bestFrame: Boolean) = if (bestFrame) association.bestFrame else association.plateCrop
    }

    private data class RecordEvidence(
        val files: EvidenceFiles,
        val bestFrame: ByteArray,
        val plateCrop: ByteArray,
    )

    private class NonClosingOutputStream(private val delegate: OutputStream) : OutputStream() {
        override fun write(value: Int) = delegate.write(value)
        override fun write(buffer: ByteArray, offset: Int, length: Int) = delegate.write(buffer, offset, length)
    }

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
