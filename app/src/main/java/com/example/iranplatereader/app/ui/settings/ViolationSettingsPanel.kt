package com.example.iranplatereader.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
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
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone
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
    ViolationCatalogContent(
        entries = entries, title = title, busy = busy, error = error,
        onTitleChange = { title = it },
        onAdd = { value -> perform { it.addViolation(value) } },
        onDeactivate = { id -> perform { it.deactivateViolation(id) } },
        onReplace = { id, value -> perform { it.replaceViolation(id, value) } },
        onRetry = { perform {} },
    )
}

/** Visual catalog only; persistence and the busy gate remain in the active host. */
@Composable
internal fun ViolationCatalogContent(
    entries: List<ViolationTypeEntity>,
    title: String,
    busy: Boolean,
    error: Boolean,
    onTitleChange: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDeactivate: (String) -> Unit,
    onReplace: (String, String) -> Unit,
    onRetry: () -> Unit,
) {
    val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CatalogSurface {
            Text("انواع تخلف دستی", style = MaterialTheme.typography.titleMedium)
            Text("افزودن و جایگزینی فقط فهرست را تغییر می‌دهد. گزارش‌های قبلی دست‌نخورده می‌مانند.",
                style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(title, onTitleChange, label = { Text("عنوان جدید") }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("violation_title"))
            Button(enabled = !busy && title.isNotBlank(), modifier = control.testTag("violation_add"),
                onClick = { onAdd(title) }) { Text("افزودن عنوان") }
        }
        if (busy) OperationalStatusPanel("در حال انجام عملیات", "در حال خواندن یا ذخیره…", announceChanges = true)
        if (error) {
            OperationalStatusPanel("خطای فهرست", "خواندن یا ذخیرهٔ فهرست انجام نشد.",
                tone = OperationalStatusTone.ERROR, announceChanges = true)
            OutlinedButton(enabled = !busy, modifier = control, onClick = onRetry) { Text("تلاش دوباره") }
        }
        if (!busy && !error && entries.isEmpty()) {
            OperationalStatusPanel("فهرست خالی", "هنوز عنوانی ثبت نشده است.")
        }
        entries.forEach { entry ->
            key(entry.id) {
                CatalogSurface {
                    Text(entry.label + if (entry.isActive) " • فعال" else " • غیرفعال (سوابق حفظ شده)",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (entry.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (entry.isActive) {
                        OutlinedButton(enabled = !busy && title.isNotBlank() && title.trim() != entry.label,
                            modifier = control.testTag("violation_replace_${entry.id}"),
                            onClick = { onReplace(entry.id, title) }) { Text("جایگزینی با عنوان جدید") }
                        OutlinedButton(enabled = !busy, modifier = control.testTag("violation_deactivate_${entry.id}"),
                            onClick = { onDeactivate(entry.id) }) { Text("غیرفعال کردن") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSurface(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = colors.surface, contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}
