package com.example.iranplatereader.app.ui.models

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiDisabledState
import com.example.iranplatereader.app.ui.UiEmptyState
import com.example.iranplatereader.app.ui.UiErrorState
import com.example.iranplatereader.app.ui.UiLoadingState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * Model manager UI state.
 */
internal data class ModelManagerUiState(
    val modelName: String? = null,
    val isInstalled: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val demoMode: Boolean = false,
    val enabled: Boolean = true,
)

/**
 * Model manager screen: shows ONNX model install status and allows install/manage.
 * Integrator wires `onInstall` to the real file picker / LocalModel API.
 */
@Composable
internal fun ModelManagerScreen(
    state: ModelManagerUiState,
    onInstall: () -> Unit = {},
    onRemove: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "مدیریت مدل", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        if (!state.enabled) {
            UiDisabledState(
                title = "مدیریت مدل",
                reason = "این قابلیت در نسخه فعلی یا بر اساس سیاست منتشرشده غیرفعال است",
            )
            return@UiPageScaffold
        }

        when {
            state.isLoading -> UiLoadingState("در حال بررسی مدل…")
            state.errorMessage != null -> UiErrorState(
                "خطا در بررسی مدل",
                state.errorMessage,
            )
            else -> {
                UiSectionCard(title = "مدل شناسایی پلاک") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            state.modelName ?: "مدلی نصب نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (state.isInstalled) "وضعیت: نصب‌شده" else "وضعیت: نصب نشده",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isInstalled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                        if (!state.isInstalled) {
                            Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
                                Text("نصب مدل")
                            }
                        } else {
                            Button(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                                Text("حذف مدل")
                            }
                        }
                    }
                }
            }
        }
    }
}
