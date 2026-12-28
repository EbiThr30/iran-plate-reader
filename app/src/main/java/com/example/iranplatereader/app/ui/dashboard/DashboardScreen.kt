package com.example.iranplatereader.app.ui.dashboard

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * Pure-UI state for the dashboard. All data is passed in; the screen performs no I/O.
 */
internal data class DashboardUiState(
    /** Number of batches/projects recorded so far, or null while still loading. */
    val projectCount: Int? = null,
    /** Number of reviewed vehicle results in the latest batch, if known. */
    val reviewedCount: Int = 0,
    /** Number of pending (unreviewed) entries in the latest batch, if known. */
    val pendingCount: Int = 0,
    /** True when no data source has produced anything yet. */
    val isEmpty: Boolean = true,
    /** When set, the dashboard shows this error instead of content. */
    val errorMessage: String? = null,
    /** Whether demo content is currently on screen (must be visibly labeled). */
    val demoMode: Boolean = false,
)

/**
 * Dashboard screen: summary cards + entry points to Import, Results, History, Settings.
 *
 * @param state        Current dashboard state (loading / empty / error / success).
 * @param onImport     Navigate to the Import flow (video / camera).
 * @param onResults    Navigate to batch review results.
 * @param onHistory    Navigate to project/batch history.
 * @param onSettings   Navigate to settings.
 * @param onAbout      Navigate to about/model manager.
 */
@Composable
internal fun DashboardScreen(
    state: DashboardUiState,
    onImport: () -> Unit,
    onResults: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(
        title = "داشبورد",
        subtitle = "نمای کلی پروژه‌های ثبت‌شده و وضعیت بازبینی",
        modifier = modifier,
    ) {
        if (state.demoMode) {
            DemoBanner()
        }

        when {
            state.errorMessage != null -> {
                UiSectionCard(title = "خطا در بارگذاری") {
                    Text(
                        state.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            state.projectCount == null -> {
                UiSectionCard(title = "در حال بارگذاری") {
                    Text("در حال دریافت اطلاعات داشبورد…")
                }
            }
            state.isEmpty -> {
                UiSectionCard(title = "هنوز داده‌ای ثبت نشده") {
                    Text(
                        "برای شروع، یک ویدیو وارد کنید یا از دوربین زنده استفاده کنید. " +
                            "پس از پردازش، نتایج در بخش بازبینی قابل مشاهده خواهد بود.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                UiSectionCard(title = "خلاصه") {
                    DashboardStatRow("پروژه‌های ثبت‌شده", state.projectCount.toString())
                    DashboardStatRow("موارد بازبینی‌شده", state.reviewedCount.toString())
                    DashboardStatRow("موارد در انتظار بازبینی", state.pendingCount.toString())
                }
            }
        }

        UiSectionCard(title = "شروع کار") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Text("ورود ویدیو / دوربین زنده")
                }
                OutlinedButton(onClick = onResults, modifier = Modifier.fillMaxWidth()) {
                    Text("بازبینی نتایج")
                }
                OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
                    Text("تاریخچه پروژه‌ها")
                }
                TextButton(onClick = onAbout, modifier = Modifier.fillMaxWidth()) {
                    Text("مدل‌ها و درباره")
                }
            }
        }

        UiSectionCard(title = "تنظیمات") {
            TextButton(onClick = onSettings) { Text("باز کردن تنظیمات") }
        }
    }
}

@Composable
private fun DashboardStatRow(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
