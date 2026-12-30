package com.example.iranplatereader.app.ui.batch

import androidx.compose.ui.graphics.asImageBitmap
import android.database.sqlite.SQLiteException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.iranplatereader.app.ui.export.ExportScreen
import com.example.iranplatereader.app.ui.export.isEligibleForExport
import com.example.iranplatereader.core.database.PlateReaderDatabase
import java.io.IOException
import java.time.ZoneId
import com.example.iranplatereader.core.database.PlateObservationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RoomBatchScreen(databaseOverride: PlateReaderDatabase? = null, pageTitle: String = "گروه‌ها و بازبینی", historyView: Boolean = false) {
    val context = LocalContext.current
    val database = remember(context.applicationContext, databaseOverride) {
        databaseOverride ?: PlateReaderDatabase.create(context.applicationContext)
    }
    val repository = remember(database, context.applicationContext) {
        RoomBatchRepository(database, com.example.iranplatereader.app.media.EvidenceStore(context))
    }
    DisposableEffect(database, databaseOverride) { onDispose { if (databaseOverride == null) database.close() } }
    val scope = rememberCoroutineScope()
    var batchId by remember { mutableStateOf<String?>(null) }
    var recordId by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<BatchSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf("") }
    var violationSearch by remember { mutableStateOf("") }
    var addressSearch by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var pageIndex by remember(batchId, search, violationSearch, addressSearch, status) { mutableStateOf(0) }
    var plate by remember(recordId) { mutableStateOf("") }
    var defaultViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var defaultAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var customAddress by remember(batchId) { mutableStateOf("") }
    var changeViolation by remember(batchId) { mutableStateOf(false) }
    var changeAddress by remember(batchId) { mutableStateOf(false) }
    var confirmReplace by remember(batchId) { mutableStateOf(false) }
    LaunchedEffect(selected) { confirmReplace = false }
    var newViolation by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var dateStart by remember { mutableStateOf("") }
    var dateEnd by remember { mutableStateOf("") }
    val localZone = ZoneId.systemDefault()
    var observationRows by remember(recordId) { mutableStateOf<List<PlateObservationEntity>?>(null) }
    var observationFailed by remember(recordId) { mutableStateOf(false) }
    var observationPage by remember(recordId) { mutableStateOf(0) }
    LaunchedEffect(batchId, recordId, snapshot) {
        val owner = batchId ?: return@LaunchedEffect
        val id = recordId ?: return@LaunchedEffect
        try {
            observationRows = withContext(Dispatchers.IO) { repository.observations(owner, id) }
            observationFailed = false
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { observationRows = null; observationFailed = true }
    }

    fun runOperation(clearSelection: Boolean = false, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        val initializing = snapshot == null
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    operation()
                    repository.load(batchId)
                }
                snapshot = updated
                if (initializing) {
                    defaultViolation = updated.batch?.defaultViolationTypeId
                    defaultAddress = updated.batch?.defaultAddressPresetId
                }
                selected = if (clearSelection) emptySet() else selected.intersect(updated.records.map { it.entry.id }.toSet())
                if (clearSelection) confirmReplace = false
            } catch (failure: SQLiteException) {
                error = storageError(failure)
            } catch (failure: IOException) {
                error = storageError(failure)
            } catch (failure: StaleReviewException) {
                selected = emptySet()
                confirmReplace = false
                // The old displayed records must not remain actionable after a stale decision.
                snapshot = null
                plate = ""
                try {
                    snapshot = withContext(Dispatchers.IO) { repository.load(batchId) }
                    plate = snapshot?.records?.firstOrNull { it.entry.id == recordId }?.plate.orEmpty()
                    error = "رکورد تغییر کرده است؛ بازبینی و انتخاب را دوباره انجام دهید. هیچ تغییری ثبت نشد."
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { error = "رکورد تغییر کرده؛ بارگذاری دوباره انجام نشد." }
            } catch (failure: ReviewEvidenceException) {
                error = "فایل شواهد در دسترس یا معتبر نیست؛ تأیید انجام نشد."
            } catch (failure: IllegalArgumentException) {
                error = "داده یا انتخاب نامعتبر است؛ ذخیره انجام نشد."
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(batchId) {
        busy = true
        error = null
        try {
            val loaded = withContext(Dispatchers.IO) { repository.load(batchId) }
            snapshot = loaded
            selected = emptySet()
            defaultViolation = loaded.batch?.defaultViolationTypeId
            defaultAddress = loaded.batch?.defaultAddressPresetId
        } catch (failure: SQLiteException) {
            snapshot = null
            error = storageError(failure)
        } catch (failure: IOException) {
            snapshot = null
            error = storageError(failure)
        } finally {
            busy = false
        }
    }
    val currentRecord = snapshot?.records?.firstOrNull { it.entry.id == recordId }
    LaunchedEffect(recordId, currentRecord?.plate) { plate = currentRecord?.plate.orEmpty() }
    BackHandler(enabled = !busy && (recordId != null || batchId != null)) {
        if (recordId != null) recordId = null else { snapshot = null; batchId = null }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(pageTitle, modifier = Modifier.testTag("page-title"), style = MaterialTheme.typography.titleLarge)
        Text("فقط رکوردهای انتخاب‌شده، تأییدشده و دارای شواهد قابل خروجی هستند. تخلف و نشانی را کاربر ثبت می‌کند.")
        if (busy) Text("در حال خواندن یا ذخیره…")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (error != null && !busy) {
            OutlinedButton(onClick = { runOperation {} }) { Text("تلاش دوباره") }
        }
        val data = snapshot
        if (data != null && !busy) {
            if (batchId == null) {
                if (data.batches.isEmpty()) Text("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                Text(if (historyView) "تاریخچهٔ نوبت‌های ثبت‌شده، تازه‌ترین ابتدا؛ هر نوبت را برای بازبینی باز کنید."
                    else "یک گروه را برای گزارش فیلترشده و خروجی انتخابی باز کنید.")
                Text("بازهٔ تاریخ ثبت گروه (تقویم میلادی و زمان محلی دستگاه، نه تاریخ ضبط ویدئو)")
                OutlinedTextField(dateStart, { dateStart = it }, label = { Text("از YYYY-MM-DD") }, modifier = Modifier.fillMaxWidth().testTag("date_start"))
                OutlinedTextField(dateEnd, { dateEnd = it }, label = { Text("تا YYYY-MM-DD") }, modifier = Modifier.fillMaxWidth().testTag("date_end"))
                val dateRange = parseReviewDateRange(dateStart, dateEnd)
                if (dateRange == null) Text("بازهٔ تاریخ نامعتبر است؛ تاریخ ابتدا نباید پس از انتها باشد.")
                val shownBatches = if (dateRange == null) emptyList() else data.batches.filter {
                    dateRange.contains(registrationDate(it, localZone))
                }
                if (dateRange != null && shownBatches.isEmpty() && data.batches.isNotEmpty()) Text("گروهی در این بازه ثبت نشده است.")
                Text("تعداد گروه‌های نمایش‌داده‌شده: ${shownBatches.size}")
                shownBatches.forEach { batch ->
                    OutlinedButton(onClick = { snapshot = null; batchId = batch.id }, modifier = Modifier.fillMaxWidth().testTag("batch_${batch.id}")) {
                        Text(batch.name + "\nثبت محلی: " + registrationLabel(batch, localZone)
                            + "\nمنبع: " + batchSourceLabel(data.sourceKindsByProject[batch.projectId]))
                    }
                }
            } else if (data.batch == null) {
                Text("گروه دیگر موجود نیست.")
                OutlinedButton(onClick = { snapshot = null; batchId = null }) { Text("بازگشت به گروه‌ها") }
            } else if (recordId != null && currentRecord == null) {
                Text("رکورد دیگر موجود نیست.")
                OutlinedButton(onClick = { recordId = null }) { Text("بازگشت به رکوردها") }
            } else if (recordId != null && currentRecord != null) {
                val record = currentRecord
                OutlinedButton(onClick = { recordId = null }) { Text("بازگشت به رکوردها") }
                Text("بازبینی رکورد", style = MaterialTheme.typography.titleMedium)
                Text("وضعیت بازبینی این رکورد: ${statusLabel(record.entry.reviewStatus)}")
                record.track?.let { track ->
                    Text("بازهٔ عبور در ساعت منبع: " + sourceClockLabel(track.firstSeenTicks, track.timebaseNumerator, track.timebaseDenominator) +
                        " تا " + sourceClockLabel(track.lastSeenTicks, track.timebaseNumerator, track.timebaseDenominator))
                }
                Text("تخلف: ${record.violation ?: "انتخاب نشده"}")
                Text("نشانی: ${record.address ?: "انتخاب نشده"}")
                val frame = record.result?.frameImageId
                val crop = record.result?.cropImageId
                if (frame == null && crop == null) Text("تصویر شواهد در دسترس نیست.")
                var evidenceStatus by remember(record.result) { mutableStateOf<ReviewEvidenceStatus?>(null) }
                LaunchedEffect(record.result) {
                    evidenceStatus = repository.reviewEvidenceStatus(record)
                }
                when (evidenceStatus) {
                    null -> Text("در حال بررسی فایل‌های شواهد…")
                    ReviewEvidenceStatus.INVALID -> Text("فایل شواهد در دسترس یا معتبر نیست.", color = MaterialTheme.colorScheme.error)
                    ReviewEvidenceStatus.VALID_LEGACY_BOUNDS_UNKNOWN -> Text("مختصات برش قدیمی نامعلوم است؛ مطابقت تصاویر را دستی بررسی کنید.")
                    ReviewEvidenceStatus.VALID_KNOWN_BOUNDS -> Unit
                }
                var frameDisplayed by remember(frame, evidenceStatus) { mutableStateOf(false) }
                var cropDisplayed by remember(crop, evidenceStatus) { mutableStateOf(false) }
                if (evidenceStatus?.usable == true) {
                    frame?.let { EvidencePreview(it, "فریم کامل", onReady = { frameDisplayed = it }) }
                    crop?.let { EvidencePreview(it, "برش پلاک", offerContrast = true, onReady = { cropDisplayed = it }) }
                }
                if (record.plate.isNullOrBlank()) {
                    val raw = record.result?.originalOcrText?.takeIf { it.isNotBlank() }
                    Text(if (raw == null) "پلاک خوانده نشده؛ تصویر را بررسی کنید."
                        else "خوانش پیشنهادی تأییدنشده: $raw")
                }
                Text("مشاهدات OCR (زمان منبع؛ تصاویر فقط برای جفت شواهد منتخب ذخیره شده‌اند)")
                if (observationFailed) Text("مشاهدات در دسترس نیستند.")
                else observationRows?.let { rows ->
                    if (rows.isEmpty()) Text("مشاهده‌ای ثبت نشده است.")
                    val observationsPage = reviewPage(rows, observationPage, pageSize = 10)
                    observationsPage.records.forEach { observation ->
                        val winner = observation.id == record.result?.selectedObservationId
                        Text((if (winner) "مشاهدهٔ منتخب: " else "مشاهده: ") +
                            sourceClockLabel(observation.timestampTicks, observation.timebaseNumerator, observation.timebaseDenominator) +
                            " | خوانش: " + observation.rawOcrText.ifBlank { "نامعلوم" })
                    }
                    if (observationsPage.count > 1) Row {
                        OutlinedButton(enabled = observationsPage.index > 0, onClick = { observationPage = observationsPage.index - 1 }) { Text("قبلی") }
                        Text("${observationsPage.index + 1} از ${observationsPage.count}")
                        OutlinedButton(enabled = observationsPage.index + 1 < observationsPage.count, onClick = { observationPage = observationsPage.index + 1 }) { Text("بعدی") }
                    }
                } ?: Text("در حال خواندن مشاهدات…")
                Text("نشانی و تخلف باید صریحاً ثبت شوند. GPS تأییدشده در این نسخه موجود نیست.")
                if (record.entry.reviewStatus == "rejected") {
                    Button(onClick = { runOperation { repository.reopenReviewed(record) } }) { Text("بازکردن دوباره برای بازبینی") }
                } else {
                OutlinedButton(onClick = { selected = setOf(record.entry.id); recordId = null }) { Text("انتخاب این کارت برای ثبت تخلف و نشانی") }
                Text("پلاک دستی و تصمیم فقط برای این رکورد ذخیره می‌شوند.")
                OutlinedTextField(plate, { plate = it }, label = { Text("پلاک دستی") }, modifier = Modifier.fillMaxWidth().testTag("manual_plate"))
                Button(onClick = { runOperation { repository.savePlateReviewed(record, plate) } }, enabled = plate.isNotBlank()) {
                    Text("ذخیره پلاک و نیازمند بازبینی")
                }
                if (record.result == null) Text("نتیجهٔ متصل وجود ندارد؛ پلاک را می‌توانید دستی ثبت کنید.")
                if (plate.trim() != record.plate.orEmpty()) Text("پیش از تصمیم، تغییر پلاک را ذخیره کنید.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { runOperation { repository.decideReviewed(record, true) } },
                        enabled = plate.isNotBlank() && plate.trim() == record.plate.orEmpty() &&
                            !frame.isNullOrBlank() && !crop.isNullOrBlank() && frame != crop &&
                            !record.result?.selectedObservationId.isNullOrBlank() &&
                            evidenceStatus?.usable == true && frameDisplayed && cropDisplayed &&
                            !record.violation.isNullOrBlank() && !record.address.isNullOrBlank(),
                    ) { Text("تأیید دستی") }
                    OutlinedButton(
                        onClick = { runOperation { repository.decideReviewed(record, false) } },
                        enabled = plate.trim() == record.plate.orEmpty(),
                    ) { Text("رد") }
                }
                }
            } else {
                val batch = data.batch
                OutlinedButton(onClick = { snapshot = null; batchId = null; recordId = null }) { Text("بازگشت به گروه‌ها") }
                Text(batch.name, style = MaterialTheme.typography.titleMedium)
                val filtered = remember(data.records, search, status, violationSearch, addressSearch) {
                    filterRecords(data.records, search, status, violationSearch, addressSearch)
                }
                val approvedFiltered = remember(filtered) {
                    filtered.filter { it.isEligibleForExport() }.map { it.entry.id }
                }
                val page = reviewPage(filtered, pageIndex, pageSize = 8)
                val filteredIds = filtered.map { it.entry.id }.toSet()
                val visibleSelection = selected.isNotEmpty() && selected.all { it in filteredIds }
                val chosen = data.records.filter { it.entry.id in selected }
                if (selected.isNotEmpty() && !visibleSelection) Text("انتخاب پنهان یا نامعتبر است؛ انتخاب را پاک یا جایگزین کنید.")
                if (data.records.isNotEmpty()) ExportScreen(batch.id, database, selected,
                    visibleSelection && chosen.size == selected.size && chosen.all { it.isEligibleForExport() }, chosen)
                Text("کل: ${data.records.size} | نمایش: ${filtered.size} | انتخاب: ${selected.size}")
                Text("وضعیت رکوردها — نیازمند بازبینی: ${data.records.count { it.entry.reviewStatus == "needs_review" }} | تأیید دستی: ${data.records.count { it.entry.reviewStatus == "human_confirmed" }} | رد: ${data.records.count { it.entry.reviewStatus == "rejected" }}")
                Text("بدون تخلف: ${data.records.count { it.violation.isNullOrBlank() }} | بدون نشانی: ${data.records.count { it.address.isNullOrBlank() }}")
                OutlinedTextField(search, { search = it }, label = { Text("جستجوی پلاک") }, modifier = Modifier.fillMaxWidth().testTag("filter_plate"))
                OutlinedTextField(violationSearch, { violationSearch = it }, label = { Text("فیلتر تخلف") }, modifier = Modifier.fillMaxWidth().testTag("filter_violation"))
                OutlinedTextField(addressSearch, { addressSearch = it }, label = { Text("فیلتر نشانی") }, modifier = Modifier.fillMaxWidth().testTag("filter_address"))
                listOf(null, "needs_review", "human_confirmed", "rejected").forEach { value ->
                    OutlinedButton(onClick = { status = value }) { Text("${if (status == value) "✓ " else ""}${if (value == null) "همه وضعیت‌ها" else statusLabel(value)}") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selected = page.records.map { it.entry.id }.toSet() }) { Text("جایگزینی با همین صفحه") }
                    OutlinedButton(onClick = { selected = emptySet() }) { Text("پاک‌کردن انتخاب") }
                }
                OutlinedButton(
                    enabled = approvedFiltered.isNotEmpty(),
                    onClick = { selected = approvedFiltered.toSet() },
                ) { Text("جایگزینی با ${approvedFiltered.size} مورد تأییدشدهٔ این فیلتر") }
                if (data.records.isEmpty()) Text("این گروه رکوردی ندارد.")
                else if (filtered.isEmpty()) Text("رکوردی با این فیلتر پیدا نشد.")
                page.records.forEach { record ->
                    androidx.compose.runtime.key(record.entry.id) {
                        OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Checkbox(checked = record.entry.id in selected, onCheckedChange = { checked ->
                                        selected = if (checked) selected + record.entry.id else selected - record.entry.id
                                    })
                                    OutlinedButton(onClick = { recordId = record.entry.id },
                                        modifier = Modifier.weight(1f).testTag("record_${record.entry.id}")) {
                                        Text("${record.plate ?: "پلاک خوانده نشده"} — ${statusLabel(record.entry.reviewStatus)}")
                                    }
                                }
                                record.track?.let { track ->
                                    Text("زمان عبور در منبع: " + sourceClockLabel(track.firstSeenTicks, track.timebaseNumerator, track.timebaseDenominator) +
                                        " تا " + sourceClockLabel(track.lastSeenTicks, track.timebaseNumerator, track.timebaseDenominator))
                                }
                                Text(if (record.sourceKind == "VIDEO_FILE") "منبع: ویدئو" else "منبع: ثبت دوربین/نامعلوم")
                                Text("تخلف: ${record.violation ?: "ثبت نشده"}")
                                Text("نشانی: ${record.address ?: "ثبت نشده"}")
                                record.result?.frameImageId?.let { EvidencePreview(it, "فریم کامل", thumbnail = true) }
                                    ?: Text("فریم کامل موجود نیست.")
                                record.result?.cropImageId?.let { EvidencePreview(it, "برش پلاک", thumbnail = true) }
                                    ?: Text("برش پلاک موجود نیست.")
                            }
                        }
                    }
                }
                if (page.count > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(enabled = page.index > 0, onClick = { pageIndex = page.index - 1 }) { Text("قبلی") }
                        Text("صفحه ${page.index + 1} از ${page.count}")
                        OutlinedButton(enabled = page.index + 1 < page.count, onClick = { pageIndex = page.index + 1 }) { Text("بعدی") }
                    }
                }
                Text("ثبت دستی برای ${selected.size} کارت انتخاب‌شده", style = MaterialTheme.typography.titleMedium)
                Text("فیلدهای علامت‌نخورده بدون تغییر می‌مانند. تغییر اطلاعات نیاز به تأیید مجدد دارد.")
                Row { Checkbox(changeViolation, { changeViolation = it; confirmReplace = false }, modifier = Modifier.testTag("change_violation")); Text("تغییر تخلف") }
                if (changeViolation) ChoiceButtons("تخلف", overrideViolation,
                    data.violations.filter { it.isActive }.map { it.id to it.label }) { overrideViolation = it; confirmReplace = false }
                Row { Checkbox(changeAddress, { changeAddress = it; confirmReplace = false }, modifier = Modifier.testTag("change_address")); Text("تغییر نشانی") }
                if (changeAddress) {
                    OutlinedTextField(customAddress, { customAddress = it; confirmReplace = false },
                        label = { Text("نشانی دستی (خالی یعنی پاک‌کردن)") }, modifier = Modifier.fillMaxWidth().testTag("address_manual"))
                }
                Row { Checkbox(confirmReplace, { confirmReplace = it }, modifier = Modifier.testTag("confirm_changes")); Text("تغییر فیلدهای علامت‌خورده برای همین ${selected.size} مورد را تأیید می‌کنم") }
                Button(
                    enabled = visibleSelection && confirmReplace && (changeViolation || changeAddress) &&
                        chosen.none { it.entry.reviewStatus == "rejected" },
                    onClick = {
                        val ids = selected.toSet()
                        val violation = overrideViolation
                        val address = customAddress
                        val editViolation = changeViolation
                        val editAddress = changeAddress
                        val expected = chosen.toList()
                        runOperation(clearSelection = true) {
                            repository.setReviewedOverrides(batch.id, ids, expected, violation, null, address, editViolation, editAddress)
                        }
                    },
                ) { Text("ثبت تغییرات دستی") }
                Text("افزودن گزینه توسط کاربر")
                OutlinedTextField(newViolation, { newViolation = it }, label = { Text("عنوان تخلف") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = newViolation.isNotBlank(), onClick = { runOperation { repository.addViolation(newViolation) } }) { Text("افزودن تخلف") }
                Text("مدیریت عنوان‌ها: غیرفعال‌سازی یا جایگزینی، گزارش‌های قبلی را تغییر نمی‌دهد.")
                data.violations.filter { it.isActive }.forEach { type ->
                    Text(type.label)
                    OutlinedButton(onClick = { runOperation { repository.deactivateViolation(type.id) } }) { Text("غیرفعال‌سازی") }
                    OutlinedButton(enabled = newViolation.isNotBlank() && newViolation.trim() != type.label,
                        onClick = { val title = newViolation; runOperation { repository.replaceViolation(type.id, title) } }) { Text("جایگزینی با عنوان واردشده") }
                }
                OutlinedTextField(newAddress, { newAddress = it }, label = { Text("نشانی") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = newAddress.isNotBlank(), onClick = { runOperation { repository.addAddress(newAddress) } }) { Text("افزودن نشانی") }
            }
        }
        Text("", modifier = Modifier.padding(bottom = 16.dp))
    }
}

