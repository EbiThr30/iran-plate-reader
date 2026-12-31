package com.example.iranplatereader.app.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable
internal fun ModelPicker(
    busy: Boolean,
    localArtifactInvalid: Boolean = false,
    runtimeFailed: Boolean = false,
    onInstalled: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf(LocalModel.installed(context)) }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            installing = true
            error = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { LocalModel.install(context.applicationContext, uri) }
                    installed = true
                    onInstalled()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: IllegalArgumentException) {
                    error = "فایل با نسخهٔ مورد انتظار مدل مطابقت ندارد. فایل اصلی ONNX را انتخاب کنید."
                } catch (_: LinkageError) {
                    error = "موتور اجرای مدل روی این دستگاه بارگذاری نشد."
                } catch (_: Exception) {
                    error = "خواندن، اجرا یا ذخیرهٔ مدل ناموفق بود. دسترسی فایل و فضای گوشی را بررسی کنید."
                } finally { installing = false }
            }
        }
    }
    Text(when {
        installing -> "بررسی مدل…"
        localArtifactInvalid -> "فایل قبلی معتبر نیست؛ می‌توانید فایل آفلاین مجاز و مطابق قرارداد را انتخاب کنید."
        runtimeFailed -> "برای تلاش دوباره می‌توانید فایل مدل را جایگزین کنید."
        installed -> "فایل مدل پیدا شده است؛ وجود فایل به معنی تأیید اجرا یا دقت نیست. وضعیت مدل آفلاین را بررسی کنید."
        else -> "بدون مدل فقط پیش‌نمایش فعال است. برای تشخیص، فایل iran_lpr_yolov8_640.onnx را انتخاب کنید."
    })
    if (!installed || localArtifactInvalid || runtimeFailed) OutlinedButton(enabled = !busy && !installing,
        onClick = { picker.launch(arrayOf("*/*")) }) {
        Text(if (localArtifactInvalid) "جایگزینی فایل مدل نامعتبر" else "انتخاب مدل آفلاین")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
