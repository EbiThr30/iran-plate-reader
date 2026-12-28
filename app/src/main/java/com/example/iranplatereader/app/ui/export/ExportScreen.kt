package com.example.iranplatereader.app.ui.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.CsvTabularExporter
import com.example.iranplatereader.core.export.XlsxTabularExporter
import com.example.iranplatereader.core.export.ZipExporter
import com.example.iranplatereader.core.export.ZipEvidenceAssociation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

@Composable
fun ExportScreen(
    batchId: String,
    database: PlateReaderDatabase,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf<ExportStatus>(ExportStatus.Idle) }
    var selectedFormat by remember { mutableStateOf<ExportFormat>(ExportFormat.ZIP) }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        uri?.let {
            performExport(context, it, batchId, database, selectedFormat) { status ->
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
                        val fileName = "plate_report_${System.currentTimeMillis()}.zip"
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

@Composable
private fun ExportFormatSelector(
    selected: ExportFormat,
    onSelect: (ExportFormat) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("قالب خروجی:")
        ExportFormat.entries.forEach { format ->
            OutlinedButton(
                onClick = { onSelect(format) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (format == selected) "✓ ${format.displayName}" else format.displayName)
            }
        }
    }
}

enum class ExportFormat(val displayName: String) {
    ZIP("ZIP با تصاویر و اکسل"),
    CSV("CSV"),
    XLSX("Excel"),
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
    format: ExportFormat,
    onStatusChange: (ExportStatus) -> Unit,
) {
    onStatusChange(ExportStatus.Exporting)

    kotlinx.coroutines.MainScope().launch {
        try {
            withContext(Dispatchers.IO) {
                val outputStream = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Cannot open output stream")

                outputStream.use { stream ->
                    when (format) {
                        ExportFormat.ZIP -> exportZip(stream, batchId, database)
                        ExportFormat.CSV -> exportCsv(stream, batchId, database)
                        ExportFormat.XLSX -> exportXlsx(stream, batchId, database)
                    }
                }
            }

            onStatusChange(ExportStatus.Success("plate_report.zip"))
        } catch (e: Exception) {
            onStatusChange(ExportStatus.Error(e.message ?: "Export failed"))
        }
    }
}

private suspend fun exportZip(
    outputStream: OutputStream,
    batchId: String,
    database: PlateReaderDatabase,
) {
    // Create ZipDestination wrapper
    val destination = object : com.example.iranplatereader.core.export.ZipDestination {
        override fun openOutputStream(): OutputStream = outputStream
    }

    // TODO: Implement actual ZIP export with evidence images
    // For now, create a minimal ZIP structure
    val exporter = ZipExporter(destination)
    // This is a placeholder - needs proper session creation from database records
}

private suspend fun exportCsv(
    outputStream: OutputStream,
    batchId: String,
    database: PlateReaderDatabase,
) {
    // TODO: Implement CSV export
    // Placeholder implementation
}

private suspend fun exportXlsx(
    outputStream: OutputStream,
    batchId: String,
    database: PlateReaderDatabase,
) {
    // TODO: Implement XLSX export
    // Placeholder implementation
}
