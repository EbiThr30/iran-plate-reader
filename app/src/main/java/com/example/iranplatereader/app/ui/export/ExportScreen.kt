package com.example.iranplatereader.app.ui.export

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.export.CsvTabularExporter
import com.example.iranplatereader.core.export.ExportRecord
import com.example.iranplatereader.core.export.ExportSchema
import com.example.iranplatereader.core.export.TabularExportFormat
import com.example.iranplatereader.core.export.TabularExportRequest
import com.example.iranplatereader.core.export.UserSelectedDestination
import com.example.iranplatereader.core.export.XlsxTabularExporter
import com.example.iranplatereader.core.export.ExportTimestamp
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResultId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.Instant

@Composable
fun ExportScreen(
    batchId: String,
    database: PlateReaderDatabase,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf<ExportStatus>(ExportStatus.Idle) }
    var selectedFormat by remember { mutableStateOf<TabularExportFormat>(TabularExportFormat.CSV) }
    val repository = remember(database) { RoomBatchRepository(database) }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(getMimeType(selectedFormat)),
    ) { uri ->
        uri?.let {
            performExport(context, it, batchId, database, selectedFormat, repository) { status ->
                exportStatus = status
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("خروجی گزارش", style = MaterialTheme.typography.titleLarge)
        Text("انتخاب قالب خروجی و ذخیره با SAF")

        when (val status = exportStatus) {
            is ExportStatus.Idle -> {
                ExportFormatSelector(selectedFormat) { selectedFormat = it }
                Button(
                    onClick = {
                        val extension = when (selectedFormat) {
                            TabularExportFormat.CSV -> "csv"
                            TabularExportFormat.XLSX -> "xlsx"
                        }
                        val fileName = "plate_report_${System.currentTimeMillis()}.$extension"
                        createDocument.launch(fileName)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("ایجاد فایل خروجی")
                }
            }
            is ExportStatus.Exporting -> {
                Text("در حال ایجاد خروجی…")
            }
            is ExportStatus.Success -> {
                Text("خروجی با موفقیت ایجاد شد: ${status.fileName}")
                OutlinedButton(onClick = onBack) { Text("بازگشت") }
            }
            is ExportStatus.Error -> {
                Text("خطا: ${status.message}", color = MaterialTheme.colorScheme.error)
                Button(onClick = { exportStatus = ExportStatus.Idle }) { Text("تلاش مجدد") }
            }
        }
    }
}

private fun getMimeType(format: TabularExportFormat): String = when (format) {
    TabularExportFormat.CSV -> "text/csv"
    TabularExportFormat.XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
}

@Composable
private fun ExportFormatSelector(
    selected: TabularExportFormat,
    onSelect: (TabularExportFormat) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("قالب خروجی:")
        TabularExportFormat.entries.forEach { format ->
            OutlinedButton(
                onClick = { onSelect(format) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (format == selected) "✓ ${format.name}" else format.name)
            }
        }
    }
}

sealed class ExportStatus {
    object Idle : ExportStatus()
    object Exporting : ExportStatus()
    data class Success(val fileName: String) : ExportStatus()
    data class Error(val message: String) : ExportStatus()
}

private fun performExport(
    context: Context,
    uri: Uri,
    batchId: String,
    database: PlateReaderDatabase,
    format: TabularExportFormat,
    repository: RoomBatchRepository,
    onStatusChange: (ExportStatus) -> Unit,
) {
    onStatusChange(ExportStatus.Exporting)

    kotlinx.coroutines.MainScope().launch {
        try {
            val result = withContext(Dispatchers.IO) {
                // Load batch data
                val snapshot = repository.load(batchId)
                val records = snapshot.records.mapNotNull { record ->
                    record.result?.let { result ->
                        createExportRecord(result, snapshot.batch?.id ?: batchId)
                    }
                }

                if (records.isEmpty()) {
                    throw IllegalStateException("No records to export")
                }

                // Create destination
                val destination = object : UserSelectedDestination {
                    override fun openOutputStream(): OutputStream? {
                        return context.contentResolver.openOutputStream(uri)
                    }
                }

                // Create export request
                val request = TabularExportRequest(
                    format = format,
                    destination = destination,
                    records = records,
                )

                // Execute export
                val exporter = when (format) {
                    TabularExportFormat.CSV -> CsvTabularExporter()
                    TabularExportFormat.XLSX -> XlsxTabularExporter()
                }

                exporter.export(request)
            }

            when (result) {
                is com.example.iranplatereader.core.common.DomainResult.Success -> {
                    onStatusChange(ExportStatus.Success("Export completed: ${result.value.exportedRecordCount} records"))
                }
                is com.example.iranplatereader.core.common.DomainResult.Failure -> {
                    val errorMessage = when (val error = result.error) {
                        is com.example.iranplatereader.core.common.DomainError.InvalidInput -> "Invalid input: ${error.field}"
                        is com.example.iranplatereader.core.common.DomainError.NotFound -> "Not found: ${error.entity}"
                        is com.example.iranplatereader.core.common.DomainError.Conflict -> "Conflict: ${error.entity}"
                        is com.example.iranplatereader.core.common.DomainError.OperationUnavailable -> "Operation unavailable: ${error.code}"
                    }
                    onStatusChange(ExportStatus.Error(errorMessage))
                }
            }
        } catch (e: Exception) {
            onStatusChange(ExportStatus.Error(e.message ?: "Export failed"))
        }
    }
}

private fun createExportRecord(
    result: VehicleResultEntity,
    batchId: String,
): ExportRecord {
    val now = Instant.now()
    val sourceTimebase = SourceTimebase(1, 30) // Default for now
    val sourceTimestamp = SourceTimestamp(result.reviewedAtSeconds ?: now.epochSecond, sourceTimebase)
    val projectSource = ProjectSource(
        kind = SourceKind.VIDEO_FILE,
        locator = "video://$batchId",
        timebase = sourceTimebase,
    )

    return ExportRecord(
        projectId = ProjectId.from(java.util.UUID.fromString(batchId)),
        vehicleRecordId = VehicleResultId.from(java.util.UUID.fromString(result.id)),
        trackId = TrackId.from(java.util.UUID.fromString(result.trackId)),
        plateText = result.plateText,
        plateTextRaw = result.originalOcrText,
        confidence = result.confidence,
        reviewStatus = when (result.status) {
            "human_confirmed" -> RecognitionStatus.HUMAN_CONFIRMED
            "auto_confirmed" -> RecognitionStatus.AUTO_CONFIRMED
            "needs_review" -> RecognitionStatus.NEEDS_REVIEW
            "rejected" -> RecognitionStatus.REJECTED
            else -> RecognitionStatus.NEEDS_REVIEW
        },
        firstSeenTimestamp = ExportTimestamp.fromSource(sourceTimestamp, projectSource),
        bestFrameTimestamp = null,
        lastSeenTimestamp = ExportTimestamp.fromSource(sourceTimestamp, projectSource),
        observationCount = 1,
        vehicleClass = null,
        bestVehicleImage = null,
        bestPlateCrop = null,
        sourceVideoName = null,
    )
}
