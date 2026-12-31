package com.example.iranplatereader.app.ui.processing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiErrorState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard

/**
 * Processing screen: shows real decode/recognition progress.
 *
 * Data comes from the integrator (e.g., VideoImportViewModel state mapped into this state).
 */
internal data class ProcessingUiState(
    val isRunning: Boolean = false,
    val progress: Float = 0f, // 0..1
    val decodedFrames: Long = 0,
    val recognized: Int = 0,
    val currentStage: String = "آماده",
    val errorMessage: String? = null,
    val isComplete: Boolean = false,
    val batchId: String? = null,
    val demoMode: Boolean = false,
)

/**
 * Processing screen composable.
 *
 * @param state        Current processing state.
 * @param onPause      Pause button callback.
 * @param onResume     Resume button callback.
 * @param onCancel     Cancel button callback.
 * @param onViewResults Navigate to results when complete.
 */
@Composable
internal fun ProcessingScreen(
    state: ProcessingUiState,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit = {},
    onViewResults: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(
        title = "پردازش",
        subtitle = "وضعیت رمزگشایی فریم‌ها و شناسایی پلاک",
        modifier = modifier,
    ) {
        when {
            state.errorMessage != null -> {
                UiErrorState(
                    title = "خطا در پردازش",
                    message = state.errorMessage,
                    onRetry = onResume,
                )
            }
            state.isComplete -> {
                UiSectionCard(title = "پردازش تکمیل شد") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "تعداد فریم‌های رمزگشایی‌شده: ${state.decodedFrames}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "پلاک‌های شناسایی‌شده: ${state.recognized}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        state.batchId?.let {
                            Text(
                                "شناسه دسته: $it",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = onViewResults, modifier = Modifier.fillMaxWidth()) {
                            Text("مشاهده نتایج")
                        }
                    }
                }
            }
            else -> {
                UiSectionCard(title = "در حال پردازش") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            state.currentStage,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )

                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "فریم‌ها: ${state.decodedFrames}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "شناسایی‌شده: ${state.recognized}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.isRunning) {
                                Button(onClick = onPause, modifier = Modifier.weight(1f)) {
                                    Text("توقف موقت")
                                }
                            } else {
                                Button(onClick = onResume, modifier = Modifier.weight(1f)) {
                                    Text("ادامه")
                                }
                            }
                            TextButton(onClick = onCancel) {
                                Text("لغو", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
