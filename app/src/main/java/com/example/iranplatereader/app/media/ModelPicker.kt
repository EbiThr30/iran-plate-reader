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
    modelStatus: LocalModelStatus? = null,
    onInstalled: () -> Unit = {},
) {
    val context = LocalContext.current
    val hasPlatrix = remember(context) { BundledModels.present(context) }
    val scope = rememberCoroutineScope()
    var installed by remember(context, busy) { mutableStateOf(LocalModel.installed(context)) }
    var installing by remember { mutableStateOf(false) }
    var lastInstallVerified by remember(context) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val currentBusy by rememberUpdatedState(busy)
    val present = modelPickerPresence(modelStatus, installed)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // A processing job may start while the document activity is open.
            if (currentBusy || installing) {
                error = "در زمان پردازش فعال، مدل جایگزین نمی‌شود. پس از توقف دوباره انتخاب کنید."
                return@rememberLauncherForActivityResult
            }
            installing = true
            lastInstallVerified = false
            error = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { LocalModel.install(context.applicationContext, uri) }
                    installed = true
                    lastInstallVerified = true // install includes the exact blank-frame probe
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
    if (hasPlatrix) {
        Text("انتخاب فایل فقط برای مدل تک‌مرحله‌ای جایگزین است. مدل‌های داخلی Platrix تغییر نمی‌کنند.")
    }
    Text(when {
        installing -> "بررسی مدل…"
        localArtifactInvalid -> "فایل قبلی معتبر نیست؛ می‌توانید فایل آفلاین مجاز و مطابق قرارداد را انتخاب کنید."
        runtimeFailed -> "برای تلاش دوباره می‌توانید فایل مدل را جایگزین کنید."
        modelPickerVerified(modelStatus, lastInstallVerified) -> "آزمون اجرای فریم خالی موفق بود؛ برای خواندن پلاک، دوربین را از نو شروع کنید یا یک ویدئوی جدید پردازش کنید. این آزمون، دقت را تأیید نمی‌کند."
        present -> "فایل مدل پیدا شده است؛ وجود فایل به معنی تأیید اجرا یا دقت نیست. وضعیت مدل آفلاین را بررسی کنید."
        else -> "بدون مدل فقط پیش‌نمایش فعال است. برای تشخیص، فایل iran_lpr_yolov8_640.onnx را انتخاب کنید."
    })
    // Presence alone cannot establish validity. In particular, the import
    // screen has no runtime status parameters; allow recovery from a stale or
    // invalid private file there too. The installer still enforces the pin.
    OutlinedButton(enabled = LocalModel.activationAllowed && !busy && !installing,
        onClick = { picker.launch(arrayOf("*/*")) }) {
        Text(if (hasPlatrix) "انتخاب فایل مدل تک‌مرحله‌ای" else modelPickerActionLabel(present, localArtifactInvalid))
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
