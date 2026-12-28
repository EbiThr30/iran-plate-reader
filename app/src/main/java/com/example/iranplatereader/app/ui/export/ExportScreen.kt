package com.example.iranplatereader.app.ui.export

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.toDomain
import com.example.iranplatereader.core.export.*
import com.example.iranplatereader.core.model.*
import java.io.OutputStream
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*

@Composable
internal fun ExportScreen(batchId: String, database: PlateReaderDatabase, selected: Set<String>) = key(batchId, selected) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    Text(if (selected.isEmpty()) "خروجی کل گروه، شامل وضعیت بازبینی" else "خروجی رکوردهای انتخاب‌شده")
    for ((extension, mime) in listOf(
        "csv" to "text/csv", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "zip" to "application/zip",
    )) {
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
            val owner = pending
            pending = null
            if (uri != null && owner == batchId) {
                running = true
                status = "در حال ذخیره…"
                scope.launch {
                    try {
                        val count = withContext(Dispatchers.IO) {
                            writeBatch(database, owner, extension, EvidenceStore(context), selected) {
                                checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                            }
                        }
                        status = "ذخیره شد ($extension) — $count رکورد"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        status = "خروجی کامل نشد. مقصد و موجود بودن تصاویر برای ZIP را بررسی کنید."
                    } finally {
                        running = false
                    }
                }
            }
        }
        OutlinedButton(enabled = !running && pending == null, onClick = {
            pending = batchId
            picker.launch("plate_report_${System.currentTimeMillis()}.$extension")
        }) { Text(extension.uppercase()) }
    }
    if (status.isNotEmpty()) Text(status)
}

internal suspend fun writeBatch(
    db: PlateReaderDatabase, batchId: String, extension: String,
    evidence: EvidenceImageSource, selected: Set<String> = emptySet(), open: () -> OutputStream,
): Int {
    val (snapshot, tracks, source) = db.withTransaction {
        val data = RoomBatchRepository(db).load(batchId)
        val projectId = requireNotNull(data.batch).projectId
        Triple(data, db.vehicleTrackDao().getByProject(projectId).associateBy { it.id },
            requireNotNull(db.projectDao().findById(projectId)).toDomain().source)
    }
    val project = ProjectId.parse(requireNotNull(snapshot.batch).projectId)
    val images = mutableMapOf<VehicleResultId, ZipEvidenceAssociation>()
    val rows = mutableListOf<ExportRecord>()
    val records = snapshot.records.filter { selected.isEmpty() || it.entry.id in selected }
    require(selected.isEmpty() || records.size == selected.size)
    val results = records.map { record ->
        val entry = record.entry
        val result = record.result
        val track = tracks.getValue(entry.trackId)
        val timebase = SourceTimebase(track.timebaseNumerator, track.timebaseDenominator)
        fun time(t: Long) = ExportTimestamp.fromSource(SourceTimestamp(t, timebase), source)
        val id = VehicleResultId.parse(result?.id ?: entry.id)
        val trackId = TrackId.parse(track.id)
        val status = RecognitionStatus.entries.single { it.wireValue == entry.reviewStatus }
        val frame = result?.frameImageId?.let { EvidenceImageId(UUID.fromString(it)) }
        val crop = result?.cropImageId?.let { EvidenceImageId(UUID.fromString(it)) }
        if (frame != null && crop != null) images[id] = ZipEvidenceAssociation(frame, crop)
        rows += ExportRecord(project, id, trackId, record.plate, result?.originalOcrText,
            result?.confidence, status, time(track.firstSeenTicks), null, time(track.lastSeenTicks),
            track.observationCount, null, frame, crop, null)
        VehicleResult(id, trackId, result?.selectedObservationId?.let { ObservationId.parse(it) },
            result?.originalOcrText, result?.normalizedOcrText, record.plate, result?.confidence,
            status, entry.reviewedAtSeconds?.let { Instant.ofEpochSecond(it, entry.reviewedAtNanos?.toLong() ?: 0L) },
            record.violation, record.address, entry.gpsLat, entry.gpsLon)
    }
    require(rows.isNotEmpty())
    if (extension == "zip") {
        val target = object : ZipDestination { override fun openOutputStream() = open() }
        ZipExporter(target, evidence, images).export(ExportSession(project, results))
    } else {
        val target = object : UserSelectedDestination { override fun openOutputStream() = open() }
        val writer: TabularExporter = when (extension) {
            "csv" -> CsvTabularExporter()
            "xlsx" -> XlsxTabularExporter()
            else -> error("Unsupported format")
        }
        check(writer.export(TabularExportRequest(writer.format, target, rows)) is DomainResult.Success)
    }
    return rows.size
}
