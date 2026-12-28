package com.example.iranplatereader.app.ui.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiEmptyState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * Export UI state: which formats are available and whether a batch is selected.
 */
internal data class ExportUiState(
    val batchId: String? = null,
    val selectedCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val demoMode: Boolean = false,
    /** When false, export actions are disabled. */
    val canExport: Boolean = true,
)

/**
 * Export screen: entry point for batch export (CSV / JSON / XLSX / ZIP with images).
 *
 * The actual export UI lives in `ui/export/ExportScreen.kt` (owned by another agent).
 * This screen provides the wrapper/host state and navigation, and can delegate to
 * `ExportScreen(batchId, database, selected)` when the integrator wires it.
 */
@Composable
internal fun ExportScreenHost(
    state: ExportUiState,
    onExportCsv: () -> Unit = {},
    onExportJson: () -> Unit = {},
    onExportXlsx: () -> Unit = {},
    onExportZip: () -> Unit = {},
    onSelectBatch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "خروجی", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        when {
            state.isLoading -> {
                UiSectionCard(title = "در حال بارگذاری") {
                    Text("در حال دریافت اطلاعات دسته…")
                }
            }
            state.errorMessage != null -> {
                UiSectionCard(title = "خطا") {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error)
                }
            }
            state.batchId == null -> {
                UiEmptyState(
                    title = "دسته‌ای انتخاب نشده",
                    message = "برای خروجی، ابتدا یک دسته را از بخش نتایج یا تاریخچه انتخاب کنید.",
                    actionLabel = "انتخاب دسته",
                    onAction = onSelectBatch,
                )
            }
            else -> {
                UiSectionCard(title = "خروجی دسته ${state.batchId}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "تعداد موارد انتخاب‌شده: ${state.selectedCount}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (state.selectedCount == 0) {
                            Text(
                                "هیچ موردی انتخاب نشده است. ابتدا در بخش بازبینی موارد را انتخاب کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExportButtons(
                            enabled = state.canExport && state.selectedCount > 0,
                            onExportCsv = onExportCsv,
                            onExportJson = onExportJson,
                            onExportXlsx = onExportXlsx,
                            onExportZip = onExportZip,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportButtons(
    enabled: Boolean,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onExportXlsx: () -> Unit,
    onExportZip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onExportCsv, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("خروجی CSV")
        }
        Button(onClick = onExportJson, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("خروجی JSON")
        }
        OutlinedButton(onClick = onExportXlsx, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("خروجی XLSX")
        }
        OutlinedButton(onClick = onExportZip, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("خروجی ZIP (با تصاویر)")
        }
    }
}
