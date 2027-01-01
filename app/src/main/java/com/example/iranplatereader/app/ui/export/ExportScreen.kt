package com.example.iranplatereader.app.ui.export

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.room.withTransaction
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.app.ui.batch.ReviewRecord
import com.example.iranplatereader.app.ui.batch.ReviewEvidenceException
import com.example.iranplatereader.app.ui.batch.verifyReviewEvidence
import com.example.iranplatereader.app.ui.batch.ReviewPanel
import com.example.iranplatereader.app.ui.batch.ReviewNotice
import com.example.iranplatereader.app.ui.batch.ReviewSupportingText
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.toDomain
import com.example.iranplatereader.core.export.*
import com.example.iranplatereader.core.model.*
import java.io.OutputStream
import java.io.InputStream
import java.io.File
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
    ReviewPanel("گرفتن خروجی", Modifier.testTag("review_export_panel")) {
        ReviewNotice(when {
            selected.isEmpty() -> "برای خروجی، رکوردها را انتخاب کنید."
            !canExport -> "همهٔ موارد انتخابی باید تأیید دستی، تخلف، نشانی و شواهد داشته باشند."
            else -> "خروجی ${selected.size} رکورد تأییدشدهٔ انتخابی"
        }, warning = selected.isNotEmpty() && !canExport)
        ReviewSupportingText("ZIP: جدول و فایل‌های تصاویر؛ XLSX: جدول و تصاویر؛ CSV: جدول")
        ReviewSupportingText("فقط پوشهٔ محلی دستگاه را انتخاب کنید؛ مقصد ابری ممکن است همگام‌سازی شود. اگر ذخیره قطع شود، فایل مقصد ممکن است ناقص بماند؛ آن را بررسی کنید.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    for ((extension, mime) in listOf(
        "csv" to "text/csv", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "zip" to "application/zip",
    )) {
        val picker = rememberLauncherForActivityResult(LocalExportDocument(mime)) { uri ->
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
                            val job = currentCoroutineContext()
                            val decisions = com.example.iranplatereader.app.ui.batch.DuplicateAuditStore(context).use {
                                it.selectedExportHistory(selected, checkCancelled = { job.ensureActive() })
                            }
                            store.keepImagesDuringExport {
                                writeBatch(database, owner, extension, store, selected, expected,
                                    stagingDirectory = context.cacheDir, decisionHistory = decisions,
                                    readBack = { checkNotNull(context.contentResolver.openInputStream(uri)) }) {
                                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                                }
                            }
                        }
                        status = "ذخیره شد و تأیید شد ($extension) — $count رکورد"
                    } catch (e: CancellationException) {
                        // Never delete a provider URI: whether it was an existing document is not guaranteed.
                        throw e
                    } catch (_: ExportDestinationVerificationException) {
                        status = "فایل مقصد نوشته شد، اما بازخوانی برای تأیید موفق نبود. ممکن است ناقص یا متفاوت باشد؛ فایل را بررسی کنید."
                    } catch (failure: ExportStageCleanupException) {
                        status = if (failure.destinationVerified) "فایل مقصد ذخیره و تأیید شد؛ پاک‌سازی فایل موقت خصوصی انجام نشد."
                            else "فایل مقصد نوشته شد؛ پاک‌سازی فایل موقت خصوصی انجام نشد."
                    } catch (_: ExportHistoryTooLargeException) {
                        status = "تاریخچهٔ موارد انتخابی برای یک خروجی بیش از حد حجیم است. رکوردهای کمتری انتخاب کنید؛ اگر یک رکورد هم همین خطا را دارد، تاریخچهٔ آن فعلاً یک‌جا قابل خروجی نیست. مقصد بازنویسی نشد."
                    } catch (_: Exception) {
                        status = "خروجی تأیید نشد؛ فایل مقصد ممکن است خالی یا ناقص باشد. آن را بررسی کنید."
                    } finally {
                        running = false
                    }
                }
            } else if (uri != null) {
                status = "انتخاب قبلی معتبر نیست؛ فایل مقصد نوشته نشد. دوباره خروجی بگیرید."
            } else {
                status = "انتخاب مقصد لغو شد؛ خروجی جدیدی ذخیره نشد."
            }
        }
        val enabled = canExport && !running && pending == null
        val launchPicker = {
            pending = batchId
            frozenPreview = previewRecords.toList()
            // Never leave a previous success message visible for a new attempt.
            status = "در انتظار انتخاب مقصد…"
            try {
                picker.launch("plate_report_${System.currentTimeMillis()}.$extension")
            } catch (_: RuntimeException) {
                pending = null
                frozenPreview = null
                status = "باز کردن انتخاب مقصد ممکن نشد؛ خروجی جدیدی ذخیره نشد."
            }
        }
        val actionModifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_$extension")
        if (extension == "zip") Button(enabled = enabled, modifier = actionModifier, onClick = launchPicker,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
            Text(extension.uppercase())
        } else OutlinedButton(enabled = enabled, modifier = actionModifier, onClick = launchPicker,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
            Text(extension.uppercase())
        }
        }
        }
        if (status.isNotEmpty()) ReviewNotice(status,
            warning = !running && pending == null && !status.startsWith("ذخیره شد") && !status.startsWith("انتخاب مقصد لغو شد"), announce = true)
        ReviewSupportingText("حد خروجی: ۶۴ مگابایت دودویی برای هر فایل. XLSX و ZIP: حداکثر ۲ مگابایت دودویی برای هر تصویر. CSV: حداکثر ۸ مگابایت دودویی مجموع تصاویر؛ در صورت نیاز گروه کوچک‌تر انتخاب کنید.")
    }
}

