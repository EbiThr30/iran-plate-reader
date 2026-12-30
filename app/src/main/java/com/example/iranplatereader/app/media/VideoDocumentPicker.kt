package com.example.iranplatereader.app.media

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone

private enum class PickerFeedback { LAUNCH_FAILED, CANCELLED }

/** UI-only launcher feedback; the existing ViewModel owns file handling. */
@Composable
internal fun VideoDocumentPicker(busy: Boolean, onSelected: (Uri) -> Unit) {
    var feedback by rememberSaveable { mutableStateOf<PickerFeedback?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        feedback = if (uri == null) PickerFeedback.CANCELLED else null
        if (uri != null) onSelected(uri)
    }
    Button(
        onClick = {
            feedback = null
            try {
                launcher.launch(arrayOf("video/*"))
            } catch (_: RuntimeException) {
                feedback = PickerFeedback.LAUNCH_FAILED
            }
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("video_document_picker"),
        shape = RoundedCornerShape(14.dp),
    ) { Text("انتخاب فایل ویدئو", fontWeight = FontWeight.Bold) }
    when (feedback) {
        PickerFeedback.LAUNCH_FAILED -> OperationalStatusPanel(
            "خطای انتخاب فایل",
            "باز کردن انتخاب فایل ویدئو ممکن نشد؛ فایل جدیدی انتخاب نشد. دوباره تلاش کنید.",
            modifier = Modifier.testTag("video_document_picker_error"),
            tone = OperationalStatusTone.ERROR,
            announceChanges = true,
        )
        PickerFeedback.CANCELLED -> OperationalStatusPanel(
            "انتخاب فایل لغو شد",
            "فایل جدیدی انتخاب نشد.",
            modifier = Modifier.testTag("video_document_picker_cancelled"),
            announceChanges = true,
        )
        null -> Unit
    }
}
