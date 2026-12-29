package com.example.iranplatereader.app.ui.export

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.room.withTransaction
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.app.ui.batch.ReviewRecord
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
internal fun ExportScreen(
    batchId: String,
    database: PlateReaderDatabase,
    selected: Set<String>,
    canExport: Boolean,
    previewRecords: List<ReviewRecord>,
) = key(batchId, selected) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var frozenPreview by remember { mutableStateOf<List<ReviewRecord>?>(null) }
    Text(when {
        selected.isEmpty() -> "برای خروجی، رکوردها را انتخاب کنید."
        !canExport -> "برای خروجی، همهٔ موارد باید تأیید دستی، تخلف، نشانی دستی و شواهد داشته باشند."
        else -> "خروجی ${selected.size} رکورد تأییدشدهٔ انتخابی"
    })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    for ((extension, mime) in listOf(
        "csv" to "text/csv", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "zip" to "application/zip",
    )) {
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
            val owner = pending
            val expected = frozenPreview
            pending = null
            frozenPreview = null
            if (uri != null && owner == batchId && expected != null) {
                running = true
                status = "در حال ذخیره… تا پایان، این صفحه را باز نگه دارید."
                scope.launch {
                    try {
                        val count = withContext(Dispatchers.IO) {
                            val store = EvidenceStore(context)
                            store.keepImagesDuringExport {
                                writeBatch(database, owner, extension, store, selected, expected) {
                                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                                }
                            }
                        }
                        status = "ذخیره شد ($extension) — $count رکورد"
                    } catch (e: CancellationException) {
                        removeIncompleteExport(context.contentResolver, uri)
                        throw e
                    } catch (_: Exception) {
                        val removed = removeIncompleteExport(context.contentResolver, uri)
                        status = if (removed) "خروجی کامل نشد و فایل ناقص حذف شد."
                            else "خروجی کامل نشد؛ ممکن است فایل ناقص در مقصد مانده باشد."
                    } finally {
                        running = false
                    }
                }
            } else if (uri != null) {
                scope.launch { removeIncompleteExport(context.contentResolver, uri) }
                status = "انتخاب قبلی معتبر نیست؛ دوباره خروجی بگیرید."
            }
        }
        OutlinedButton(enabled = canExport && !running && pending == null, modifier = Modifier.weight(1f).testTag("export_$extension"), onClick = {
            pending = batchId
            frozenPreview = previewRecords.toList()
            picker.launch("plate_report_${System.currentTimeMillis()}.$extension")
        }) { Text(extension.uppercase()) }
    }
    }
    if (status.isNotEmpty()) Text(status)
}

private suspend fun removeIncompleteExport(resolver: ContentResolver, createdUri: Uri): Boolean =
    withContext(NonCancellable + Dispatchers.IO) {
        // Only used for a new URI returned by CreateDocument for the current export.
        runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }.getOrDefault(false)
    }

internal suspend fun writeBatch(
    db: PlateReaderDatabase, batchId: String, extension: String,
    evidence: EvidenceImageSource, selected: Set<String>, expected: List<ReviewRecord>? = null, open: () -> OutputStream,
): Int {
    require(selected.isNotEmpty())
    val (batch, trackData, source) = db.withTransaction {
        val data = RoomBatchRepository(db).load(batchId)
        val currentBatch = requireNotNull(data.batch)
        val projectId = currentBatch.projectId
        val records = data.records.filter { it.entry.id in selected }
        require(records.size == selected.size && records.all { it.isEligibleForExport() })
        if (expected != null) require(records.associateBy { it.entry.id } == expected.associateBy { it.entry.id }) {
            "Selected snapshot changed; review again"
        }
        val tracks = db.vehicleTrackDao().getByProject(projectId).associateBy { it.id }
        val recordEvidence = records.map { record ->
            val result = requireNotNull(record.result)
            val track = tracks.getValue(record.entry.trackId)
            val observation = requireNotNull(db.plateObservationDao().findById(requireNotNull(result.selectedObservationId)))
            require(observation.trackId == track.id)
            Triple(record, track, observation)
        }
        Triple(currentBatch, recordEvidence, requireNotNull(db.projectDao().findById(projectId)).toDomain().source)
    }
    val project = ProjectId.parse(batch.projectId)
    val images = mutableMapOf<VehicleResultId, ZipEvidenceAssociation>()
    val rows = mutableListOf<ExportRecord>()
    val results = trackData.map { (record, track, observation) ->
        val entry = record.entry
        val result = requireNotNull(record.result)
        val timebase = SourceTimebase(track.timebaseNumerator, track.timebaseDenominator)
        fun time(t: Long) = ExportTimestamp.fromSource(SourceTimestamp(t, timebase), source)
        val id = VehicleResultId.parse(result.id)
        val trackId = TrackId.parse(track.id)
        val status = RecognitionStatus.entries.single { it.wireValue == entry.reviewStatus }
        require(result.trackId == entry.trackId)
        val frame = EvidenceImageId(UUID.fromString(requireNotNull(result.frameImageId)))
        val crop = EvidenceImageId(UUID.fromString(requireNotNull(result.cropImageId)))
        val frameTime = ExportTimestamp.fromSource(
            SourceTimestamp(observation.timestampTicks, SourceTimebase(observation.timebaseNumerator, observation.timebaseDenominator)),
            source,
        )
        images[id] = ZipEvidenceAssociation(frame, crop, source.kind, frameTime)
        rows += ExportRecord(project, id, trackId, record.plate, result.originalOcrText,
            result.confidence, status, time(track.firstSeenTicks), frameTime, time(track.lastSeenTicks),
            track.observationCount, null, frame, crop, null)
        VehicleResult(id, trackId, result.selectedObservationId?.let { ObservationId.parse(it) },
            result.originalOcrText, result.normalizedOcrText, record.plate, result.confidence,
            status, entry.reviewedAtSeconds?.let { Instant.ofEpochSecond(it, entry.reviewedAtNanos?.toLong() ?: 0L) },
            record.violation, record.address,
            null, null) // Room v6 does not prove location consent/time/source; never export legacy coordinates.
    }
    val target = object : ZipDestination { override fun openOutputStream() = open() }
    val exporter = ZipExporter(target, evidence, images)
    val session = ExportSession(project, results)
    when (extension) {
        "zip" -> exporter.exportStreaming(session)
        "xlsx" -> exporter.exportWorkbook(session)
        "csv" -> {
            exporter.validateEvidence(session)
            val csvTarget = object : UserSelectedDestination { override fun openOutputStream() = open() }
            val writer = CsvTabularExporter()
            check(writer.export(TabularExportRequest(writer.format, csvTarget, rows)) is DomainResult.Success)
        }
        else -> error("Unsupported format")
    }
    return rows.size
}

internal fun ReviewRecord.isEligibleForExport(): Boolean {
    val evidence = result ?: return false
    val frame = evidence.frameImageId
    val crop = evidence.cropImageId
    return entry.reviewStatus == RecognitionStatus.HUMAN_CONFIRMED.wireValue &&
        !plate.isNullOrBlank() && !violation.isNullOrBlank() && !address.isNullOrBlank() &&
        (sourceKind != "VIDEO_FILE" || !entry.addressOverride.isNullOrBlank()) && !frame.isNullOrBlank() && !crop.isNullOrBlank() && frame != crop &&
        evidence.trackId == entry.trackId && !evidence.selectedObservationId.isNullOrBlank()
}
