package com.fleetpulse.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Native Material 3 plain tooltip shown on long-press (or hover/focus where
 * available). Used only on unfamiliar info actions/terms; ordinary text stays
 * untouched and keeps its normal scrolling behaviour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FleetTooltip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberTooltipState(isPersistent = false)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        },
        state = state,
        modifier = modifier,
    ) {
        content()
    }
}

/**
 * A 48 dp info target with a long-press contextual tooltip and an explicit
 * content description for accessibility services.
 */
@Composable
fun HelpTooltipIcon(
    contentDescription: String,
    tooltip: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    FleetTooltip(text = tooltip, modifier = modifier) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "$contentDescription. $tooltip",
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