internal suspend fun writeBatch(
    db: PlateReaderDatabase, batchId: String, extension: String,
    evidence: EvidenceImageSource, selected: Set<String>, expected: List<ReviewRecord>? = null,
    stagingDirectory: File? = null, decisions: Map<String, String> = emptyMap(),
    decisionHistory: Map<String, List<ZipDuplicateDecisionRow>> = emptyMap(),
    historyBudget: ExportHistoryBudget = ExportHistoryBudget(), readBack: (() -> InputStream)? = null,
    open: () -> OutputStream,
): Int {
    require(stagingDirectory != null || readBack == null) { "Read-back requires a completed private stage" }
    require(selected.isNotEmpty())
    require(decisions.keys.all { it in selected } && decisionHistory.keys.all { it in selected }) {
        "Duplicate history contains an unselected record"
    }
    // The audit cursor applies its own early cap; charge the completed selected audit
    // again here against a fresh combined cap so observations and decisions share it.
    decisionHistory.values.forEach { historyBudget.reserveDecisionRows(it.size.toLong()) }
    decisions.values.forEach { historyBudget.reserveLegacyText(it.length.toLong()) }
    val timelines = mutableMapOf<String, String>()
    val observationsByTrack = mutableMapOf<String, List<ZipObservationRow>>()
    val (batch, trackData, source) = db.withTransaction {
        val data = RoomBatchRepository(db).load(batchId)
        val currentBatch = requireNotNull(data.batch)
        val projectId = currentBatch.projectId
        val records = data.records.filter { it.entry.id in selected }
        require(records.size == selected.size && records.all { it.isEligibleForExport() })
        if (expected != null) require(records.associateBy { it.entry.id } == expected.associateBy { it.entry.id }) {
            "Selected snapshot changed; review again"
        }
        val recordTracks = records.map { record ->
            val track = requireNotNull(record.track)
            require(track.id == record.entry.trackId && track.projectId == projectId)
            record to track
        }
        // Check the whole selected footprint before materializing even one history.
        // This is the same Room transaction and exact selected snapshot used below.
        for ((_, track) in recordTracks) {
            currentCoroutineContext().ensureActive()
            val footprint = db.plateObservationDao().exportFootprint(track.id)
            historyBudget.reserveObservations(footprint.rowCount, footprint.textBytes)
        }
        val recordEvidence = recordTracks.map { (record, track) ->
            val result = requireNotNull(record.result)
            val observation = requireNotNull(db.plateObservationDao().findById(requireNotNull(result.selectedObservationId)))
            require(observation.trackId == track.id)
            val times = db.plateObservationDao().getByTrackInTimestampOrder(track.id)
            val job = currentCoroutineContext()
            val rows = times.map { item ->
                job.ensureActive()
                require(item.trackId == track.id)
                ZipObservationRow(ObservationId.parse(item.id), SourceTimestamp(item.timestampTicks,
                    SourceTimebase(item.timebaseNumerator, item.timebaseDenominator)), item.rawOcrText,
                    item.normalizedOcrText, item.confidence, item.status)
            }
            observationsByTrack[track.id] = rows
            timelines[track.id] = rows.joinToString(",", "[", "]") { row ->
                job.ensureActive()
                val timestamp = row.timestamp
                org.json.JSONObject()
                    .put("id", row.id.toString())
                    .put("time", timestamp.toIso8601Duration())
                    .put("ticks", timestamp.ticks)
                    .put("numerator", timestamp.timebase.secondsPerTickNumerator)
                    .put("denominator", timestamp.timebase.secondsPerTickDenominator)
                    .put("raw", row.rawOcr)
                    .put("normalized", row.normalizedOcr ?: org.json.JSONObject.NULL)
                    .put("confidence", row.confidence)
                    .put("status", row.status).toString()
            }
            Triple(record, track, observation)
        }
        Triple(currentBatch, recordEvidence, requireNotNull(db.projectDao().findById(projectId)).toDomain().source)
    }
    // Approval checked the pair then; local corruption may occur afterward.
    if (evidence is EvidenceStore) {
        for ((record, _, observation) in trackData) {
            currentCoroutineContext().ensureActive()
            if (!verifyReviewEvidence(evidence, record.result, observation).approvable) throw ReviewEvidenceException()
        }
        currentCoroutineContext().ensureActive()
    }
    val project = ProjectId.parse(batch.projectId)
    val images = mutableMapOf<VehicleResultId, ZipEvidenceAssociation>()
    val results = trackData.map { (record, track, observation) ->
        val entry = record.entry
        val result = requireNotNull(record.result)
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
        val trackTimebase = SourceTimebase(track.timebaseNumerator, track.timebaseDenominator)
        fun trackTime(ticks: Long) = ExportTimestamp.fromSource(SourceTimestamp(ticks, trackTimebase), source)
        val selectedDecisions = decisionHistory[entry.id].orEmpty()
        val compactDecisions = decisions[entry.id] ?: selectedDecisions.takeIf { it.isNotEmpty() }?.joinToString(" | ") {
            "pair-${it.pairNumber}:${it.action}@${it.decidedAtMillis}"
        }
        images[id] = ZipEvidenceAssociation(frame, crop, source.kind, frameTime,
            trackTime(track.firstSeenTicks), trackTime(track.lastSeenTicks), observationsByTrack.getValue(track.id).size,
            compactDecisions, timelines[track.id], observationsByTrack.getValue(track.id), selectedDecisions)
        VehicleResult(id, trackId, result.selectedObservationId?.let { ObservationId.parse(it) },
            result.originalOcrText, result.normalizedOcrText, record.plate, result.confidence,
            status, entry.reviewedAtSeconds?.let { Instant.ofEpochSecond(it, entry.reviewedAtNanos?.toLong() ?: 0L) },
            record.violation, record.address,
            null, null) // Room v6 does not prove location consent/time/source; never export legacy coordinates.
    }
    val session = ExportSession(project, results)
    val operationContext = currentCoroutineContext()
    val checkCancelled: () -> Unit = { operationContext.ensureActive() }
    fun build(openTarget: () -> OutputStream): Int {
        checkCancelled()
        val target = object : ZipDestination { override fun openOutputStream() = openTarget() }
        val exporter = ZipExporter(target, evidence, images, checkCancelled)
        when (extension) {
            "zip" -> exporter.exportStreaming(session)
            "xlsx" -> exporter.exportWorkbookStreaming(session)
            "csv" -> exporter.exportCsv(session)
            else -> error("Unsupported format")
        }
        checkCancelled()
        return results.size
    }
    // The active UI always supplies the app cache. Direct stream use remains only for
    // existing synthetic tests; no new destination transport is introduced.
    return if (stagingDirectory == null) build(open)
        else StagedFileExport.write(stagingDirectory, open, checkCancelled, verifyZip = extension != "csv", readBack = readBack, build = ::build)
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
