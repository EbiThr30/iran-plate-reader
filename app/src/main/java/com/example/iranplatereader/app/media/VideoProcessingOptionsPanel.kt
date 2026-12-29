package com.example.iranplatereader.app.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
internal fun VideoProcessingOptionsPanel(model: VideoImportViewModel) {
    val video by model.state.collectAsState()
    val options by model.options.collectAsState()
    val editable = videoOptionsEditable(video)
    Text("پردازش ویدئو", style = MaterialTheme.typography.titleMedium)
    Text("نرخ نمونه‌برداری (نه سرعت تضمین‌شدهٔ پردازش):")
    VideoSampling.entries.forEach { sampling ->
        OutlinedButton(
            enabled = editable,
            modifier = Modifier.testTag("sampling_${sampling.name}"),
            onClick = { model.setProcessingOptions(options.copy(sampling = sampling)) },
        ) { Text(if (options.sampling == sampling) "✓ ${sampling.label}" else sampling.label) }
    }
    Text("اندازهٔ فریم و برش شواهد (از وضوح منبع بالاتر نمی‌رود):")
    EvidenceResolution.entries.forEach { resolution ->
        OutlinedButton(
            enabled = editable,
            modifier = Modifier.testTag("resolution_${resolution.name}"),
            onClick = { model.setProcessingOptions(options.copy(evidenceResolution = resolution)) },
        ) { Text(if (options.evidenceResolution == resolution) "✓ ${resolution.label}" else resolution.label) }
    }
    Text("ورودی مدل همیشه ۶۴۰×۶۴۰ است. نمونه‌برداری کم‌تر ممکن است پلاک‌های گذرا را از دست بدهد.")
    Text("حالت شب ویژهٔ تشخیص یا افزایش دقت فعلاً پشتیبانی و اعتبارسنجی نشده است.")
    Text("تنظیمات برای ویدئوی بعدی در این اجرای برنامه است؛ دوربین زنده تغییر نمی‌کند.")
    if (!editable) Text("برای تغییر تنظیمات ابتدا ویدئو را تمام یا لغو کنید.")
}
