package com.example.iranplatereader.app.ui.importvideo

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.VideoMetadata
import com.example.iranplatereader.app.ui.UiDisabledState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * UI state for the import screen. Mirrors VideoImportViewModel's state but is pure data.
 */
internal data class ImportUiState(
    val metadata: VideoMetadata? = null,
    val reading: Boolean = false,
    val decodeStatus: DecodeStatus = DecodeStatus.IDLE,
    val recognized: Int = 0,
    val decodedFrames: Long = 0,
    val preview: Bitmap? = null,
    val previewError: String? = null,
    val durableResume: Boolean = false,
    val resumeWarning: String? = null,
    val error: String? = null,
    val demoMode: Boolean = false,
    val liveCameraEnabled: Boolean = false,
    val modelManagerEnabled: Boolean = false,
)

/**
 * Import screen: choose a video file or live camera; shows metadata, decode progress, and preview.
 *
 * The screen does NOT open file pickers or access the camera itself — it exposes callbacks
 * that the integrator wires to the real `VideoImportViewModel` / `LiveCameraPreview` / `ModelPicker`.
 */
@Composable
internal fun ImportScreen(
    state: ImportUiState,
    onSelectVideo: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onOpenLiveCamera: () -> Unit = {},
    onOpenModelManager: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "ورود داده", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        UiSectionCard(title = "انتخاب منبع") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSelectVideo, modifier = Modifier.fillMaxWidth()) {
                    Text("انتخاب فایل ویدیو")
                }
                if (state.liveCameraEnabled) {
                    OutlinedButton(onClick = onOpenLiveCamera, modifier = Modifier.fillMaxWidth()) {
                        Text("استفاده از دوربین زنده")
                    }
                } else {
                    UiDisabledState(
                        title = "دوربین زنده",
                        reason = "در نسخه فعلی یا بر اساس سیاست منتشرشده غیرفعال است",
                    )
                }
            }
        }

        state.metadata?.let { meta ->
            UiSectionCard(title = "اطلاعات ویدیو") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("نوع: ${meta.mimeType}", style = MaterialTheme.typography.bodySmall)
                    Text("ابعاد: ${meta.width} × ${meta.height}", style = MaterialTheme.typography.bodySmall)
                    meta.durationUs?.let {
                        Text(
                            "مدت: ${it / 1_000_000} ثانیه",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text("چرخش: ${meta.rotationDegrees}°", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        state.preview?.let { bmp ->
            UiSectionCard(title = "پیش‌نمایش") {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "پیش‌نمایش فریم ویدیو",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentScale = ContentScale.Fit,
                )
                state.previewError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (state.metadata != null) {
            UiSectionCard(title = "پردازش") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecodeStatusRow(state)
                    state.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.resumeWarning?.let {
                        Text(it, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartOrResume,
                            enabled = !state.reading && state.decodeStatus != DecodeStatus.COMPLETE,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                when {
                                    state.durableResume -> "ادامه از نقطه ذخیره‌شده"
                                    state.decodeStatus == DecodeStatus.PAUSED -> "ادامه"
                                    else -> "شروع پردازش"
                                },
                            )
                        }
                        OutlinedButton(
                            onClick = onPause,
                            enabled = state.reading || state.decodeStatus == DecodeStatus.PAUSED,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("توقف موقت")
                        }
                        TextButton(
                            onClick = onCancel,
                            enabled = state.reading || state.decodeStatus == DecodeStatus.PAUSED,
                        ) {
                            Text("لغو", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (state.modelManagerEnabled) {
            UiSectionCard(title = "مدل شناسایی") {
                Text(
                    "مدل ONNX باید از قبل روی دستگاه نصب شده باشد. " +
                        "برای مدیریت مدل‌ها به بخش مربوطه مراجعه کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenModelManager) { Text("مدیریت مدل‌ها") }
            }
        }
    }
}

@Composable
private fun DecodeStatusRow(state: ImportUiState) {
    val (label, progress) = when (state.decodeStatus) {
        DecodeStatus.IDLE -> "آماده" to null
        DecodeStatus.RUNNING -> "در حال پردازش" to null
        DecodeStatus.STOPPING -> "در حال توقف" to null
        DecodeStatus.PAUSED -> "متوقف شده" to null
        DecodeStatus.COMPLETE -> "تکمیل شد" to 1f
        DecodeStatus.ERROR -> "خطا" to null
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (state.decodedFrames > 0) {
                Text(
                    "فریم‌ها: ${state.decodedFrames}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.reading || state.decodeStatus == DecodeStatus.RUNNING) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (state.recognized > 0) {
            Text(
                "شناسایی‌شده: ${state.recognized}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
