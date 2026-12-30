package com.example.iranplatereader.app.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone

/** Only renders observed session state. No model or camera capability is inferred here. */
@Composable
internal fun CameraStatusContent(session: CameraPreviewStatus) {
    if (!session.active) return
    when (session.recognition) {
        CameraRecognitionStatus.PREVIEW_ONLY -> OperationalStatusPanel(
            "فقط پیش‌نمایش",
            "مدل محلی در دسترس نیست؛ فقط پیش‌نمایش، بدون تشخیص یا ثبت پلاک.",
            modifier = Modifier.testTag("camera_recognition_status"),
            tone = OperationalStatusTone.ATTENTION, announceChanges = true,
        )
        CameraRecognitionStatus.CHECKING_MODEL -> OperationalStatusPanel(
            "بررسی مدل",
            "در انتظار بررسی مدل و دریافت فریم؛ تشخیص هنوز تأیید نشده است.",
            modifier = Modifier.testTag("camera_recognition_status"), announceChanges = true,
        )
        CameraRecognitionStatus.PROCESSING -> OperationalStatusPanel(
            "در حال پردازش",
            "پردازش مدل محلی؛ موارد ثبت‌شده نیازمند بازبینی هستند.",
            modifier = Modifier.testTag("camera_recognition_status"), announceChanges = true,
        )
        CameraRecognitionStatus.FAILED -> OperationalStatusPanel(
            "خطای تشخیص",
            "تشخیص متوقف است؛ برای تلاش دوباره دوربین را متوقف و از نو شروع کنید.",
            modifier = Modifier.testTag("camera_recognition_status"),
            tone = OperationalStatusTone.ERROR, announceChanges = true,
        )
        CameraRecognitionStatus.IDLE -> Unit
    }
    // A real zero is shown only when the processor actually reported it; never use zero as a placeholder.
    session.records?.let {
        Text("موارد ثبت‌شده برای بازبینی در این نوبت: $it",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("camera_review_count"))
    }
}
