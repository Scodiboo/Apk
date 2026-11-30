package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.engine.AirControlEngine
import com.example.engine.AirDispatchCommand
import com.example.model.SystemTouchAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AirGestureAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private var windowManager: WindowManager? = null
    private var overlayView: AirCursorOverlayView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        AirControlEngine.setAccessibilityConnected(true)
        attachOverlay()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope

        scope.launch {
            combine(AirControlEngine.state, AirControlEngine.settings) { state, settings ->
                state to settings
            }.collectLatest { (state, settings) ->
                overlayView?.updateState(state, settings)
            }
        }

        scope.launch {
            AirControlEngine.commands.collect { command ->
                executeCommand(command)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: we do not inspect or collect screen content.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        AirControlEngine.setAccessibilityConnected(false)
        detachOverlay()
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    private fun attachOverlay() {
        if (overlayView != null) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val view = AirCursorOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            wm.addView(view, params)
            overlayView = view
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        overlayView = null
    }

    private fun executeCommand(command: AirDispatchCommand) {
        if (command.hapticFeedback) {
            performHapticPulse()
        }

        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels.toFloat().coerceAtLeast(100f)
        val screenH = metrics.heightPixels.toFloat().coerceAtLeast(100f)

        when (command.action) {
            SystemTouchAction.SCROLL_DOWN -> {
                val halfSpan = (0.24f * command.scrollStrength).coerceIn(0.12f, 0.38f)
                dispatchSwipe(
                    startX = screenW * 0.5f,
                    startY = screenH * (0.52f + halfSpan),
                    endX = screenW * 0.5f,
                    endY = screenH * (0.52f - halfSpan),
                    durationMs = 260L
                )
            }
            SystemTouchAction.SCROLL_UP -> {
                val halfSpan = (0.24f * command.scrollStrength).coerceIn(0.12f, 0.38f)
                dispatchSwipe(
                    startX = screenW * 0.5f,
                    startY = screenH * (0.48f - halfSpan),
                    endX = screenW * 0.5f,
                    endY = screenH * (0.48f + halfSpan),
                    durationMs = 260L
                )
            }
            SystemTouchAction.SCROLL_LEFT -> {
                val halfSpan = (0.26f * command.scrollStrength).coerceIn(0.14f, 0.40f)
                dispatchSwipe(
                    startX = screenW * (0.5f + halfSpan),
                    startY = screenH * 0.5f,
                    endX = screenW * (0.5f - halfSpan),
                    endY = screenH * 0.5f,
                    durationMs = 240L
                )
            }
            SystemTouchAction.SCROLL_RIGHT -> {
                val halfSpan = (0.26f * command.scrollStrength).coerceIn(0.14f, 0.40f)
                dispatchSwipe(
                    startX = screenW * (0.5f - halfSpan),
                    startY = screenH * 0.5f,
                    endX = screenW * (0.5f + halfSpan),
                    endY = screenH * 0.5f,
                    durationMs = 240L
                )
            }
            SystemTouchAction.TAP_AT_CURSOR -> {
                val tapX = (command.cursorX * screenW).coerceIn(16f, screenW - 16f)
                val tapY = (command.cursorY * screenH).coerceIn(16f, screenH - 16f)
                dispatchTap(tapX, tapY)
            }
            SystemTouchAction.GLOBAL_BACK -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            SystemTouchAction.GLOBAL_HOME -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            SystemTouchAction.GLOBAL_RECENTS -> {
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            }
            SystemTouchAction.DISABLED -> Unit
        }
    }

    private fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchTap(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun performHapticPulse() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(22L)
            }
        } catch (_: Exception) {
        }
    }
}
