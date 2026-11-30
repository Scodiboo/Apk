package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AirGestureType
import com.example.model.SystemTouchAction
import com.example.ui.MainUiState
import com.example.ui.components.CameraCalibrationPreviewCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.MintReady
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ControlDashboardScreen(
    uiState: MainUiState,
    onRequestCameraPermission: () -> Unit,
    onOpenAccessibilityDisclosure: () -> Unit,
    onStartAirControl: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAirControl: () -> Unit,
    onToggleLivePreview: () -> Unit,
    onNavigateToPlayground: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Spatial Engine Card
        item {
            HeroAirControlCard(
                uiState = uiState,
                onStartAirControl = {
                    when {
                        !uiState.hasCameraPermission -> onRequestCameraPermission()
                        !uiState.isAccessibilityEnabled -> onOpenAccessibilityDisclosure()
                        else -> onStartAirControl()
                    }
                },
                onTogglePause = onTogglePause,
                onStopAirControl = onStopAirControl,
                onToggleLivePreview = onToggleLivePreview
            )
        }

        // 2. Live Camera Preview (when active & toggled on)
        item {
            AnimatedVisibility(
                visible = uiState.engine.isTrackingActive && uiState.showLiveCameraPreview,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                CameraCalibrationPreviewCard(engineState = uiState.engine)
            }
        }

        // 3. Camera Error Banner (if any)
        if (uiState.engine.cameraError != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Camera notice: ${uiState.engine.cameraError}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // 4. Readiness Checklist (Camera + Accessibility)
        item {
            ReadinessChecklistCard(
                hasCamera = uiState.hasCameraPermission,
                hasAccessibility = uiState.isAccessibilityEnabled,
                onGrantCamera = onRequestCameraPermission,
                onEnableAccessibility = onOpenAccessibilityDisclosure
            )
        }

        // 5. Gesture Quick Reference Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Air Gestures",
                        style = MaterialTheme.typography.titleLarge
                    )
                    FilledTonalButton(
                        onClick = onNavigateToPlayground,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_playground_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Test & Remap", style = MaterialTheme.typography.labelLarge)
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(AirGestureType.entries) { gesture ->
                        val mapped = uiState.settings.actionFor(gesture)
                        GestureCheatChip(
                            gesture = gesture,
                            mappedAction = mapped
                        )
                    }
                }
            }
        }

        // 6. Recent Telemetry & Executed Actions Log
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gesture Telemetry Feed",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${uiState.engine.recentEvents.size} RECENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (uiState.engine.recentEvents.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Wave in front of the front camera or use the Test tab to see live dispatched touch & navigation actions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        uiState.engine.recentEvents.take(5).forEach { event ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = iconForAction(event.action),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = event.action.displayName,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = event.gesture?.displayName ?: "Manual Test Trigger",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = formatter.format(Date(event.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAirControlCard(
    uiState: MainUiState,
    onStartAirControl: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAirControl: () -> Unit,
    onToggleLivePreview: () -> Unit
) {
    val active = uiState.engine.isTrackingActive
    val paused = uiState.engine.isPaused

    val statusText = when {
        active && !paused && uiState.engine.handDetected -> "HAND LOCKED · TRACKING"
        active && !paused -> "ACTIVE · SCANNING AIR"
        active && paused -> "PAUSED · CAMERA IDLE"
        uiState.isFullyReady -> "READY FOR HANDS-FREE"
        else -> "SETUP REQUIRED"
    }

    val statusColor = when {
        active && !paused && uiState.engine.handDetected -> MintReady
        active && !paused -> CyanPulse
        active && paused -> AmberWarn
        uiState.isFullyReady -> MintReady
        else -> AmberWarn
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_air_control_card"),
        shape = RoundedCornerShape(26.dp),
        tonalElevation = 6.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_air_gesture_hero),
                contentDescription = "AirTouch spatial gesture illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC070B14),
                                Color(0xE60B1222),
                                Color(0xF5070B14)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x990F172A))
                            .border(1.dp, statusColor.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF1F5F9)
                        )
                    }

                    if (active && !paused) {
                        Text(
                            text = "${uiState.engine.fps} FPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (active) "Air Engine Running" else "Control Your Phone on Air",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = if (active) {
                            "Switch to any app — your floating air pointer and wave gestures stay active across the entire screen."
                        } else {
                            "Scroll feeds, tap buttons, and trigger Back, Home, or Recent Apps without touching your screen."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1)
                    )
                }

                // Live coordinate pills when active
                if (active && !paused) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniBadge(
                            label = "POINTER",
                            value = "${(uiState.engine.cursorX * 100).toInt()}%, ${(uiState.engine.cursorY * 100).toInt()}%",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniBadge(
                            label = "LAST ACTION",
                            value = uiState.engine.lastAction?.shortBadge ?: "WAITING",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Action buttons
                if (!active) {
                    Button(
                        onClick = onStartAirControl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("start_air_control_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPulse,
                            contentColor = Color(0xFF070B14)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val btnText = when {
                            !uiState.hasCameraPermission -> "Grant Camera Access"
                            !uiState.isAccessibilityEnabled -> "Enable Touch Engine"
                            else -> "Start Air Control"
                        }
                        Text(
                            text = btnText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("pause_resume_air_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (paused) MintReady else Color(0xFF1E293B),
                                contentColor = if (paused) Color(0xFF070B14) else Color.White
                            )
                        ) {
                            Icon(
                                imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (paused) "Resume" else "Pause")
                        }

                        OutlinedButton(
                            onClick = onToggleLivePreview,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("toggle_camera_preview_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPulse)
                        ) {
                            Icon(
                                imageVector = if (uiState.showLiveCameraPreview) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                                contentDescription = "Toggle live camera monitor",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.showLiveCameraPreview) "Hide Cam" else "Cam View")
                        }

                        FilledTonalButton(
                            onClick = onStopAirControl,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("stop_air_control_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0x44FB7185),
                                contentColor = CoralAlert
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop Air Control",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x800F172A))
            .border(1.dp, Color(0x3322D3EE), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF94A3B8)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFF1F5F9)
        )
    }
}

@Composable
private fun ReadinessChecklistCard(
    hasCamera: Boolean,
    hasAccessibility: Boolean,
    onGrantCamera: () -> Unit,
    onEnableAccessibility: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "System Readiness",
                style = MaterialTheme.typography.titleMedium
            )

            ReadinessRow(
                icon = Icons.Rounded.CameraAlt,
                title = "Front Camera Vision",
                subtitle = if (hasCamera) "Granted — processes hand motion locally" else "Required to track air waves & pointer",
                isReady = hasCamera,
                actionLabel = "Allow",
                testTag = "grant_camera_button",
                onAction = onGrantCamera
            )

            ReadinessRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Touch Engine",
                subtitle = if (hasAccessibility) "Connected — can scroll, tap, back, home & recents" else "Required to dispatch touch & system gestures",
                isReady = hasAccessibility,
                actionLabel = "Enable",
                testTag = "enable_accessibility_button",
                onAction = onEnableAccessibility
            )
        }
    }
}

