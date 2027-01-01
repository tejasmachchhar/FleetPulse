package com.fleetpulse.app.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.R
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.theme.FleetRadius
import com.fleetpulse.app.ui.theme.FleetSpacing

data class OnboardingState(
    val page: Int = 0,
    val minimized: Boolean = false,
    val vehicleAdded: Boolean = false,
    val usageRecorded: Boolean = false,
)

private const val ONBOARDING_PAGES = 4

@Composable
fun OnboardingScreen(
    state: OnboardingState,
    onSetState: (OnboardingState) -> Unit,
    onAddVehicle: () -> Unit,
    onRecordUsage: () -> Unit,
    onLoadDemo: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    onMinimize: () -> Unit,
) {
    val page = state.page.coerceIn(0, ONBOARDING_PAGES - 1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = FleetSpacing.xl, vertical = FleetSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (page > 0) {
                TextButton(onClick = { onSetState(state.copy(page = page - 1)) }) {
                    Text(stringResource(R.string.onboarding_back))
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onSkip) { Text(stringResource(R.string.onboarding_skip)) }
        }

        Text(
            stringResource(R.string.onboarding_step, page + 1, ONBOARDING_PAGES),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = FleetSpacing.lg, bottom = FleetSpacing.md),
        ) {
            when (page) {
                0 -> WelcomePage()
                1 -> AddVehiclePage(vehicleAdded = state.vehicleAdded)
                2 -> UsagePage()
                else -> ReadyPage()
            }
            // Secondary actions live inside the scroll area so the primary
            // button never covers page content on short or large-font screens.
            when (page) {
                0 -> {
                    Spacer(Modifier.height(FleetSpacing.sm))
                    TextButton(
                        onClick = onLoadDemo,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.onboarding_explore_sample))
                    }
                    Text(
                        stringResource(R.string.onboarding_explore_sample_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                1 -> if (state.vehicleAdded) {
                    TextButton(onClick = { onMinimize(); onAddVehicle() }) {
                        Text(stringResource(R.string.onboarding_add_another))
                    }
                } else {
                    TextButton(onClick = { onSetState(state.copy(page = 2)) }) {
                        Text(stringResource(R.string.onboarding_add_skip))
                    }
                }
            }
        }

        // A single primary action per step, pinned to the bottom.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = FleetSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FleetSpacing.xs),
        ) {
            Button(
                onClick = {
                    when (page) {
                        0 -> onSetState(state.copy(page = 1))
                        1 -> if (state.vehicleAdded) {
                            onSetState(state.copy(page = 2))
                        } else {
                            onMinimize()
                            onAddVehicle()
                        }
                        2 -> {
                            // Move to the final page so the companion does not
                            // loop back to "Log my first entry".
                            onSetState(state.copy(page = 3, minimized = true))
                            onRecordUsage()
                        }
                        else -> onFinish()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(FleetRadius.input),
            ) {
                Text(
                    when (page) {
                        0 -> stringResource(R.string.onboarding_get_started)
                        1 -> stringResource(
                            if (state.vehicleAdded) R.string.onboarding_add_continue
                            else R.string.onboarding_add_action,
                        )
                        2 -> stringResource(R.string.onboarding_log_action)
                        else -> stringResource(R.string.onboarding_done_action)
                    },
                )
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    OnboardingHero(
        icon = Icons.Default.Bolt,
        title = stringResource(R.string.onboarding_welcome_title),
        body = stringResource(R.string.onboarding_welcome_body),
    )
    Spacer(Modifier.height(FleetSpacing.lg))
    Bullet(stringResource(R.string.onboarding_welcome_bullet_1))
    Bullet(stringResource(R.string.onboarding_welcome_bullet_2))
    Bullet(stringResource(R.string.onboarding_welcome_bullet_3))
}

@Composable
private fun AddVehiclePage(vehicleAdded: Boolean) {
    OnboardingHero(
        icon = Icons.AutoMirrored.Filled.DirectionsBike,
        title = stringResource(R.string.onboarding_add_title),
        body = if (vehicleAdded) {
            stringResource(R.string.onboarding_add_done)
        } else {
            stringResource(R.string.onboarding_add_body)
        },
    )
    Spacer(Modifier.height(FleetSpacing.lg))
    Bullet(stringResource(R.string.onboarding_add_bullet_1))
    Bullet(stringResource(R.string.onboarding_add_bullet_2))
    Bullet(stringResource(R.string.onboarding_add_bullet_3))
}

@Composable
private fun UsagePage() {
    OnboardingHero(
        icon = Icons.Default.Speed,
        title = stringResource(R.string.onboarding_log_title),
        body = stringResource(R.string.onboarding_log_body),
    )
    Spacer(Modifier.height(FleetSpacing.lg))
    Bullet(stringResource(R.string.onboarding_log_bullet_1))
    Bullet(stringResource(R.string.onboarding_log_bullet_2))
    Bullet(stringResource(R.string.onboarding_log_bullet_3))
}

@Composable
private fun ReadyPage() {
    OnboardingHero(
        icon = Icons.Default.Bolt,
        title = stringResource(R.string.onboarding_done_title),
        body = stringResource(R.string.onboarding_done_body),
    )
    Spacer(Modifier.height(FleetSpacing.lg))
    SectionCard(title = stringResource(R.string.onboarding_tips_title)) {
        Bullet(stringResource(R.string.onboarding_tip_1))
        Bullet(stringResource(R.string.onboarding_tip_2))
        Bullet(stringResource(R.string.onboarding_tip_3))
        Bullet(stringResource(R.string.onboarding_tip_4))
    }
}

@Composable
private fun OnboardingHero(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(38.dp),
        )
    }
    Spacer(Modifier.height(FleetSpacing.md))
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(FleetSpacing.sm))
    Text(
        body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Bullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FleetSpacing.xs),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun OnboardingFloatingCompanion(
    state: OnboardingState,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
    hint: String,
) {
    val density = LocalDensity.current
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var containerWidthPx by remember { mutableStateOf(0) }
    var cardWidthPx by remember { mutableStateOf(0) }

    AnimatedVisibility(
        visible = true,
        enter = androidx.compose.animation.fadeIn(tween(220)) +
            androidx.compose.animation.slideInVertically(tween(220), initialOffsetY = { 80 }) +
            androidx.compose.animation.expandVertically(tween(220)),
        exit = androidx.compose.animation.fadeOut(tween(180)) +
            androidx.compose.animation.slideOutVertically(tween(180), targetOffsetY = { 80 }) +
            androidx.compose.animation.shrinkVertically(tween(180)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Keep the floating setup chip above the 80dp bottom
                // navigation bar while still respecting the system bar inset.
                .padding(bottom = 98.dp, start = 20.dp, end = 20.dp, top = 16.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .onSizeChanged { containerWidthPx = it.width },
            contentAlignment = Alignment.BottomCenter,
        ) {
            val minDragY = with(density) { (-32).dp.toPx() }
            val maxDragY = with(density) { 48.dp.toPx() }
            Card(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .onSizeChanged { cardWidthPx = it.width }
                    .pointerInput(containerWidthPx, cardWidthPx) {
                        detectDragGestures { _, dragAmount ->
                            val current = dragOffset
                            val maxDragX = ((containerWidthPx - cardWidthPx) / 2f).coerceAtLeast(0f)
                            dragOffset = Offset(
                                (current.x + dragAmount.x).coerceIn(-maxDragX, maxDragX),
                                (current.y + dragAmount.y).coerceIn(minDragY, maxDragY),
                            )
                        }
                    }
                    .offset { IntOffset(dragOffset.x.toInt(), dragOffset.y.toInt()) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(FleetRadius.card),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(FleetRadius.input),
                            )
                            .clickable(onClick = onRestore)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.DirectionsBike,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                stringResource(
                                    R.string.onboarding_companion,
                                    state.page.coerceIn(0, ONBOARDING_PAGES - 1) + 1,
                                    ONBOARDING_PAGES,
                                    hint,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.onboarding_dismiss_chip),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
