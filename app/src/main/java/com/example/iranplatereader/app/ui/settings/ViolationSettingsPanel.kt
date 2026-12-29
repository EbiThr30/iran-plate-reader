package com.example.iranplatereader.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ViolationTypeEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Local catalog only: changing a type never assigns it to a record. */
@Composable
internal fun ViolationSettingsPanel() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<ViolationTypeEntity>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    suspend fun refresh(action: suspend (RoomBatchRepository) -> Unit = {}) {
        busy = true
        error = false
        try {
            entries = withContext(Dispatchers.IO) {
                val database = PlateReaderDatabase.create(context)
                try {
                    action(RoomBatchRepository(database))
                    database.violationTypeDao().getAll()
                } finally { database.close() }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = true }
        finally { busy = false }
    }
    LaunchedEffect(Unit) { refresh() }
    fun perform(action: suspend (RoomBatchRepository) -> Unit) {
        if (busy) return
        busy = true
        scope.launch { refresh(action) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("انواع تخلف دستی", style = MaterialTheme.typography.titleMedium)
        Text("افزودن و جایگزینی فقط فهرست را تغییر می‌دهد. گزارش‌های قبلی دست‌نخورده می‌مانند.")
        OutlinedTextField(title, { title = it }, label = { Text("عنوان جدید") }, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("violation_title"))
        OutlinedButton(enabled = !busy && title.isNotBlank(), modifier = Modifier.testTag("violation_add"), onClick = {
            val value = title
            perform { it.addViolation(value) }
        }) { Text("افزودن عنوان") }
        if (busy) Text("در حال خواندن یا ذخیره…")
        if (error) {
            Text("خواندن یا ذخیرهٔ فهرست انجام نشد.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(enabled = !busy, onClick = { perform {} }) { Text("تلاش دوباره") }
        }
        if (!busy && !error && entries.isEmpty()) Text("هنوز عنوانی ثبت نشده است.")
        entries.forEach { entry ->
            Text(entry.label + if (entry.isActive) " • فعال" else " • غیرفعال (سوابق حفظ شده)")
            if (entry.isActive) {
                OutlinedButton(enabled = !busy, onClick = { perform { it.deactivateViolation(entry.id) } }) { Text("غیرفعال کردن") }
                OutlinedButton(enabled = !busy && title.isNotBlank() && title.trim() != entry.label, onClick = {
                    val value = title
                    perform { it.replaceViolation(entry.id, value) }
                }) { Text("جایگزینی با عنوان جدید") }
            }
        }
    }
}