@Composable
private fun ChoiceButtons(label: String, selected: String?, options: List<Pair<String, String>>, change: (String?) -> Unit) {
    Text(label)
    OutlinedButton(onClick = { change(null) }) { Text("${if (selected == null) "✓ " else ""}پیش‌فرض / بدون انتخاب") }
    options.forEach { (id, name) ->
        OutlinedButton(onClick = { change(id) }) { Text("${if (selected == id) "✓ " else ""}$name") }
    }
}

private fun statusLabel(status: String?): String = when (status) {
    "needs_review" -> "نیازمند بازبینی"
    "human_confirmed" -> "تأیید دستی"
    "rejected" -> "رد شده"
    null -> "بدون نتیجه"
    else -> "وضعیت ناشناخته"
}

private fun storageError(failure: Exception): String =
    "خواندن یا ذخیره انجام نشد (${failure.javaClass.simpleName})؛ دوباره تلاش کنید."

@Composable
private fun EvidencePreview(
    id: String, description: String, offerContrast: Boolean = false, thumbnail: Boolean = false,
    onReady: ((Boolean) -> Unit)? = null,
) = androidx.compose.runtime.key(id) {
    val context = LocalContext.current
    var image by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var contrast by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(id, thumbnail) {
        // Only recycle a decoded bitmap that never reached composition (e.g. cancelled load).
        // Displayed bitmaps are relinquished with this key's state, not recycled while rendering.
        var decoded: android.graphics.Bitmap? = null
        var shown = false
        try {
            withContext(Dispatchers.IO) {
                val store = com.example.iranplatereader.app.media.EvidenceStore(context)
                decoded = loadReviewPreview(store, id, thumbnail)
            }
            image = decoded
            shown = true
            failed = image == null
            onReady?.invoke(!failed)
        } finally {
            if (!shown) decoded?.recycle()
        }
    }
    image?.let { bitmap ->
        val displayBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        val colorFilter = if (contrast) androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
                1.24f, 0f, 0f, 0f, -30f,
                0f, 1.24f, 0f, 0f, -30f,
                0f, 0f, 1.24f, 0f, -30f,
                0f, 0f, 0f, 1f, 0f,
            )),
        ) else null
        Text(description, style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.Image(
            bitmap = displayBitmap,
            contentDescription = description,
            modifier = Modifier.fillMaxWidth().heightIn(max = if (thumbnail) 130.dp else if (offerContrast) 210.dp else 360.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            colorFilter = colorFilter,
        )
        if (offerContrast) OutlinedButton(onClick = { contrast = !contrast }) {
            Text(if (contrast) "نمایش برش اصلی" else "نمایش برش با کنتراست بیشتر")
        }
        // An explicit accessible control instead of relying on a hidden gesture; no second decode.
        if (!thumbnail) OutlinedButton(onClick = { expanded = true }) {
            Text("نمایش بزرگ‌تر "+description)
        }
        if (expanded) Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Column(
                    Modifier.padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(description, style = MaterialTheme.typography.titleLarge)
                    androidx.compose.foundation.Image(
                        bitmap = displayBitmap,
                        contentDescription = "نمای بزرگ‌تر "+description,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        colorFilter = colorFilter,
                    )
                    Text("فقط اندازهٔ نمایش تغییر می‌کند؛ فایل اصلی بدون تغییر است.")
                    if (contrast) OutlinedButton(onClick = { contrast = false }) {
                        Text("نمایش برش اصلی")
                    }
                    OutlinedButton(onClick = { expanded = false }) { Text("بستن نمای بزرگ‌تر") }
                }
            }
        }
    }
    if (failed) Text("تصویر شواهد در دسترس نیست.")
}
