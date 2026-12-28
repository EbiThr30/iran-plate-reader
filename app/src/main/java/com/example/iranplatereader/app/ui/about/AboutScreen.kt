package com.example.iranplatereader.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiDisabledState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * About screen: app version, license, feature flags.
 */
@Composable
internal fun AboutScreen(
    demoMode: Boolean = false,
    versionName: String = "1.0",
    versionCode: Int = 1,
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "درباره", modifier = modifier) {
        if (demoMode) {
            DemoBanner()
        }

        UiSectionCard(title = "نسخه") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("نسخه: $versionName ($versionCode)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "اپلیکیشن خواننده پلاک ایرانی — نسخه آفلاین",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        UiSectionCard(title = "قابلیت‌ها") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("• پردازش ویدیو و دوربین زنده به‌صورت آفلاین", style = MaterialTheme.typography.bodySmall)
                Text("• بازبینی و تأیید پلاک‌ها توسط کاربر", style = MaterialTheme.typography.bodySmall)
                Text("• صدور خروجی CSV / JSON / XLSX / ZIP", style = MaterialTheme.typography.bodySmall)
            }
        }

        UiSectionCard(title = "مجوز") {
            Text(
                "این نرم‌افزار تحت مجوزهای منبع باز منتشر شده است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
