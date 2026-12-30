package com.example.iranplatereader.app.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable
internal fun ModelPicker(
    busy: Boolean,
    localArtifactInvalid: Boolean = false,
    onInstalled: () -> Unit = {},
) {
    if (!com.example.iranplatereader.BuildConfig.DEBUG) {
        Text("تشخیص تا تأیید مدل برای انتشار غیرفعال است.")
        return
    }
    // Preserve the integration branch's fail-closed rights gate before the
    // file picker, LocalContext, artifact inspection or native model access.
    if (!LocalModel.activationAllowed) {
        OperationalStatusPanel(
            title = "مجوز مدل تأیید نشده",
            detail = "تا تأیید مستند مجوز مدل، نصب و تشخیص متوقف است؛ فقط پیش‌نمایش فریم‌ها فعال است.",
            tone = OperationalStatusTone.ATTENTION,
        )
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bundled = remember(context) { LocalModel.bundled(context) }
    var installed by remember { mutableStateOf(LocalModel.installed(context)) }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            installing = true
            error = false
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { LocalModel.install(context.applicationContext, uri) }
                    installed = true
                    onInstalled()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = true
                } catch (_: UnsatisfiedLinkError) {
                    error = true
                } finally { installing = false }
            }
        }
    }
    Text(when {
        installing -> "بررسی مدل…"
        localArtifactInvalid -> "فایل قبلی معتبر نیست؛ می‌توانید فایل آفلاین مجاز و مطابق قرارداد را انتخاب کنید."
        bundled -> "مدل آزمایشی همراه برنامه است و پیش از پردازش بررسی می‌شود."
        installed -> "مدل آزمایشی در دسترس است. با شروع پردازش، تصویر فریم و پلاک روی دستگاه ذخیره می‌شود."
        else -> "بدون مدل فقط پیش‌نمایش فعال است. برای تشخیص، فایل iran_lpr_yolov8_640.onnx را انتخاب کنید."
    })
    if (!installed || localArtifactInvalid) OutlinedButton(enabled = !busy && !installing,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("model_choose"),
        onClick = { picker.launch(arrayOf("*/*")) }) {
        Text(if (localArtifactInvalid) "جایگزینی فایل مدل نامعتبر" else "انتخاب مدل آفلاین")
    }
    if (error) OperationalStatusPanel(
        title = "خطای بررسی مدل",
        detail = "مدل تأیید نشد. نسخهٔ فایل و سازگاری دستگاه را بررسی کنید.",
        tone = OperationalStatusTone.ERROR,
        announceChanges = true,
    )
}
