package com.example.iranplatereader.app.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Solid, wrapping status surface. No bitmap capture, blur or reliance on color alone. */
internal enum class OperationalStatusTone { NEUTRAL, ATTENTION, ERROR }

@Composable
internal fun OperationalStatusPanel(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    tone: OperationalStatusTone = OperationalStatusTone.NEUTRAL,
    announceChanges: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = when (tone) {
        OperationalStatusTone.NEUTRAL -> colors.primary
        OperationalStatusTone.ATTENTION -> colors.tertiary
        OperationalStatusTone.ERROR -> colors.error
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp).then(
                if (announceChanges) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                else Modifier,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
