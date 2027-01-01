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

@Composable
internal fun LocalModelManager(busy: Boolean) {
    val context = LocalContext.current.applicationContext
    val inventory = remember(context) { BundledModels.inventory(context) }
    var reload by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<LocalModelStatus?>(null) }
    var internalActive by remember { mutableStateOf(false) }
    LaunchedEffect(context, reload, busy) {
        status = null
        if (!busy) {
            val checked = withContext(Dispatchers.IO) { LocalModel.checkSource(context) }
            internalActive = checked.second
            status = checked.first
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("وضعیت مدل آفلاین", style = MaterialTheme.typography.titleMedium)
        LocalModelStatusContent(busy, status)
        if (inventory.isNotEmpty()) {
            PlatrixInventory(inventory, !busy && status == LocalModelStatus.RUNTIME_VERIFIED && internalActive)
            if (!busy && status != null) PlatrixTimings.latest?.let { PlatrixTimingPanel(it) }
        }
        if (!busy) when (status) {
            LocalModelStatus.RUNTIME_VERIFIED -> Text(when {
                internalActive -> "مدل داخلی فعال"
                inventory.isNotEmpty() -> "فقط مدل تک‌مرحله‌ای جایگزین آزمون را گذراند. Platrix فعال نیست."
                else -> "مدل نصب‌شدهٔ مالک"
            })
            LocalModelStatus.LOCAL_INVALID -> Text("مدل نامعتبر")
            LocalModelStatus.ABSENT -> Text("بدون مدل")
            else -> Unit
        }
        OutlinedButton(
            enabled = !busy && status != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("model_refresh"),
            onClick = { reload++ },
        ) { Text("بررسی دوبارهٔ وضعیت فایل") }
        ModelPicker(
            busy = busy || status == null,
            localArtifactInvalid = status == LocalModelStatus.LOCAL_INVALID,
            runtimeFailed = status == LocalModelStatus.RUNTIME_FAILED,
            modelStatus = status,
            onInstalled = { status = null; reload++ },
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
        LocalModelStatus.LOCAL_INVALID -> Triple("فایل نامعتبر", "فایل مدل در دسترس با قرارداد مطابقت ندارد؛ پیش از پردازش بررسی لازم است.", OperationalStatusTone.ERROR)
        LocalModelStatus.BUNDLED_UNVERIFIED -> Triple("فایل بررسی‌نشده", "فایل همراه برنامه موجود است؛ اینجا بایت‌ها و استنتاج بررسی نشده‌اند.", OperationalStatusTone.ATTENTION)
        LocalModelStatus.ABSENT -> Triple("فقط پیش‌نمایش", "فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است.", OperationalStatusTone.ATTENTION)
        LocalModelStatus.RUNTIME_VERIFIED -> Triple("اجرای مدل تأیید شد", "مدل روی یک فریم خالی اجرا شد؛ ابعاد و مقادیر خروجی خام بررسی شدند و هیچ امتیازی به آستانهٔ تشخیص نرسید. این آزمون، دقت خواندن پلاک را تأیید نمی‌کند.", OperationalStatusTone.NEUTRAL)
        LocalModelStatus.RUNTIME_FAILED -> Triple("اجرای مدل ناموفق بود", "فایل پیدا شد ولی آزمون اجرا روی این دستگاه موفق نبود. فایل مدل و سازگاری دستگاه را بررسی کنید.", OperationalStatusTone.ERROR)
    }
    OperationalStatusPanel(title, detail, modifier = Modifier.testTag("model_status"),
        tone = tone, announceChanges = true)
}

@Composable
internal fun PlatrixInventory(names: Set<String>, verified: Boolean) {
    val pair = listOf(BundledModels.detector, BundledModels.reader)
    val ready = verified && pair.all { it.name in names }
    Text("مدل داخلی Platrix · Dibachain", style = MaterialTheme.typography.titleMedium)
    pair.forEach { asset ->
        val role = if (asset == BundledModels.detector) "تشخیص محل پلاک • YOLO" else "خواندن نویسه‌ها • CRNN"
        val state = when {
            asset.name !in names -> "فایل موجود نیست"
            ready -> "هش و اجرای آزمایشی تأیید شد"
            else -> "فایل موجود است"
        }
        Column(Modifier.fillMaxWidth().testTag("platrix_" + asset.name)) {
            Text(role, style = MaterialTheme.typography.titleSmall)
            Text(state)
            Text("\u2066${asset.name}\u2069", style = MaterialTheme.typography.bodySmall)
            if (ready) Text("\u2066${asset.size} B · SHA-256 ${asset.digest.take(12)}…\u2069",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PlatrixTimingPanel(timings: PlatrixTimings) {
    Text("زمان آخرین پردازش Platrix در این اجرا", style = MaterialTheme.typography.titleSmall)
    Text("تا ۱۰۲۴ فراخوانی اخیر هر بخش • بدون آزمون فریم خالی • میلی‌ثانیه")
    for ((name, window) in listOf("آشکارساز" to timings.detector,
        "خواندن برش" to timings.reader, "پیش‌بینی فریم" to timings.prediction)) {
        val value = window.summary()
        val report = if (value == null) "بدون نمونه" else
            String.format(java.util.Locale.ROOT, "%d نمونه • میانه %.1f • صدک ۹۵ %.1f",
                value.samples, value.medianMs, value.p95Ms)
        Text("$name • $report")
    }
}
