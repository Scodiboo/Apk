package com.example.ui.components

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.AirControlEngine
import com.example.engine.AirEngineState
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.MintReady

@Composable
fun CameraCalibrationPreviewCard(
    engineState: AirEngineState,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose {
            AirControlEngine.attachPreviewSurfaceProvider(null)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("camera_preview_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = "Front camera tracking preview",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Live Vision Monitor",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Text(
                    text = if (engineState.handDetected) "LOCKED · ${engineState.fps} FPS" else "SCANNING · ${engineState.fps} FPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (engineState.handDetected) MintReady else MaterialTheme.colorScheme.primary
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF050810))
                    .border(
                        width = 1.dp,
                        color = if (engineState.handDetected) MintReady.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                AndroidView(
                    factory = { context ->
                        PreviewView(context).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            AirControlEngine.attachPreviewSurfaceProvider(surfaceProvider)
                        }
                    },
                    update = { previewView ->
                        AirControlEngine.attachPreviewSurfaceProvider(previewView.surfaceProvider)
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Spatial tracking crosshair + dwell arc overlay inside preview
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Subtle alignment grid lines
                    val gridColor = Color.White.copy(alpha = 0.08f)
                    drawLine(gridColor, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())

                    val cx = engineState.cursorX * w
                    val cy = engineState.cursorY * h
                    val pointerColor = if (engineState.handDetected) CyanPulse else Color(0xFF94A3B8)

                    drawCircle(
                        color = pointerColor.copy(alpha = 0.25f),
                        radius = 22.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = pointerColor,
                        radius = 13.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    if (engineState.dwellProgress > 0.02f) {
                        val arcR = 18.dp.toPx()
                        drawArc(
                            color = MintReady,
                            startAngle = -90f,
                            sweepAngle = engineState.dwellProgress * 360f,
                            useCenter = false,
                            topLeft = Offset(cx - arcR, cy - arcR),
                            size = Size(arcR * 2f, arcR * 2f),
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Bottom HUD strip inside preview
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0x99070B14))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (engineState.handDetected) MintReady else Color(0xFF94A3B8))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (engineState.handDetected) {
                                "X ${(engineState.cursorX * 100).toInt()}%  Y ${(engineState.cursorY * 100).toInt()}%"
                            } else {
                                "Hold open hand ~30cm from lens"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }

                    engineState.lastAction?.let { action ->
                        Text(
                            text = action.shortBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse
                        )
                    }
                }
            }
        }
    }
}
