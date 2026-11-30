package com.example.engine

import androidx.camera.core.Preview
import com.example.model.AirActionEvent
import com.example.model.AirGestureType
import com.example.model.AirSettings
import com.example.model.SystemTouchAction
import com.example.vision.VisionFrameResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class AirEngineState(
    val isTrackingActive: Boolean = false,
    val isPaused: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val handDetected: Boolean = false,
    val handConfidence: Float = 0f,
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val dwellProgress: Float = 0f,
    val lastGesture: AirGestureType? = null,
    val lastAction: SystemTouchAction? = null,
    val lastEventTimestampMs: Long = 0L,
    val tapPulseTimestampMs: Long = 0L,
    val fps: Int = 0,
    val cameraError: String? = null,
    val recentEvents: List<AirActionEvent> = emptyList()
)

data class AirDispatchCommand(
    val action: SystemTouchAction,
    val cursorX: Float,
    val cursorY: Float,
    val scrollStrength: Float,
    val hapticFeedback: Boolean,
    val gesture: AirGestureType? = null
)

object AirControlEngine {

    private val eventIdCounter = AtomicLong(1L)

    private val _state = MutableStateFlow(AirEngineState())
    val state: StateFlow<AirEngineState> = _state.asStateFlow()

    private val _settings = MutableStateFlow(AirSettings())
    val settings: StateFlow<AirSettings> = _settings.asStateFlow()

    private val _commands = MutableSharedFlow<AirDispatchCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<AirDispatchCommand> = _commands.asSharedFlow()

    private val _previewSurfaceProvider = MutableStateFlow<Preview.SurfaceProvider?>(null)
    val previewSurfaceProvider: StateFlow<Preview.SurfaceProvider?> = _previewSurfaceProvider.asStateFlow()

    private var frameCounter = 0
    private var fpsWindowStartMs = 0L

    fun updateSettings(newSettings: AirSettings) {
        _settings.value = newSettings
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _state.update { it.copy(isAccessibilityConnected = connected) }
    }

    fun setTrackingActive(active: Boolean, paused: Boolean = false) {
        _state.update {
            it.copy(
                isTrackingActive = active,
                isPaused = paused,
                handDetected = if (!active || paused) false else it.handDetected,
                dwellProgress = if (!active || paused) 0f else it.dwellProgress,
                cameraError = if (active) null else it.cameraError
            )
        }
    }

    fun setPaused(paused: Boolean) {
        _state.update {
            it.copy(
                isPaused = paused,
                handDetected = if (paused) false else it.handDetected,
                dwellProgress = if (paused) 0f else it.dwellProgress
            )
        }
    }

    fun setCameraError(message: String?) {
        _state.update { it.copy(cameraError = message) }
    }

    fun attachPreviewSurfaceProvider(provider: Preview.SurfaceProvider?) {
        _previewSurfaceProvider.value = provider
    }

    fun onVisionFrame(result: VisionFrameResult) {
        val now = System.currentTimeMillis()
        if (fpsWindowStartMs == 0L) fpsWindowStartMs = now
        frameCounter++
        var computedFps = _state.value.fps
        if (now - fpsWindowStartMs >= 1000L) {
            computedFps = ((frameCounter * 1000L) / (now - fpsWindowStartMs).coerceAtLeast(1L)).toInt()
            frameCounter = 0
            fpsWindowStartMs = now
        }

        val currentSettings = _settings.value
        val gesture = result.detectedGesture
        var executedAction: SystemTouchAction? = null

        if (gesture != null && !_state.value.isPaused) {
            val mappedAction = currentSettings.actionFor(gesture)
            if (mappedAction != SystemTouchAction.DISABLED) {
                executedAction = mappedAction
                _commands.tryEmit(
                    AirDispatchCommand(
                        action = mappedAction,
                        cursorX = result.cursorX,
                        cursorY = result.cursorY,
                        scrollStrength = currentSettings.scrollStrength,
                        hapticFeedback = currentSettings.hapticFeedback,
                        gesture = gesture
                    )
                )
            }
        }

        _state.update { current ->
            val updatedEvents = if (executedAction != null) {
                val event = AirActionEvent(
                    id = eventIdCounter.getAndIncrement(),
                    gesture = gesture,
                    action = executedAction,
                    timestampMs = now,
                    isManualTest = false
                )
                (listOf(event) + current.recentEvents).take(12)
            } else {
                current.recentEvents
            }

            current.copy(
                handDetected = result.handDetected,
                handConfidence = result.confidence,
                cursorX = result.cursorX,
                cursorY = result.cursorY,
                dwellProgress = result.dwellProgress,
                fps = computedFps,
                lastGesture = gesture ?: current.lastGesture,
                lastAction = executedAction ?: current.lastAction,
                lastEventTimestampMs = if (executedAction != null) now else current.lastEventTimestampMs,
                tapPulseTimestampMs = if (executedAction == SystemTouchAction.TAP_AT_CURSOR) now else current.tapPulseTimestampMs,
                recentEvents = updatedEvents
            )
        }
    }

    fun dispatchManualAction(action: SystemTouchAction) {
        if (action == SystemTouchAction.DISABLED) return
        val now = System.currentTimeMillis()
        val currentSettings = _settings.value
        val currentState = _state.value

        _commands.tryEmit(
            AirDispatchCommand(
                action = action,
                cursorX = currentState.cursorX,
                cursorY = currentState.cursorY,
                scrollStrength = currentSettings.scrollStrength,
                hapticFeedback = currentSettings.hapticFeedback,
                gesture = null
            )
        )

        _state.update { current ->
            val event = AirActionEvent(
                id = eventIdCounter.getAndIncrement(),
                gesture = null,
                action = action,
                timestampMs = now,
                isManualTest = true
            )
            current.copy(
                lastAction = action,
                lastEventTimestampMs = now,
                tapPulseTimestampMs = if (action == SystemTouchAction.TAP_AT_CURSOR) now else current.tapPulseTimestampMs,
                recentEvents = (listOf(event) + current.recentEvents).take(12)
            )
        }
    }
}
