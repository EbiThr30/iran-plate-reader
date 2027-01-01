package com.example.iranplatereader.app.ui.batch

import androidx.compose.ui.graphics.asImageBitmap
import android.database.sqlite.SQLiteException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.iranplatereader.app.ui.export.ExportScreen
import com.example.iranplatereader.app.ui.export.isEligibleForExport
import com.example.iranplatereader.app.ui.LocalUiDatabase
import com.example.iranplatereader.core.database.PlateReaderDatabase
import java.io.IOException
import java.time.ZoneId
import com.example.iranplatereader.core.database.PlateObservationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RoomBatchScreen(
    databaseOverride: PlateReaderDatabase? = null,
    pageTitle: String = "گروه‌ها و بازبینی",
    historyView: Boolean = false,
    showGroupDateFilter: Boolean = true,
    initialBatchId: String? = null,
) {
    val context = LocalContext.current
    val database = remember(context.applicationContext, databaseOverride) {
        databaseOverride ?: LocalUiDatabase.get(context)
    }
    val repository = remember(database, context.applicationContext) {
        RoomBatchRepository(database, com.example.iranplatereader.app.media.EvidenceStore(context))
    }
    // The production UI handle lives for the application process. A supplied
    // test/database override remains caller-owned; neither closes on navigation.
    val scope = rememberCoroutineScope()
    var batchId by remember(initialBatchId) { mutableStateOf(initialBatchId) }
    var duplicatesOpen by remember { mutableStateOf(false) }
    var recordId by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<BatchSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var search by remember(batchId) { mutableStateOf("") }
    var violationSearch by remember(batchId) { mutableStateOf("") }
    var addressSearch by remember(batchId) { mutableStateOf("") }
    var status by remember(batchId) { mutableStateOf<String?>(null) }
    var pageIndex by remember(batchId, search, violationSearch, addressSearch, status) { mutableStateOf(0) }
    var plate by remember(recordId) { mutableStateOf("") }
    var defaultViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var defaultAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var customAddress by remember(batchId) { mutableStateOf("") }
    var changeViolation by remember(batchId) { mutableStateOf(false) }
    var changeAddress by remember(batchId) { mutableStateOf(false) }
    var confirmedChange by remember(batchId) { mutableStateOf<BulkReviewChange?>(null) }
    val currentChange = BulkReviewChange(selected, changeViolation, overrideViolation, changeAddress, customAddress)
    val confirmReplace = confirmedChange?.authorizes(currentChange) == true
    fun selectCards(ids: Set<String>) {
        if (selected != ids) confirmedChange = null
        selected = ids
    }
    var newViolation by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var dateStart by remember { mutableStateOf("") }
    var dateEnd by remember { mutableStateOf("") }
    var groupSearch by remember { mutableStateOf("") }
    var groupSource by remember { mutableStateOf<String?>(null) }
    val localZone = ZoneId.systemDefault()
    val currentRecord = snapshot?.records?.firstOrNull { it.entry.id == recordId }
    // Reset on a changed selected record, without scanning or comparing the
    // entire batch again. The existing query reloads only this record's history.
    var observationRows by remember(batchId, recordId, currentRecord) { mutableStateOf<List<PlateObservationEntity>?>(null) }
    var observationFailed by remember(batchId, recordId, currentRecord) { mutableStateOf(false) }
    var observationPage by remember(recordId) { mutableStateOf(0) }
    LaunchedEffect(batchId, recordId, snapshot) {
        val owner = batchId ?: return@LaunchedEffect
        val id = recordId ?: return@LaunchedEffect
        observationRows = null
        observationFailed = false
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
                selectCards(if (clearSelection) emptySet() else selected.intersect(updated.records.map { it.entry.id }.toSet()))
                confirmedChange = null
            } catch (failure: SQLiteException) {
                error = storageError(failure)
            } catch (failure: IOException) {
                error = storageError(failure)
            } catch (failure: StaleReviewException) {
                selectCards(emptySet())
                confirmedChange = null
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
            selectCards(emptySet())
            confirmedChange = null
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
    LaunchedEffect(recordId, currentRecord?.plate) { plate = currentRecord?.plate.orEmpty() }
    BackHandler(enabled = !busy && (duplicatesOpen || recordId != null || batchId != null)) {
        if (duplicatesOpen) duplicatesOpen = false
        else if (recordId != null) recordId = null else { snapshot = null; batchId = null }
    }

    // A detail opened from a low card must start at its heading, not inherit the
    // old list offset. Returning to the same batch restores its ordinary scroll.
    val groupsScroll = rememberScrollState()
    val cardsScroll = remember(batchId, pageIndex) { ScrollState(0) }
    val detailScroll = remember(batchId, recordId) { ScrollState(0) }
    val duplicateScroll = remember(duplicatesOpen) { ScrollState(0) }
    val screenScroll = when {
        duplicatesOpen -> duplicateScroll
        recordId != null -> detailScroll
        batchId != null -> cardsScroll
        else -> groupsScroll
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(screenScroll),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(pageTitle, modifier = Modifier.testTag("page-title").semantics { heading() },
            style = MaterialTheme.typography.headlineSmall)
        ReviewSupportingText(if (pageTitle == "گزارش و خروجی" || batchId != null)
            "فقط انتخاب‌های تأییدشده و دارای شواهد قابل خروجی‌اند."
            else "گروه‌های محلی و بازبینی دستی")
        if (busy) ReviewNotice("در حال خواندن یا ذخیره…", announce = true)
        error?.let { message ->
            ReviewPanel("ذخیره یا بارگذاری ناموفق", modifier = Modifier.testTag("review_error_panel")) {
                ReviewNotice(message, warning = true)
                if (!busy) OutlinedButton(onClick = { runOperation {} },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("تلاش دوباره") }
            }
        }
        if (!busy) OutlinedButton(onClick = { duplicatesOpen = !duplicatesOpen },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("duplicates_screen")) {
            Text(if (duplicatesOpen) "بازگشت به بازبینی" else "بررسی احتمال تکرار")
        }
        val data = snapshot
        if (duplicatesOpen && !busy) DuplicateReviewPanel(database, databaseOverride != null)
        else if (data != null && !busy) {
            if (batchId == null) {
                val dateRange = parseReviewDateRange(dateStart, dateEnd)
                val shownBatches = filterReviewBatches(
                    data.batches, data.sourceKindsByProject, dateRange, localZone, groupSearch, groupSource,
                )
                ReviewPanel("گروه‌های ذخیره‌شده", Modifier.testTag("review_groups_panel")) {
                    Text("تعداد گروه‌های نمایش‌داده‌شده: ${shownBatches.size}", style = MaterialTheme.typography.titleMedium)
                    if (data.batches.isEmpty()) ReviewNotice("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                    else if (dateRange != null && shownBatches.isEmpty()) ReviewNotice(
                        if (groupSearch.isBlank() && groupSource == null) "گروهی در این بازه ثبت نشده است."
                        else "گروهی مطابق فیلتر پیدا نشد.",
                    )
                    ReviewSupportingText(if (historyView) "تاریخچهٔ نوبت‌های ثبت‌شده، تازه‌ترین ابتدا"
                        else "یک گروه را برای بازبینی و خروجی انتخابی باز کنید.")
                }
                if (showGroupDateFilter) ReviewPanel("فیلتر تاریخ ثبت گروه", Modifier.testTag("review_date_panel")) {
                    ReviewSupportingText("تقویم میلادی و زمان محلی دستگاه، نه تاریخ ضبط ویدئو")
                    OutlinedTextField(dateStart, { dateStart = it }, label = { Text("از YYYY-MM-DD") },
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        isError = dateRange == null,
                        modifier = Modifier.fillMaxWidth().testTag("date_start"))
                    OutlinedTextField(dateEnd, { dateEnd = it }, label = { Text("تا YYYY-MM-DD") },
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        isError = dateRange == null,
                        modifier = Modifier.fillMaxWidth().testTag("date_end"))
                    if (dateRange == null) ReviewNotice("بازهٔ تاریخ نامعتبر است؛ تاریخ ابتدا نباید پس از انتها باشد.", warning = true)
                }
                if (historyView) ReviewPanel("جستجو و منبع گروه", Modifier.testTag("history_filters_panel")) {
                    OutlinedTextField(groupSearch, { groupSearch = it }, label = { Text("جستجوی نام گروه") },
                        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("history_search"))
                    listOf(null, "VIDEO_FILE", "LIVE_CAMERA", "UNKNOWN").chunked(2).forEach { choices ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            choices.forEach { source ->
                                val active = groupSource == source
                                val label = if (source == null) "همه منابع" else batchSourceLabel(source)
                                val modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .testTag("history_source_${source ?: "all"}").semantics { this.selected = active }
                                if (active) Button(onClick = { groupSource = source }, modifier = modifier,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) { Text(label) }
                                else OutlinedButton(onClick = { groupSource = source }, modifier = modifier,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) { Text(label) }
                            }
                        }
                    }
                    OutlinedButton(onClick = {
                        groupSearch = ""; groupSource = null; dateStart = ""; dateEnd = ""
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("history_clear_filters")) {
                        Text("پاک‌کردن فیلترها")
                    }
                }
                shownBatches.forEach { batch ->
                    androidx.compose.runtime.key(batch.id) {
                        ReviewPanel(batch.name) {
                            ReviewSupportingText("ثبت محلی: " + isolateReviewTimeForRtl(registrationLabel(batch, localZone)))
                            ReviewSupportingText("منبع: " + batchSourceLabel(data.sourceKindsByProject[batch.projectId]))
                            OutlinedButton(onClick = { snapshot = null; batchId = batch.id },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("batch_${batch.id}")) {
                                Text("بازکردن گروه")
                            }
                        }
                    }
                }
            } else if (data.batch == null) {
                ReviewNotice("گروه دیگر موجود نیست.", warning = true)
                OutlinedButton(onClick = { snapshot = null; batchId = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("بازگشت به گروه‌ها") }
            } else if (recordId != null && currentRecord == null) {
                ReviewNotice("رکورد دیگر موجود نیست.", warning = true)
                OutlinedButton(onClick = { recordId = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("بازگشت به رکوردها") }
            } else if (recordId != null && currentRecord != null) {
                val record = currentRecord
                OutlinedButton(onClick = { recordId = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("بازگشت به رکوردها") }
                ReviewPanel("بازبینی رکورد", Modifier.testTag("review_detail_panel")) {
                    ReviewStateLabel(record.entry.reviewStatus, prefix = "وضعیت بازبینی این رکورد: ")
                    val parts = reviewPlateParts(record.plate)
                    if (parts != null) ReviewPlateStrip(parts)
                    else Text(reviewCardPlateLabel(record.plate, record.result != null, record.result?.originalOcrText),
                        style = MaterialTheme.typography.titleLarge)
                    if (record.entry.reviewStatus == "needs_review" && record.entry.manualPlateText == null) {
                        record.result?.let { result ->
                            val label = if (result.normalizedOcrText.isNullOrBlank()) "مشکوک · نیازمند بازبینی"
                                else "پیشنهادی / تأیید نشده"
                            val score = result.confidence?.let { " · امتیاز مدل ${(it * 100).toInt()} از ۱۰۰" }.orEmpty()
                            ReviewSupportingText(label + score)
                        }
                    }
                    reviewPlateOriginLabel(record.entry.manualPlateText, record.result?.plateText,
                        record.result?.normalizedOcrText, record.result?.originalOcrText, record.entry.reviewStatus)
                        ?.let { ReviewSupportingText(it) }
                    record.track?.let { track ->
                        ReviewSupportingText("بازهٔ عبور در ساعت منبع: " + isolateReviewTimeForRtl(sourceClockLabel(track.firstSeenTicks, track.timebaseNumerator, track.timebaseDenominator)) +
                            " تا " + isolateReviewTimeForRtl(sourceClockLabel(track.lastSeenTicks, track.timebaseNumerator, track.timebaseDenominator)))
                    }
                    Text("تخلف: ${record.violation ?: "انتخاب نشده"}", style = MaterialTheme.typography.bodyMedium)
                    Text("نشانی: ${record.address ?: "انتخاب نشده"}", style = MaterialTheme.typography.bodyMedium)
                }
                val frame = record.result?.frameImageId
                val crop = record.result?.cropImageId
                var evidenceStatus by remember(record.result) { mutableStateOf<ReviewEvidenceStatus?>(null) }
                LaunchedEffect(record.result) {
                    evidenceStatus = repository.reviewEvidenceStatus(record)
                }
                var frameDisplayed by remember(frame, evidenceStatus) { mutableStateOf(false) }
                var cropDisplayed by remember(crop, evidenceStatus) { mutableStateOf(false) }
                ReviewPanel("شواهد ذخیره‌شده", Modifier.testTag("review_evidence_panel")) {
                    if (frame == null && crop == null) ReviewNotice("تصویر شواهد در دسترس نیست.")
                    else when (evidenceStatus) {
                        null -> ReviewNotice("در حال بررسی فایل‌های شواهد…")
                        ReviewEvidenceStatus.INVALID -> ReviewNotice("فایل شواهد در دسترس یا معتبر نیست.", warning = true)
                        ReviewEvidenceStatus.DISPLAY_ONLY_LEGACY_UNBOUND -> ReviewNotice("این تصاویر قدیمی به مشاهده‌ای متصل نیستند؛ فقط برای نمایش هستند و تأیید یا خروجی آن‌ها مجاز نیست.", warning = true)
                        ReviewEvidenceStatus.VALID_LEGACY_BOUNDS_UNKNOWN -> ReviewNotice("مختصات برش قدیمی نامعلوم است؛ مطابقت تصاویر را دستی بررسی کنید.")
                        ReviewEvidenceStatus.VALID_KNOWN_BOUNDS -> Unit
                    }
                    if (evidenceStatus?.displayable == true) {
                        frame?.let { EvidencePreview(it, "فریم کامل", onReady = { frameDisplayed = it }) }
                        crop?.let { EvidencePreview(it, "برش پلاک", offerContrast = true, onReady = { cropDisplayed = it }) }
                    }
                    if (record.plate.isNullOrBlank()) {
                        Text(reviewUnconfirmedReadingLabel(record.plate, record.result?.originalOcrText)
                            ?: if (record.result == null) "نتیجهٔ تشخیص متصل نیست."
                                else "متن قابل اتکا ثبت نشده؛ از روی داده‌ها علت مشخص نیست. تصویر را بررسی کنید.")
                    }
                }
                ReviewPanel("ثبت دستی", Modifier.testTag("review_manual_panel")) {
                    ReviewSupportingText("نشانی و تخلف باید صریحاً ثبت شوند. GPS تأییدشده موجود نیست.")
                    if (record.entry.reviewStatus == "rejected") {
                        Button(onClick = { runOperation { repository.reopenReviewed(record) } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("بازکردن دوباره برای بازبینی") }
                    } else {
                    OutlinedButton(onClick = { selectCards(setOf(record.entry.id)); recordId = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("انتخاب این کارت برای ثبت تخلف و نشانی") }
                    Text("پلاک دستی و تصمیم فقط برای این رکورد ذخیره می‌شوند.")
                    OutlinedTextField(plate, { plate = it }, label = { Text("پلاک دستی") }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.fillMaxWidth().testTag("manual_plate"))
                    Button(onClick = { runOperation { repository.savePlateReviewed(record, plate) } }, enabled = plate.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("ذخیره پلاک و نیازمند بازبینی")
                    }
                    if (record.result == null) Text("نتیجهٔ متصل وجود ندارد؛ پلاک را می‌توانید دستی ثبت کنید.")
                    if (plate.trim() != record.plate.orEmpty()) Text("پیش از تصمیم، تغییر پلاک را ذخیره کنید.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { runOperation { repository.decideReviewed(record, true) } },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = plate.isNotBlank() && plate.trim() == record.plate.orEmpty() &&
                                !frame.isNullOrBlank() && !crop.isNullOrBlank() && frame != crop &&
                                !record.result?.selectedObservationId.isNullOrBlank() &&
                                evidenceStatus?.approvable == true && frameDisplayed && cropDisplayed &&
                                !record.violation.isNullOrBlank() && !record.address.isNullOrBlank(),
                        ) { Text("تأیید دستی") }
                        OutlinedButton(
                            onClick = { runOperation { repository.decideReviewed(record, false) } },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = plate.trim() == record.plate.orEmpty(),
                        ) { Text("رد") }
                    }
                    }
                }
                ReviewPanel("مشاهدات OCR", Modifier.testTag("review_observations_panel")) {
                    ReviewSupportingText("زمان منبع؛ جفت تصاویر هر مشاهده در صورت موجود بودن از بایگانی خوانده می‌شود. در رکوردهای قدیمی ممکن است تصاویر این لحظه در دسترس نباشند.")
                    if (observationFailed) ReviewNotice("مشاهدات در دسترس نیستند.", warning = true)
                    else observationRows?.let { rows ->
                        if (rows.isEmpty()) {
                            ReviewSupportingText("مشاهده‌ای ثبت نشده است؛ توافق خوانش‌ها قابل محاسبه نیست.")
                        } else {
                            val selectedModel = record.result?.let { result ->
                                result.normalizedOcrText?.takeIf { !result.originalOcrText.isNullOrBlank() }
                            }
                            val agreement = remember(rows, selectedModel, record.entry.manualPlateText) {
                                summarizeReviewOcrAgreement(selectedModel, record.entry.manualPlateText,
                                    rows.asSequence().map { ReviewObservedOcr(it.rawOcrText, it.normalizedOcrText) })
                            }
                            Text("توافق خوانش‌های ثبت‌شده", style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.testTag("review_ocr_agreement"))
                            ReviewSupportingText("${agreement.total} مشاهده | خوانش کامل: ${agreement.complete} | متن‌های کامل متمایز: ${agreement.distinctComplete}")
                            agreement.selectedModelText?.let { modelText ->
                                ReviewSupportingText("خوانش مدل منتخب: ${reviewPlateLabel(modelText)}")
                                ReviewSupportingText("مشاهدهٔ کامل یکسان با این خوانش: ${agreement.supportingSelected} | متفاوت: ${agreement.differingComplete}")
                            } ?: ReviewSupportingText("خوانش مدل منتخب کامل نیست؛ متنی از روی شمارش انتخاب نمی‌شود.")
                            ReviewSupportingText("بدون متن ثبت‌شده: ${agreement.withoutStoredText} | ناقص، مبهم یا ناسازگار: ${agreement.incompleteOrAmbiguous}")
                            ReviewSupportingText("نبود متن ثبت‌شده لزوماً به معنی نبود پلاک نیست؛ علت خوانش نامعلوم است.")
                            if (agreement.conflictingCompleteReads) {
                                ReviewNotice("خوانش‌های کامل با یکدیگر یا خوانش منتخب اختلاف دارند؛ شواهد را دستی بررسی کنید.", warning = true)
                            } else if (agreement.supportingSelected == 0) {
                                ReviewNotice("خوانش مدل منتخب در مشاهده‌های کامل ثبت‌شده یافت نشد؛ شواهد را دستی بررسی کنید.", warning = true)
                            }
                            if (agreement.hasManualValue) ReviewSupportingText("مقدار دستی یا بازبینی‌شده مستقل از این شمارش است و تغییر نمی‌کند.")
                            ReviewSupportingText("توافق بین فریم‌ها معیار دقت نیست و هرگز به تأیید خودکار منجر نمی‌شود.")
                            val frames = remember(rows) { trackFrameCounts(rows) }
                            if (frames == null) {
                                ReviewNotice("زمان یا شناسهٔ مسیر ناسازگار است. شمار فریم‌ها قابل محاسبه نیست.", warning = true)
                            } else {
                                Text("فریم‌های متمایز این مسیر", style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.testTag("review_track_frames"))
                                ReviewSupportingText("ثبت‌شده: ${frames.detected} | واجد شرایط ورود به رأی‌گیری: ${frames.eligible} | خوانش معتبر از نظر قالب و امتیاز: ${frames.usable}")
                                ReviewSupportingText("این شمارش فقط برای همین مسیر است. ممکن است یک عبور چند مسیر داشته باشد یا اصلاً ثبت نشده باشد.")
                            }
                            val observationsPage = reviewPage(rows, observationPage, pageSize = 10)
                            var expandedId by remember(recordId, observationsPage.index) { mutableStateOf<String?>(null) }
                            observationsPage.records.forEach { observation ->
                                val winner = observation.id == record.result?.selectedObservationId
                                Text((if (winner) "مشاهدهٔ منتخب: " else "مشاهده: ") +
                                    isolateReviewTimeForRtl(sourceClockLabel(observation.timestampTicks, observation.timebaseNumerator, observation.timebaseDenominator)) +
                                    " | " + reviewObservationReadingLabel(observation.rawOcrText, observation.normalizedOcrText))
                                val expanded = expandedId == observation.id
                                OutlinedButton(onClick = { expandedId = if (expanded) null else observation.id }) {
                                    Text(if (expanded) "بستن تصاویر" else "مشاهدهٔ تصاویر این لحظه")
                                }
                                if (expanded) ArchivedObservation(observation)
                            }
                            if (observationsPage.count > 1) Row {
                                OutlinedButton(enabled = observationsPage.index > 0, onClick = { observationPage = observationsPage.index - 1 }) { Text("قبلی") }
                                Text("${observationsPage.index + 1} از ${observationsPage.count}")
                                OutlinedButton(enabled = observationsPage.index + 1 < observationsPage.count, onClick = { observationPage = observationsPage.index + 1 }) { Text("بعدی") }
                            }
                        }
                    } ?: Text("در حال خواندن مشاهدات…")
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
                ReviewPanel("خلاصهٔ گروه", Modifier.testTag("review_summary_panel")) {
                    Text("کل: ${data.records.size} | مطابق فیلتر: ${filtered.size} | انتخاب: ${selected.size}",
                        style = MaterialTheme.typography.titleMedium)
                    ReviewSupportingText("نیازمند بازبینی: ${data.records.count { it.entry.reviewStatus == "needs_review" }} | تأیید دستی: ${data.records.count { it.entry.reviewStatus == "human_confirmed" }} | رد: ${data.records.count { it.entry.reviewStatus == "rejected" }}")
                    ReviewSupportingText("بدون تخلف: ${data.records.count { it.violation.isNullOrBlank() }} | بدون نشانی: ${data.records.count { it.address.isNullOrBlank() }}")
                }
                ReviewPanel("جستجو و فیلتر", Modifier.testTag("review_filters_panel")) {
                    OutlinedTextField(search, { search = it; confirmedChange = null }, label = { Text("جستجوی پلاک") }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.fillMaxWidth().testTag("filter_plate"))
                    OutlinedTextField(violationSearch, { violationSearch = it; confirmedChange = null }, label = { Text("فیلتر تخلف") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("filter_violation"))
                    OutlinedTextField(addressSearch, { addressSearch = it; confirmedChange = null }, label = { Text("فیلتر نشانی") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("filter_address"))
                    listOf(null, "needs_review", "human_confirmed", "rejected").chunked(2).forEach { choices ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            choices.forEach { value ->
                                val active = status == value
                                val label = "${if (active) "✓ " else ""}${if (value == null) "همه وضعیت‌ها" else statusLabel(value)}"
                                val target = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .testTag("review_status_${value ?: "all"}").semantics { this.selected = active }
                                if (active) Button(onClick = { status = value; confirmedChange = null },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = target) { Text(label) }
                                else OutlinedButton(onClick = { status = value; confirmedChange = null },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = target) { Text(label) }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = {
                    search = ""; violationSearch = ""; addressSearch = ""; status = null; confirmedChange = null
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("clear_review_filters")) {
                    Text("پاک‌کردن فیلترها")
                }
                ReviewPanel("انتخاب کارت‌ها", Modifier.testTag("review_selection_panel")) {
                    if (selected.isNotEmpty() && !visibleSelection) ReviewNotice("بخشی از انتخاب خارج از فیلتر یا نامعتبر است؛ انتخاب را پاک یا جایگزین کنید.", warning = true)
                    else ReviewSupportingText("تعداد انتخاب: ${selected.size} (در همین صفحه: ${page.records.count { it.entry.id in selected }})")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { selectCards(page.records.map { it.entry.id }.toSet()) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("جایگزینی با همین صفحه") }
                        OutlinedButton(onClick = { selectCards(emptySet()) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("پاک‌کردن انتخاب") }
                    }
                    OutlinedButton(
                        enabled = approvedFiltered.isNotEmpty(),
                        onClick = { selectCards(approvedFiltered.toSet()) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("جایگزینی با ${approvedFiltered.size} مورد تأییدشدهٔ این فیلتر") }
                }
                if (data.records.isNotEmpty()) ExportScreen(batch.id, database, selected,
                    visibleSelection && chosen.size == selected.size && chosen.all { it.isEligibleForExport() }, chosen)
                if (data.records.isEmpty()) ReviewNotice("این گروه رکوردی ندارد.")
                else if (filtered.isEmpty()) ReviewNotice("رکوردی با این فیلتر پیدا نشد.")
                page.records.forEachIndexed { index, record ->
                    androidx.compose.runtime.key(record.entry.id) {
                        OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val parts = reviewPlateParts(record.plate)
                                if (parts != null) ReviewPlateStrip(parts)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = record.entry.id in selected, onCheckedChange = { checked ->
                                        selectCards(if (checked) selected + record.entry.id else selected - record.entry.id)
                                    }, modifier = Modifier.heightIn(min = 48.dp)
                                        .testTag("record_select_${record.entry.id}").semantics {
                                            contentDescription = "انتخاب کارت ${page.index * 8 + index + 1} از ${filtered.size} برای عملیات گروهی"
                                        })
                                    OutlinedButton(onClick = { recordId = record.entry.id },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("record_${record.entry.id}")) {
                                        if (parts != null) Text("بازبینی پلاک")
                                        else Text("بازبینی — ${reviewCardPlateLabel(record.plate, record.result != null, record.result?.originalOcrText)}")
                                    }
                                }
                                ReviewStateLabel(record.entry.reviewStatus)
                                reviewPlateOriginLabel(record.entry.manualPlateText, record.result?.plateText,
                                    record.result?.normalizedOcrText, record.result?.originalOcrText, record.entry.reviewStatus)
                                    ?.let { ReviewSupportingText(it) }
                                reviewUnconfirmedReadingLabel(record.plate, record.result?.originalOcrText)?.let {
                                    ReviewSupportingText(it)
                                }
                                record.track?.let { track ->
                                    ReviewSupportingText("زمان عبور در منبع: " + isolateReviewTimeForRtl(sourceClockLabel(track.firstSeenTicks, track.timebaseNumerator, track.timebaseDenominator)) +
                                        " تا " + isolateReviewTimeForRtl(sourceClockLabel(track.lastSeenTicks, track.timebaseNumerator, track.timebaseDenominator)))
                                }
                                ReviewSupportingText(if (record.sourceKind == "VIDEO_FILE") "منبع: ویدئو" else "منبع: ثبت دوربین/نامعلوم")
                                ReviewSupportingText("تخلف: ${record.violation ?: "ثبت نشده"}")
                                ReviewSupportingText("نشانی: ${record.address ?: "ثبت نشده"}")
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
                ReviewPanel("ثبت دستی برای ${selected.size} کارت انتخاب‌شده", Modifier.testTag("review_bulk_panel")) {
                    Text("فیلدهای علامت‌نخورده بدون تغییر می‌مانند. تغییر اطلاعات نیاز به تأیید مجدد دارد.")
                    ReviewToggleRow("تغییر تخلف", changeViolation, "change_violation") {
                        changeViolation = it; confirmedChange = null
                    }
                    if (changeViolation) ChoiceButtons("تخلف", overrideViolation,
                        data.violations.filter { it.isActive }.map { it.id to it.label }) { overrideViolation = it; confirmedChange = null }
                    ReviewToggleRow("تغییر نشانی", changeAddress, "change_address") {
                        changeAddress = it; confirmedChange = null
                    }
                    if (changeAddress) {
                        OutlinedTextField(customAddress, { customAddress = it; confirmedChange = null },
                            label = { Text("نشانی دستی (خالی یعنی پاک‌کردن)") }, modifier = Modifier.fillMaxWidth().testTag("address_manual"))
                    }
                    ReviewToggleRow("تغییر فیلدهای علامت‌خورده برای همین ${selected.size} مورد را تأیید می‌کنم",
                        confirmReplace, "confirm_changes", enabled = visibleSelection && (changeViolation || changeAddress) &&
                            chosen.none { it.entry.reviewStatus == "rejected" }) {
                        confirmedChange = if (it) currentChange.copy(ids = currentChange.ids.toSet()) else null
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = visibleSelection && confirmReplace && (changeViolation || changeAddress) &&
                            chosen.none { it.entry.reviewStatus == "rejected" },
                        onClick = {
                            if (confirmedChange?.authorizes(currentChange) != true) return@Button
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
                }
                ReviewPanel("افزودن گزینه توسط کاربر") {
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
        }
        Text("", modifier = Modifier.padding(bottom = 16.dp))
    }
}

/** Physical plate order stays left-to-right even in the Persian interface.
 * Use separate text runs so a Persian letter cannot reorder adjacent ASCII digits. */
@Composable
private fun ReviewPlateStrip(parts: ReviewPlateParts) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = MaterialTheme.typography.titleLarge
            Text(parts.prefix, Modifier.testTag("plate_prefix"), style = style)
            Text(parts.letter.toString(), Modifier.testTag("plate_letter"), style = style)
            Text(parts.serial, Modifier.testTag("plate_serial"), style = style)
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ایران", style = MaterialTheme.typography.labelSmall)
                    Text(parts.region, Modifier.testTag("plate_region"), style = style)
                }
            }
        }
    }
}

/** Static glass-like surface using semantic colors; no blur or image effects. */
@Composable
internal fun ReviewPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun ReviewSupportingText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ReviewNotice(text: String, warning: Boolean = false, announce: Boolean = warning) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (warning) colors.errorContainer else colors.surfaceVariant,
        contentColor = if (warning) colors.onErrorContainer else colors.onSurfaceVariant,
    ) {
        Text(text, Modifier.padding(12.dp).then(
            if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
        ), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ReviewStateLabel(status: String?, prefix: String = "") {
    val colors = MaterialTheme.colorScheme
    val symbol = when (status) {
        "human_confirmed" -> "✓"
        "rejected" -> "×"
        else -> "○"
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when (status) {
            "human_confirmed" -> colors.primaryContainer
            "rejected" -> colors.errorContainer
            else -> colors.surfaceVariant
        },
        contentColor = when (status) {
            "human_confirmed" -> colors.onPrimaryContainer
            "rejected" -> colors.onErrorContainer
            else -> colors.onSurfaceVariant
        },
    ) {
        Text("$symbol $prefix${statusLabel(status)}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge)
    }
}

/** One accessible toggle target; tapping the label also changes the checkbox. */
@Composable
private fun ReviewToggleRow(label: String, checked: Boolean, tag: String, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
        .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(label, modifier = Modifier.weight(1f).padding(start = 8.dp))
    }
}

@Composable
private fun ChoiceButtons(label: String, selected: String?, options: List<Pair<String, String>>, change: (String?) -> Unit) {
    Text(label)
    OutlinedButton(onClick = { change(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .semantics { this.selected = selected == null }) {
        Text("${if (selected == null) "✓ " else ""}پیش‌فرض / بدون انتخاب")
    }
    options.forEach { (id, name) ->
        OutlinedButton(onClick = { change(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { this.selected = selected == id }) {
            Text("${if (selected == id) "✓ " else ""}$name")
        }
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
internal fun EvidencePreview(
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
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .heightIn(max = if (thumbnail) 110.dp else if (offerContrast) 200.dp else 320.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            colorFilter = colorFilter,
        )
        if (offerContrast) OutlinedButton(onClick = { contrast = !contrast },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (contrast) "نمایش برش اصلی" else "نمایش برش با کنتراست بیشتر")
        }
        // An explicit accessible control instead of relying on a hidden gesture; no second decode.
        if (!thumbnail) OutlinedButton(onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("نمایش بزرگ‌تر "+description)
        }
        if (expanded) Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(20.dp)) {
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
                    OutlinedButton(onClick = { expanded = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("بستن نمای بزرگ‌تر") }
                }
            }
        }
    }
    if (failed) ReviewNotice("تصویر شواهد در دسترس نیست.", warning = !thumbnail)
    else if (image == null) ReviewSupportingText("در حال بارگذاری تصویر…")
}

@Composable
private fun ArchivedObservation(row: PlateObservationEntity) = androidx.compose.runtime.key(row.id) {
    val context = LocalContext.current.applicationContext
    var images by remember { mutableStateOf<Pair<String, String>?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(row) {
        try {
            images = withContext(Dispatchers.IO) {
                com.example.iranplatereader.app.media.EvidenceStore(context)
                    .archivedPair(row.id, row.trackId, row.timestampTicks)
                    ?.let { it.first.value.toString() to it.second.value.toString() }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            images = null
        } finally {
            loading = false
        }
    }
    val pair = images
    when {
        loading -> Text("در حال خواندن تصاویر…")
        pair == null -> Text("برای این لحظه تصویر بایگانی‌شده در دسترس نیست.")
        else -> {
            EvidencePreview(pair.first, "فریم این لحظه")
            EvidencePreview(pair.second, "برش پلاک این لحظه", offerContrast = true)
        }
    }
}
