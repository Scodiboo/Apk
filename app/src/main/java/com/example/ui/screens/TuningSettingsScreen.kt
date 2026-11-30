package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import kotlin.math.roundToInt

@Composable
fun TuningSettingsScreen(
    uiState: MainUiState,
    onSensitivityChange: (Float) -> Unit,
    onScrollStrengthChange: (Float) -> Unit,
    onCooldownChange: (Int) -> Unit,
    onDwellEnabledChange: (Boolean) -> Unit,
    onDwellDurationChange: (Int) -> Unit,
    onPushTapEnabledChange: (Boolean) -> Unit,
    onShowCursorChange: (Boolean) -> Unit,
    onCursorScaleChange: (Float) -> Unit,
    onShowHudPillChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Vision & Scroll Dynamics
        item {
            SettingsSectionCard(title = "Vision & Scroll Calibration") {
                SliderSettingRow(
                    title = "Air Motion Sensitivity",
                    valueText = String.format("%.1fx", settings.sensitivity),
                    value = settings.sensitivity,
                    range = 0.5f..2.0f,
                    onValueChange = onSensitivityChange,
                    testTag = "slider_sensitivity"
                )
                SliderSettingRow(
                    title = "Scroll Swipe Distance",
                    valueText = "${(settings.scrollStrength * 100).roundToInt()}%",
                    value = settings.scrollStrength,
                    range = 0.6f..1.6f,
                    onValueChange = onScrollStrengthChange,
                    testTag = "slider_scroll_strength"
                )
                SliderSettingRow(
                    title = "Wave Cooldown Delay",
                    valueText = "${settings.cooldownMs} ms",
                    value = settings.cooldownMs.toFloat(),
                    range = 350f..1000f,
                    onValueChange = { onCooldownChange(it.roundToInt()) },
                    testTag = "slider_cooldown"
                )
            }
        }

        // 2. Pressing & Tapping
        item {
            SettingsSectionCard(title = "Air Pressing & Selection") {
                ToggleSettingRow(
                    title = "Hover Dwell-to-Tap",
                    subtitle = "Hold your hand steady over any button to press it automatically",
                    checked = settings.dwellEnabled,
                    onCheckedChange = onDwellEnabledChange,
                    testTag = "switch_dwell_enabled"
                )
                if (settings.dwellEnabled) {
                    SliderSettingRow(
                        title = "Dwell Hold Duration",
                        valueText = String.format("%.1fs", settings.dwellDurationMs / 1000f),
                        value = settings.dwellDurationMs.toFloat(),
                        range = 500f..1800f,
                        onValueChange = { onDwellDurationChange(it.roundToInt()) },
                        testTag = "slider_dwell_duration"
                    )
                }
                ToggleSettingRow(
                    title = "Air Push Tap",
                    subtitle = "Press instantly by pushing open palm slightly toward the front lens",
                    checked = settings.pushTapEnabled,
                    onCheckedChange = onPushTapEnabledChange,
                    testTag = "switch_push_tap"
                )
            }
        }

        // 3. Overlay & Haptics
        item {
            SettingsSectionCard(title = "Floating Pointer & Feedback") {
                ToggleSettingRow(
                    title = "Show Floating Air Pointer",
                    subtitle = "Render live cyan crosshair and dwell progress ring across apps",
                    checked = settings.showFloatingCursor,
                    onCheckedChange = onShowCursorChange,
                    testTag = "switch_show_cursor"
                )
                if (settings.showFloatingCursor) {
                    SliderSettingRow(
                        title = "Pointer Size",
                        valueText = "${(settings.cursorSizeScale * 100).roundToInt()}%",
                        value = settings.cursorSizeScale,
                        range = 0.75f..1.5f,
                        onValueChange = onCursorScaleChange,
                        testTag = "slider_cursor_scale"
                    )
                }
                ToggleSettingRow(
                    title = "Top Status HUD Pill",
                    subtitle = "Display live hand lock indicator and executed action badge",
                    checked = settings.showHudPill,
                    onCheckedChange = onShowHudPillChange,
                    testTag = "switch_show_hud"
                )
                ToggleSettingRow(
                    title = "Haptic Confirmation",
                    subtitle = "Subtle vibration pulse whenever an air gesture executes",
                    checked = settings.hapticFeedback,
                    onCheckedChange = onHapticChange,
                    testTag = "switch_haptics"
                )
            }
        }

        // 4. Privacy & Reset
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "100% On-Device Privacy",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "AirTouch analyzes camera frames exclusively in memory on your device to track hand motion vectors. Frames are never saved or uploaded, and Accessibility window content retrieval is disabled.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reset_defaults_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset Tuning & Mappings to Defaults")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SliderSettingRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
