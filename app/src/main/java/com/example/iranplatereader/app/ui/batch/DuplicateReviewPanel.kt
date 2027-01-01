package com.example.iranplatereader.app.ui.batch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.core.database.PlateReaderDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun DuplicateReviewPanel(database: PlateReaderDatabase, inMemory: Boolean) {
    val context = LocalContext.current
    val workflow = remember(database) {
        DuplicateWorkflow(context, database, DuplicateAuditStore(context, inMemory))
    }
    // Production store opens lazily on background work; caller's Room handle remains untouched.
    DisposableEffect(workflow) { onDispose { workflow.close() } }
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<DuplicateSnapshot?>(null) }
    var selected by remember { mutableStateOf<DuplicateKey?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var pageIndex by remember { mutableStateOf(0L) }
    var confirm by remember(selected) { mutableStateOf<DuplicateDecision?>(null) }

    suspend fun load() {
        try {
            snapshot = workflow.refresh()
            error = false
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { snapshot = null; error = true }
        finally { busy = false }
    }

    LaunchedEffect(workflow) { load() }

    ReviewPanel("مقایسهٔ رکوردهای احتمالی تکراری", Modifier.testTag("duplicate_panel")) {
        ReviewSupportingText("پیشنهادها بر پایهٔ پلاک کامل یکسان در تمام سوابق هستند. این فقط نشانه است، نه اثبات هویت خودرو یا رویداد.")
        ReviewSupportingText("ادغام فقط یک پیوند منطقی ایجاد می‌کند؛ هر دو کارت، شواهد، اطلاعات و خروجی‌ها مستقل باقی می‌مانند.")
        if (busy) ReviewNotice("در حال بررسی سوابق…", announce = true)
        if (error) ReviewNotice("خواندن یا ثبت تصمیم تأیید نشد. وضعیت را دوباره بارگذاری کنید.", warning = true)
        OutlinedButton(enabled = !busy, onClick = {
            busy = true; confirm = null; scope.launch { load() }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicate_refresh")) {
            Text("بارگذاری دوباره")
        }
        val data = snapshot
        if (data != null && !busy && !error) {
            Text("در انتظار تصمیم: ${data.pendingCount} | رکورد اصلی: ${data.recordsCount} | گروه منطقی: ${data.logicalRecordCount}")
            val pair = selected?.let(data::pair)
            if (pair != null) {
                OutlinedButton(onClick = { selected = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("بازگشت به فهرست پیشنهادها")
                }
                val reason = when {
                    !pair.currentMatch -> "پیشنهاد فعلی نیست؛ تصمیم قبلی در تاریخچه حفظ شده است."
                    pair.sameBatch -> "پلاک یکسان، در همان گروه"
                    pair.sameProject -> "پلاک یکسان، گروه متفاوت از یک منبع ثبت"
                    else -> "پلاک یکسان، منابع ثبت متفاوت (زمان منابع قابل قیاس نیست)"
                }
                ReviewNotice(reason)
                pair.overlap?.let { ReviewSupportingText(if (it) "بازه‌های زمان منبع هم‌پوشانی دارند."
                    else "بازه‌های زمان منبع هم‌پوشانی ندارند.") }
                var ready by remember(pair) { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(pair) {
                    ready = try { workflow.comparisonReady(pair) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { false }
                }
                if (ready == null) ReviewNotice("در حال بررسی تطابق تصاویر…")
                if (ready == false) ReviewNotice("تطابق فریم و برش با رکوردها تأیید نشد. تصاویر و تصمیم جدید غیرفعال‌اند.", warning = true)
                DuplicateRecordCard("رکورد اول", pair.first, ready == true)
                DuplicateRecordCard("رکورد دوم", pair.second, ready == true)
                ReviewSupportingText("ویژگی ظاهری خودکار خودرو موجود نیست؛ تصاویر را دستی مقایسه کنید.")
                ReviewStateForPair(pair)
                if (pair.audit.isNotEmpty()) {
                    Text("تاریخچهٔ تصمیم‌ها", style = MaterialTheme.typography.titleSmall)
                    pair.audit.takeLast(10).forEach { event ->
                        val time = Instant.ofEpochMilli(event.timestampMillis).atZone(ZoneId.systemDefault()).toString()
                        ReviewSupportingText(decisionLabel(event.action) + " — " + isolateReviewTimeForRtl(time))
                    }
                    if (pair.audit.size > 10) ReviewSupportingText("۱۰ تصمیم آخر نمایش داده شده؛ سابقهٔ کامل در فضای خصوصی ذخیره شده است.")
                }
                if (pair.decision != null) {
                    OutlinedButton(onClick = { confirm = DuplicateDecision.UNDO }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicate_undo")) {
                        Text("بازگردانی تصمیم")
                    }
                } else if (pair.currentMatch && ready == true) {
                    Button(onClick = { confirm = DuplicateDecision.MERGE }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicate_merge")) {
                        Text("ادغام منطقی (حفظ هر دو رکورد)")
                    }
                    OutlinedButton(onClick = { confirm = DuplicateDecision.KEEP_SEPARATE }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicate_keep")) {
                        Text("مستقل نگه‌دار")
                    }
                }
                confirm?.takeIf { it == DuplicateDecision.UNDO || ready == true }?.let { action ->
                    ReviewNotice("ثبت تصمیم: ${decisionLabel(action)}؟ هیچ تصویر یا رکورد اصلی حذف نمی‌شود.", warning = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            confirm = null; busy = true
                            scope.launch {
                                try { snapshot = workflow.decide(pair, action); error = false }
                                catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { snapshot = null; error = true }
                                finally { busy = false }
                            }
                        }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("duplicate_confirm")) { Text("ثبت") }
                        OutlinedButton(onClick = { confirm = null }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("لغو") }
                    }
                }
            } else {
                val page = data.page(pageIndex)
                if (page.records.isEmpty()) ReviewNotice("پیشنهاد یا تصمیم قابل نمایش وجود ندارد.")
                page.records.forEach { candidate ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val record = candidate.first.record
                        Text(reviewCardPlateLabel(record.plate, record.result != null, record.result?.originalOcrText),
                            style = MaterialTheme.typography.titleMedium)
                        ReviewSupportingText("${candidate.first.batch.name} — ${candidate.second.batch.name}")
                        ReviewStateForPair(candidate)
                        OutlinedButton(onClick = { selected = candidate.key },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicate_compare_${candidate.key.first}_${candidate.key.second}")) {
                            Text("مقایسهٔ دو رکورد")
                        }
                    }
                }
                if (page.count > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(enabled = page.index > 0, onClick = { pageIndex = page.index - 1 }) { Text("قبلی") }
                    Text("${page.index + 1} از ${page.count}")
                    OutlinedButton(enabled = page.index + 1 < page.count, onClick = { pageIndex = page.index + 1 }) { Text("بعدی") }
                }
            }
        }
    }
}

@Composable
private fun ReviewStateForPair(pair: DuplicatePair) {
    ReviewSupportingText(when (pair.decision) {
        DuplicateDecision.MERGE -> "پیوند ثبت‌شده؛ رکوردهای اصلی محفوظ‌اند."
        DuplicateDecision.KEEP_SEPARATE -> "مستقل نگه‌داشته شد."
        else -> if (pair.currentMatch) "در انتظار تصمیم دستی" else "پیشنهاد قبلی دیگر برقرار نیست."
    })
}

private fun decisionLabel(action: DuplicateDecision): String = when (action) {
    DuplicateDecision.MERGE -> "ادغام منطقی"
    DuplicateDecision.KEEP_SEPARATE -> "مستقل نگه‌داشتن"
    DuplicateDecision.UNDO -> "بازگردانی تصمیم"
}

@Composable
private fun DuplicateRecordCard(title: String, value: DuplicateRecord, showEvidence: Boolean) {
    val record = value.record
    ReviewPanel(title) {
        Text(reviewCardPlateLabel(record.plate, record.result != null, record.result?.originalOcrText),
            style = MaterialTheme.typography.titleLarge)
        reviewPlateOriginLabel(record.entry.manualPlateText, record.result?.plateText,
            record.result?.normalizedOcrText, record.result?.originalOcrText, record.entry.reviewStatus)
            ?.let { ReviewSupportingText(it) }
        ReviewSupportingText("گروه: ${value.batch.name} | منبع: ${batchSourceLabel(record.sourceKind)}")
        ReviewSupportingText("ثبت محلی: " + isolateReviewTimeForRtl(registrationLabel(value.batch, ZoneId.systemDefault())))
        record.track?.let { track ->
            ReviewSupportingText("زمان منبع: " + isolateReviewTimeForRtl(sourceClockLabel(track.firstSeenTicks,
                track.timebaseNumerator, track.timebaseDenominator)) + " تا " +
                isolateReviewTimeForRtl(sourceClockLabel(track.lastSeenTicks, track.timebaseNumerator, track.timebaseDenominator)))
            ReviewSupportingText("مشاهدات ذخیره‌شده: ${track.observationCount}")
        }
        ReviewStateLabel(record.entry.reviewStatus)
        ReviewSupportingText("تخلف: ${record.violation ?: "ثبت نشده"}")
        ReviewSupportingText("نشانی: ${record.address ?: "ثبت نشده"}")
        if (showEvidence) record.result?.frameImageId?.let { EvidencePreview(it, "فریم کامل") } ?: ReviewSupportingText("فریم کامل موجود نیست.")
        if (showEvidence) record.result?.cropImageId?.let { EvidencePreview(it, "برش پلاک", offerContrast = true) } ?: ReviewSupportingText("برش پلاک موجود نیست.")
    }
}
