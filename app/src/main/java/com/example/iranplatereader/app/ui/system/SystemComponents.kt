package com.example.iranplatereader.app.ui.system

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.mergeDescendants
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.R

@Composable
fun DemoBanner(modifier: Modifier = Modifier) {
    val title = stringResource(R.string.ui_system_demo_banner_title)
    val description = stringResource(R.string.ui_system_demo_banner_description)
    val accessibilityDescription = stringResource(
        R.string.ui_system_demo_banner_accessibility_description,
        title,
        description,
    )
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibilityDescription
        },
        color = colors.primary,
        contentColor = colors.onPrimary,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("ⓘ", style = MaterialTheme.typography.titleLarge)
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

enum class ConfidenceLevel(
    @StringRes internal val labelResource: Int,
    internal val symbol: String,
) {
    HIGH(R.string.ui_system_confidence_high, "✓"),
    MEDIUM(R.string.ui_system_confidence_medium, "◐"),
    LOW(R.string.ui_system_confidence_low, "!"),
}

@Composable
fun ConfidenceIndicator(
    level: ConfidenceLevel,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(level.labelResource)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = label
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(level.symbol, color = MaterialTheme.colorScheme.primary)
        Text(label, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun PlateChip(
    segments: List<String>,
    modifier: Modifier = Modifier,
) {
    val isolatedPlate = "\u2066${segments.joinToString(separator = " ")}\u2069"
    val accessibilityDescription = stringResource(
        R.string.ui_system_plate_chip_accessibility_description,
        isolatedPlate,
    )
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibilityDescription
        },
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.primary),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Ltr,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                segments.forEach { segment ->
                    Text(
                        text = segment,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
