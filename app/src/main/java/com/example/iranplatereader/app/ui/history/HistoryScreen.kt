package com.example.iranplatereader.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * Represents a project/batch for history display.
 */
internal data class HistoryProjectItem(
    val id: String,
    val name: String,
    val createdAtSeconds: Long,
    val sourceKind: String, // e.g. "VIDEO_FILE", "LIVE_CAMERA"
    val entryCount: Int = 0,
    val reviewedCount: Int = 0,
)

internal data class HistoryUiState(
    val projects: List<HistoryProjectItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val demoMode: Boolean = false,
)

/**
 * History screen: list of recorded projects/batches.
 * Data is passed in; screen does not access the database directly.
 *
 * @param state        Current history state.
 * @param onProjectSelected   Callback when user taps a project (integrator may navigate to details).
 */
@Composable
internal fun HistoryScreen(
    state: HistoryUiState,
    onProjectSelected: (HistoryProjectItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "تاریخچه پروژه‌ها", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        when {
            state.isLoading -> UiLoadingState("در حال بارگذاری پروژه‌ها…")
            state.errorMessage != null -> UiErrorState(
                "خطا در بارگذاری",
                state.errorMessage,
                retryLabel = "تلاش مجدد",
                onRetry = null, // integrator handles retry
            )
            state.projects.isEmpty() -> UiEmptyState(
                "هنوز پروژه‌ای وجود ندارد",
                "برای شروع، یک ویدیو یا دوربین زنده را وارد کنید.",
            )
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.projects) { project ->
                        HistoryProjectCard(
                            project = project,
                            onClick = { onProjectSelected(project) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryProjectCard(
    project: HistoryProjectItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sourceLabel = when (project.sourceKind) {
        "VIDEO_FILE" -> "ویدیو"
        "LIVE_CAMERA" -> "دوربین زنده"
        else -> "منبع نامشخص"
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
            Text(
                project.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                sourceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "ثبت‌شده: ${formatTimestamp(project.createdAtSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${project.reviewedCount}/${project.entryCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatTimestamp(seconds: Long): String {
    // Simple format: hh:mm DD/MM/YYYY. Full localization would be integrator's concern.
    val date = java.util.Date(seconds * 1000)
    val sdf = java.text.SimpleDateFormat("HH:mm dd/MM/yyyy", java.util.Locale("fa", "IR"))
    return sdf.format(date)
}
