package com.example.iranplatereader.app.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LocalModelStatus {
    RELEASE_BLOCKED, LICENSE_PENDING_ABSENT, LICENSE_PENDING_FILE_PRESENT, LOCAL_HASH_MATCH, LOCAL_INVALID, BUNDLED_UNVERIFIED, ABSENT,
}

@Composable
internal fun LocalModelManager(busy: Boolean) {
    val context = LocalContext.current.applicationContext
    var reload by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<LocalModelStatus?>(null) }
    LaunchedEffect(context, reload, busy) {
        status = null
        if (!busy) status = withContext(Dispatchers.IO) { LocalModel.inspectLocalArtifact(context) }
    }
    Text("وضعیت مدل آفلاین", style = MaterialTheme.typography.titleMedium)
    Text(when {
        busy -> "پردازش فعال است؛ بررسی فایل فعلاً انجام نمی‌شود."
        else -> when (status) {
            null -> "در حال بررسی فایل محلی…"
            LocalModelStatus.RELEASE_BLOCKED -> "تشخیص در نسخهٔ انتشار تا تأیید مدل غیرفعال است."
            LocalModelStatus.LICENSE_PENDING_ABSENT -> "مجوز مدل در انتظار بررسی است؛ فایل مدل در دسترس نیست و تشخیص غیرفعال است."
            LocalModelStatus.LICENSE_PENDING_FILE_PRESENT -> "مجوز مدل در انتظار بررسی است؛ فایل موجود فعال نیست و بایت‌ها یا استنتاج بررسی نشده‌اند."
            LocalModelStatus.LOCAL_HASH_MATCH -> "هش فایل محلی مطابق قرارداد است؛ سازگاری و دقت واقعی هنوز باید آزموده شود."
            LocalModelStatus.LOCAL_INVALID -> "فایل محلی با قرارداد مدل مطابقت ندارد؛ پیش از پردازش بررسی لازم است."
            LocalModelStatus.BUNDLED_UNVERIFIED -> "فایل همراه برنامه موجود است؛ اینجا بایت‌ها و استنتاج بررسی نشده‌اند."
            LocalModelStatus.ABSENT -> "فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است."
        }
    })
    OutlinedButton(enabled = !busy, onClick = { reload++ }) { Text("بررسی دوبارهٔ وضعیت فایل") }
    ModelPicker(busy, localArtifactInvalid = status == LocalModelStatus.LOCAL_INVALID, onInstalled = { reload++ })
    Text("این مسیر پلاک‌خوان است؛ تشخیص مستقل همهٔ خودروها تأیید نشده است.")
    Text("دقت: نامعلوم. آزمون مستقلِ برچسب‌خوردهٔ روز و شب و اجرای گوشی لازم است؛ شمارش موارد و تطابق هش معیار دقت نیستند.")
}
