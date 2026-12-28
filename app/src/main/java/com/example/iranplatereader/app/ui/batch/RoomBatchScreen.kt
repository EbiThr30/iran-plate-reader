package com.example.iranplatereader.app.ui.batch

import androidx.compose.ui.graphics.asImageBitmap
import android.database.sqlite.SQLiteException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RoomBatchScreen(databaseOverride: PlateReaderDatabase? = null) {
    val context = LocalContext.current
    val database = remember(context.applicationContext, databaseOverride) {
        databaseOverride ?: PlateReaderDatabase.create(context.applicationContext)
    }
    val repository = remember(database) { RoomBatchRepository(database) }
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
    var plate by remember(recordId) { mutableStateOf("") }
    var defaultViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var defaultAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideViolation by remember(batchId) { mutableStateOf<String?>(null) }
    var overrideAddress by remember(batchId) { mutableStateOf<String?>(null) }
    var customAddress by remember(batchId) { mutableStateOf("") }
    var newViolation by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }

    fun runOperation(operation: suspend () -> Unit) {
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
                selected = selected.intersect(updated.records.map { it.entry.id }.toSet())
            } catch (failure: SQLiteException) {
                error = storageError(failure)
            } catch (failure: IOException) {
                error = storageError(failure)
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
        Text("گروه‌ها و بازبینی", style = MaterialTheme.typography.titleLarge)
        Text("تشخیص، تصاویر شواهد و خروجی واقعی به این صفحه متصل نیستند. تخلف و نشانی فقط با انتخاب کاربر ثبت می‌شوند.")
        if (busy) Text("در حال خواندن یا ذخیره…")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (error != null && !busy) {
            OutlinedButton(onClick = { runOperation {} }) { Text("تلاش دوباره") }
        }
        val data = snapshot
        if (data != null && !busy) {
            if (batchId == null) {
                if (data.batches.isEmpty()) Text("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                data.batches.forEach { batch ->
                    OutlinedButton(onClick = { snapshot = null; batchId = batch.id }, modifier = Modifier.fillMaxWidth().testTag("batch_${batch.id}")) {
                        Text(batch.name)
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
                Text("تخلف: ${record.violation ?: "انتخاب نشده"}")
                Text("نشانی: ${record.address ?: "انتخاب نشده"}")
                val frame = record.result?.frameImageId
                val crop = record.result?.cropImageId
                if (frame == null && crop == null) Text("تصویر شواهد در دسترس نیست.")
                frame?.let { EvidencePreview(it, "فریم ثبت‌شده") }
                crop?.let { EvidencePreview(it, "برش پلاک") }
                Text("پلاک دستی و تصمیم فقط برای این رکورد ذخیره می‌شوند.")
                OutlinedTextField(plate, { plate = it }, label = { Text("پلاک دستی") }, modifier = Modifier.fillMaxWidth().testTag("manual_plate"))
                Button(onClick = { runOperation { repository.savePlate(record.entry.id, plate) } }, enabled = plate.isNotBlank()) {
                    Text("ذخیره پلاک و نیازمند بازبینی")
                }
                if (record.result == null) Text("نتیجهٔ متصل وجود ندارد؛ پلاک را می‌توانید دستی ثبت کنید.")
                if (plate.trim() != record.plate.orEmpty()) Text("پیش از تصمیم، تغییر پلاک را ذخیره کنید.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { runOperation { repository.decide(record.entry.id, true) } },
                        enabled = plate.isNotBlank() && plate.trim() == record.plate.orEmpty(),
                    ) { Text("تأیید دستی") }
                    OutlinedButton(
                        onClick = { runOperation { repository.decide(record.entry.id, false) } },
                        enabled = plate.trim() == record.plate.orEmpty(),
                    ) { Text("رد") }
                }
            } else {
                val batch = data.batch
                if (data.records.isNotEmpty()) {
                    com.example.iranplatereader.app.ui.export.ExportScreen(batch.id, database, selected)
                }
                OutlinedButton(onClick = { snapshot = null; batchId = null; recordId = null }) { Text("بازگشت به گروه‌ها") }
                Text(batch.name, style = MaterialTheme.typography.titleMedium)
                val filtered = filterRecords(data.records, search, status, violationSearch, addressSearch)
                Text("کل: ${data.records.size} | نمایش: ${filtered.size} | انتخاب: ${selected.size}")
                Text("وضعیت رکوردها — نیازمند بازبینی: ${data.records.count { it.entry.reviewStatus == "needs_review" }} | تأیید دستی: ${data.records.count { it.entry.reviewStatus == "human_confirmed" }} | رد: ${data.records.count { it.entry.reviewStatus == "rejected" }}")
                Text("بدون تخلف: ${data.records.count { it.violation.isNullOrBlank() }} | بدون نشانی: ${data.records.count { it.address.isNullOrBlank() }}")
                OutlinedTextField(search, { search = it }, label = { Text("جستجوی پلاک") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(violationSearch, { violationSearch = it }, label = { Text("فیلتر تخلف") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(addressSearch, { addressSearch = it }, label = { Text("فیلتر نشانی") }, modifier = Modifier.fillMaxWidth())
                listOf(null, "needs_review", "human_confirmed", "rejected").forEach { value ->
                    OutlinedButton(onClick = { status = value }) { Text("${if (status == value) "✓ " else ""}${if (value == null) "همه وضعیت‌ها" else statusLabel(value)}") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selected = selected + filtered.map { it.entry.id } }) { Text("انتخاب نتایج نمایش‌داده‌شده") }
                    OutlinedButton(onClick = { selected = emptySet() }) { Text("پاک‌کردن انتخاب") }
                }
                if (data.records.isEmpty()) Text("این گروه رکوردی ندارد.")
                else if (filtered.isEmpty()) Text("رکوردی با این فیلتر پیدا نشد.")
                filtered.forEach { record ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(
                            checked = record.entry.id in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + record.entry.id else selected - record.entry.id
                            },
                        )
                        OutlinedButton(onClick = { recordId = record.entry.id }, modifier = Modifier.weight(1f).testTag("record_${record.entry.id}")) {
                            Text("${record.plate ?: "پلاک ثبت نشده"} — ${statusLabel(record.entry.reviewStatus)}")
                        }
                    }
                }
                Text("پیش‌فرض گروه (برای رکورد بدون تنظیم اختصاصی؛ در نبود آن مقدار قدیمی نتیجه نمایش داده می‌شود)")
                ChoiceButtons("تخلف", defaultViolation, data.violations.filter { it.isActive || it.id == defaultViolation }.map { it.id to (it.label + if (it.isActive) "" else " (غیرفعال)") }) { defaultViolation = it }
                ChoiceButtons("نشانی", defaultAddress, data.addresses.filter { it.isActive || it.id == defaultAddress }.map { it.id to (it.label + if (it.isActive) "" else " (غیرفعال)") }) { defaultAddress = it }
                Button(onClick = { runOperation { repository.setDefaults(batch.id, defaultViolation, defaultAddress) } }) { Text("ذخیره پیش‌فرض‌ها") }
                Text("تنظیم اختصاصی برای انتخاب‌ها هر دو مقدار تخلف و نشانی را جایگزین می‌کند؛ «پیش‌فرض» تنظیم اختصاصی را پاک می‌کند. با تغییر نشانی، مختصات اختصاصی پاک می‌شود.")
                ChoiceButtons("تخلف", overrideViolation, data.violations.filter { it.isActive }.map { it.id to it.label }) { overrideViolation = it }
                ChoiceButtons("نشانی", if (customAddress.isNotBlank()) "" else overrideAddress, data.addresses.filter { it.isActive }.map { it.id to it.label }) { overrideAddress = it; customAddress = "" }
                OutlinedTextField(customAddress, { customAddress = it; if (it.isNotBlank()) overrideAddress = null }, label = { Text("نشانی اختصاصی اختیاری") }, modifier = Modifier.fillMaxWidth())
                Button(
                    enabled = selected.isNotEmpty(),
                    onClick = { runOperation { repository.setOverrides(batch.id, selected, overrideViolation, overrideAddress, customAddress) } },
                ) { Text("اعمال به انتخاب‌ها") }
                Text("افزودن گزینه توسط کاربر")
                OutlinedTextField(newViolation, { newViolation = it }, label = { Text("عنوان تخلف") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = newViolation.isNotBlank(), onClick = { runOperation { repository.addViolation(newViolation) } }) { Text("افزودن تخلف") }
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
private fun EvidencePreview(id: String, description: String) = androidx.compose.runtime.key(id) {
    val context = LocalContext.current
    var image by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(id) {
        image = withContext(Dispatchers.IO) {
            try {
                val store = com.example.iranplatereader.app.media.EvidenceStore(context)
                val imageId = com.example.iranplatereader.core.export.EvidenceImageId(java.util.UUID.fromString(id))
                store.openImage(imageId)?.inputStream?.use { android.graphics.BitmapFactory.decodeStream(it) }
            } catch (_: IOException) { null } catch (_: IllegalArgumentException) { null }
        }
        failed = image == null
    }
    image?.let { androidx.compose.foundation.Image(it.asImageBitmap(), description, Modifier.fillMaxWidth()) }
    if (failed) Text("تصویر شواهد در دسترس نیست.")
}
