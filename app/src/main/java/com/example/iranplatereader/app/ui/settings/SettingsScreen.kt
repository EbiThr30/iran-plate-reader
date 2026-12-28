package com.example.iranplatereader.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.theme.ThemeMode
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard

/**
 * Settings screen: theme mode and schedule times.
 *
 * Data is passed via [ThemeSettings] and a save callback; the screen has no direct repository access.
 */
@Composable
internal fun SettingsScreen(
    settings: ThemeSettings,
    saving: Boolean,
    onSave: (ThemeSettings) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "تنظیمات",
) {
    var mode by rememberSaveable { mutableStateOf(settings.mode.name) }
    val darkStartMinutes = settings.darkStart ?: 0
    val lightStartMinutes = settings.lightStart ?: 0
    var hour by rememberSaveable { mutableIntStateOf(darkStartMinutes / 60) }
    var minute by rememberSaveable { mutableIntStateOf(darkStartMinutes % 60) }
    var lightHour by rememberSaveable { mutableIntStateOf(lightStartMinutes / 60) }
    var lightMinute by rememberSaveable { mutableIntStateOf(lightStartMinutes % 60) }

    val modeOptions = listOf(
        "SYSTEM" to "سیستم",
        "LIGHT" to "روشن",
        "DARK" to "تیره",
        "SCHEDULED" to "بر اساس ساعت",
    )

    UiPageScaffold(title = title, modifier = modifier) {
        UiSectionCard(title = "پوسته") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modeOptions.forEachIndexed { index, (modeValue, label) ->
                        SegmentedButton(
                            selected = mode == modeValue,
                            onClick = { mode = modeValue },
                            shape = SegmentedButtonDefaults.itemShape(index, modeOptions.lastIndex),
                        ) { Text(label) }
                    }
                }
                if (mode == "SCHEDULED") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeField(
                            label = "شروع حالت تیره",
                            hour = hour,
                            minute = minute,
                            onChange = { h, m -> hour = h; minute = m },
                        )
                        TimeField(
                            label = "شروع حالت روشن",
                            hour = lightHour,
                            minute = lightMinute,
                            onChange = { h, m -> lightHour = h; lightMinute = m },
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                onSave(
                    ThemeSettings(
                        mode = ThemeMode.valueOf(mode),
                        darkStart = hour * 60 + minute,
                        lightStart = lightHour * 60 + lightMinute,
                    ),
                )
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (saving) "در حال ذخیره…" else "ذخیره تنظیمات")
        }

        OutlinedButton(
            onClick = {
                onSave(ThemeSettings(mode = ThemeMode.SYSTEM))
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("بازنشانی به پیش‌فرض")
        }
    }
}

@Composable
private fun TimeField(
    label: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hourText by rememberSaveable { mutableStateOf(hour.toString().padStart(2, '0')) }
    var minuteText by rememberSaveable { mutableStateOf(minute.toString().padStart(2, '0')) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = hourText,
                onValueChange = { v ->
                    val filtered = v.filter { it.isDigit() }.take(2)
                    hourText = filtered
                    val h = filtered.toIntOrNull() ?: 0
                    if (h in 0..23) onChange(h, minuteText.toIntOrNull() ?: 0)
                },
                label = { Text("ساعت") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = minuteText,
                onValueChange = { v ->
                    val filtered = v.filter { it.isDigit() }.take(2)
                    minuteText = filtered
                    val m = filtered.toIntOrNull() ?: 0
                    if (m in 0..59) onChange(hourText.toIntOrNull() ?: 0, m)
                },
                label = { Text("دقیقه") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
