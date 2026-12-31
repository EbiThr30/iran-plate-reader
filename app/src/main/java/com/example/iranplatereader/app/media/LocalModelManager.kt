package com.example.iranplatereader.app.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LocalModelStatus {
    LOCAL_HASH_MATCH, LOCAL_INVALID, BUNDLED_UNVERIFIED, ABSENT, RUNTIME_VERIFIED, RUNTIME_FAILED,
}

@Composable
internal fun LocalModelManager(busy: Boolean) {
    val context = LocalContext.current.applicationContext
    var reload by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<LocalModelStatus?>(null) }
    LaunchedEffect(context, reload, busy) {
        status = null
        if (!busy) status = withContext(Dispatchers.IO) { LocalModel.checkRuntime(context) }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("وضعیت مدل آفلاین", style = MaterialTheme.typography.titleMedium)
        LocalModelStatusContent(busy, status)
        OutlinedButton(
            enabled = !busy && status != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("model_refresh"),
            onClick = { reload++ },
        ) { Text("بررسی دوبارهٔ وضعیت فایل") }
        ModelPicker(
            busy = busy || status == null,
            localArtifactInvalid = status == LocalModelStatus.LOCAL_INVALID,
            runtimeFailed = status == LocalModelStatus.RUNTIME_FAILED,
            onInstalled = { status = LocalModelStatus.RUNTIME_VERIFIED },
        )
        OperationalStatusPanel(
            title = "دقت: نامعلوم",
            detail = "آزمون مستقلِ برچسب‌خوردهٔ روز و شب و اجرای گوشی لازم است؛ شمارش موارد و تطابق هش معیار دقت نیستند.",
            tone = OperationalStatusTone.ATTENTION,
            modifier = Modifier.testTag("model_accuracy_unknown"),
        )
        Text("این مسیر پلاک‌خوان است؛ تشخیص مستقل همهٔ خودروها تأیید نشده است.",
            style = MaterialTheme.typography.bodyMedium)
    }
}

/** Presentation only: matching a file hash does not mean usable or accurate recognition. */
@Composable
internal fun LocalModelStatusContent(busy: Boolean, status: LocalModelStatus?) {
    val (title, detail, tone) = if (busy) {
        Triple("پردازش فعال", "پردازش فعال است؛ بررسی فایل فعلاً انجام نمی‌شود.", OperationalStatusTone.ATTENTION)
    } else when (status) {
        null -> Triple("بررسی فایل", "در حال بررسی فایل محلی…", OperationalStatusTone.NEUTRAL)
        LocalModelStatus.LOCAL_HASH_MATCH -> Triple("تطابق هش فایل", "هش فایل محلی مطابق قرارداد است؛ سازگاری و دقت واقعی هنوز باید آزموده شود.", OperationalStatusTone.NEUTRAL)
        LocalModelStatus.LOCAL_INVALID -> Triple("فایل نامعتبر", "فایل محلی با قرارداد مدل مطابقت ندارد؛ پیش از پردازش بررسی لازم است.", OperationalStatusTone.ERROR)
        LocalModelStatus.BUNDLED_UNVERIFIED -> Triple("فایل بررسی‌نشده", "فایل همراه برنامه موجود است؛ اینجا بایت‌ها و استنتاج بررسی نشده‌اند.", OperationalStatusTone.ATTENTION)
        LocalModelStatus.ABSENT -> Triple("فقط پیش‌نمایش", "فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است.", OperationalStatusTone.ATTENTION)
        LocalModelStatus.RUNTIME_VERIFIED -> Triple("اجرای مدل تأیید شد", "مدل روی یک فریم خالی اجرا شد؛ ابعاد و مقادیر خروجی خام بررسی شدند و هیچ امتیازی به آستانهٔ تشخیص نرسید. این آزمون، دقت خواندن پلاک را تأیید نمی‌کند.", OperationalStatusTone.NEUTRAL)
        LocalModelStatus.RUNTIME_FAILED -> Triple("اجرای مدل ناموفق بود", "فایل پیدا شد ولی آزمون اجرا روی این دستگاه موفق نبود. فایل مدل و سازگاری دستگاه را بررسی کنید.", OperationalStatusTone.ERROR)
    }
    OperationalStatusPanel(title, detail, modifier = Modifier.testTag("model_status"),
        tone = tone, announceChanges = true)
}
