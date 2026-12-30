package com.example.iranplatereader.app.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone

@Composable
internal fun VideoProcessingOptionsPanel(model: VideoImportViewModel) {
    val video by model.state.collectAsState()
    val options by model.options.collectAsState()
    VideoProcessingOptionsContent(options, videoOptionsEditable(video), model::setProcessingOptions)
}

@Composable
internal fun VideoProcessingOptionsContent(
    options: VideoProcessingOptions,
    editable: Boolean,
    onChange: (VideoProcessingOptions) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("پردازش ویدئو", style = MaterialTheme.typography.titleMedium)
        if (!editable) OperationalStatusPanel(
            "تنظیمات موقتاً قفل است", "برای تغییر تنظیمات ابتدا ویدئو را تمام یا لغو کنید.",
            tone = OperationalStatusTone.ATTENTION, announceChanges = true,
        )
        Text("نرخ نمونه‌برداری (نه سرعت تضمین‌شدهٔ پردازش):", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VideoSampling.entries.forEach { sampling ->
                ProcessingOption(sampling.label, options.sampling == sampling, editable,
                    "sampling_${sampling.name}") { onChange(options.copy(sampling = sampling)) }
            }
        }
        Text("اندازهٔ فریم و برش شواهد (از وضوح منبع بالاتر نمی‌رود):", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EvidenceResolution.entries.forEach { resolution ->
                ProcessingOption(resolution.label, options.evidenceResolution == resolution, editable,
                    "resolution_${resolution.name}") { onChange(options.copy(evidenceResolution = resolution)) }
            }
        }
        Text("ورودی مدل همیشه ۶۴۰×۶۴۰ است. نمونه‌برداری کم‌تر ممکن است پلاک‌های گذرا را از دست بدهد.",
            style = MaterialTheme.typography.bodyMedium)
        Text("حالت شب ویژهٔ تشخیص یا افزایش دقت فعلاً پشتیبانی و اعتبارسنجی نشده است.",
            style = MaterialTheme.typography.bodyMedium)
        Text("تنظیمات برای ویدئوی بعدی در این اجرای برنامه است؛ دوربین زنده تغییر نمی‌کند.",
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ProcessingOption(label: String, active: Boolean, editable: Boolean, tag: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        enabled = editable,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag).semantics { selected = active },
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (active) colors.primaryContainer else Color.Transparent,
            contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
        ),
        onClick = onClick,
    ) { Text(if (active) "✓ $label" else label) }
}
