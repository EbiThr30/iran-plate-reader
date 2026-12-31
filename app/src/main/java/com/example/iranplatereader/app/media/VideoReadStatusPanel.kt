package com.example.iranplatereader.app.media

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone

/** Let the user stop a pending metadata read using the existing ViewModel cancel action. */
@Composable
internal fun VideoReadStatusPanel(reading: Boolean, error: String?, onCancelRead: () -> Unit) {
    if (reading) {
        OperationalStatusPanel(
            "در حال خواندن فایل",
            "در حال خواندن مشخصات ویدئو…",
            announceChanges = true,
        )
        OutlinedButton(
            onClick = onCancelRead,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("video_read_cancel"),
        ) { Text("لغو خواندن فایل") }
    }
    error?.let {
        OperationalStatusPanel(
            "خطای ورودی ویدئو", it,
            tone = OperationalStatusTone.ERROR, announceChanges = true,
        )
    }
}