@Composable
private fun ReadinessRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isReady) MintReady.copy(alpha = 0.16f)
                        else AmberWarn.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Rounded.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isReady) MintReady else AmberWarn,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isReady) {
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun GestureCheatChip(
    gesture: AirGestureType,
    mappedAction: SystemTouchAction
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .width(154.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = iconForGesture(gesture),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = mappedAction.shortBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = gesture.displayName,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = mappedAction.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun iconForGesture(gesture: AirGestureType): ImageVector = when (gesture) {
    AirGestureType.WAVE_UP -> Icons.Rounded.ArrowUpward
    AirGestureType.WAVE_DOWN -> Icons.Rounded.ArrowDownward
    AirGestureType.WAVE_LEFT -> Icons.Rounded.ArrowBack
    AirGestureType.WAVE_RIGHT -> Icons.Rounded.ArrowForward
    AirGestureType.DWELL_HOLD -> Icons.Rounded.TouchApp
    AirGestureType.AIR_PUSH -> Icons.Rounded.FrontHand
    AirGestureType.DOUBLE_WAVE -> Icons.Rounded.Home
}

fun iconForAction(action: SystemTouchAction): ImageVector = when (action) {
    SystemTouchAction.SCROLL_DOWN -> Icons.Rounded.ArrowDownward
    SystemTouchAction.SCROLL_UP -> Icons.Rounded.ArrowUpward
    SystemTouchAction.SCROLL_LEFT -> Icons.Rounded.ArrowBack
    SystemTouchAction.SCROLL_RIGHT -> Icons.Rounded.ArrowForward
    SystemTouchAction.TAP_AT_CURSOR -> Icons.Rounded.TouchApp
    SystemTouchAction.GLOBAL_BACK -> Icons.Rounded.ArrowBack
    SystemTouchAction.GLOBAL_HOME -> Icons.Rounded.Home
    SystemTouchAction.GLOBAL_RECENTS -> Icons.Rounded.ViewCarousel
    SystemTouchAction.DISABLED -> Icons.Rounded.FrontHand
}
