package com.example.iranplatereader.app.ui.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiEmptyState
import com.example.iranplatereader.app.ui.UiErrorState
import com.example.iranplatereader.app.ui.UiLoadingState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.system.ConfidenceIndicator
import com.example.iranplatereader.app.ui.system.ConfidenceLevel
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * A single vehicle/plate result entry for display.
 */
internal data class ResultItem(
    val id: String,
    val plateText: String?,
    val confidence: Float, // 0..1
    val status: String, // "PENDING", "APPROVED", "REJECTED"
    val violation: String? = null,
    val address: String? = null,
    val vehicleDescription: String? = null,
)

internal data class ResultsUiState(
    val items: List<ResultItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val batchId: String? = null,
    val demoMode: Boolean = false,
)

/**
 * Results screen: list of recognized vehicle/plate entries.
 *
 * The real batch-review UI with filtering/selection/editing lives in `ui/batch/RoomBatchScreen`.
 * This screen is a lightweight list view for navigation and quick inspection.
 * Integrator may replace this with `RoomBatchScreen` for full review capability.
 */
@Composable
internal fun ResultsScreen(
    state: ResultsUiState,
    onItemSelected: (ResultItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "نتایج", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        when {
            state.isLoading -> UiLoadingState("در حال بارگذاری نتایج…")
            state.errorMessage != null -> UiErrorState(
                "خطا در بارگذاری نتایج",
                state.errorMessage,
            )
            state.items.isEmpty() -> UiEmptyState(
                "نتیجه‌ای یافت نشد",
                "هنوز پردازشی انجام نشده یا هیچ پلاک‌شناسی موفقی ثبت نشده است.",
            )
            else -> {
                state.batchId?.let {
                    Text(
                        "دسته: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.items) { item ->
                        ResultCard(item = item, onClick = { onItemSelected(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(item: ResultItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val confidenceLevel = when {
        item.confidence >= 0.8f -> ConfidenceLevel.HIGH
        item.confidence >= 0.5f -> ConfidenceLevel.MEDIUM
        else -> ConfidenceLevel.LOW
    }

    val statusLabel = when (item.status.uppercase()) {
        "APPROVED" -> "تأییدشده"
        "REJECTED" -> "ردشده"
        else -> "در انتظار بازبینی"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    item.plateText ?: "—",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                ConfidenceIndicator(level = confidenceLevel)
            }

            Text(
                statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = when (item.status.uppercase()) {
                    "APPROVED" -> MaterialTheme.colorScheme.primary
                    "REJECTED" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            item.vehicleDescription?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }

            if (item.violation != null || item.address != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item.violation?.let {
                        Text("تخلف: $it", style = MaterialTheme.typography.labelSmall)
                    }
                    item.address?.let {
                        Text("آدرس: $it", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
