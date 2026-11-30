package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.example.engine.AirEngineState
import com.example.model.AirSettings

class AirCursorOverlayView(context: Context) : View(context) {

    private var engineState = AirEngineState()
    private var settings = AirSettings()

    private val density = resources.displayMetrics.density

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }

    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dwellArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4.2f * density
        color = Color.parseColor("#34D399")
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }

    private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#D90B1120")
    }

    private val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.parseColor("#9922D3EE")
    }

    private val pillDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
        textSize = 12f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val actionBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22D3EE")
        textSize = 12f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val arcRect = RectF()
    private val pillRect = RectF()

    fun updateState(newState: AirEngineState, newSettings: AirSettings) {
        engineState = newState
        settings = newSettings
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!engineState.isTrackingActive || engineState.isPaused) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val now = System.currentTimeMillis()

        // 1. Draw subtle top HUD Pill
        if (settings.showHudPill) {
            val showRecentAction = engineState.lastAction != null &&
                (now - engineState.lastEventTimestampMs) < 2200L

            val statusLabel = if (engineState.handDetected) "HAND LOCKED" else "SCANNING AIR"
            val actionText = if (showRecentAction) " · ${engineState.lastAction?.shortBadge}" else ""
            val fullTextWidth = pillTextPaint.measureText(statusLabel) + actionBadgePaint.measureText(actionText)

            val padH = 14f * density
            val dotSpace = 14f * density
            val pillW = fullTextWidth + padH * 2f + dotSpace
            val pillH = 30f * density
            val topY = 44f * density
            val leftX = (w - pillW) / 2f

            pillRect.set(leftX, topY, leftX + pillW, topY + pillH)
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBgPaint)
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBorderPaint)

            pillDotPaint.color = if (engineState.handDetected) {
                Color.parseColor("#34D399")
            } else {
                Color.parseColor("#22D3EE")
            }
            canvas.drawCircle(leftX + padH + 3f * density, topY + pillH / 2f, 4f * density, pillDotPaint)

            val baseline = topY + pillH / 2f - (pillTextPaint.descent() + pillTextPaint.ascent()) / 2f
            val textStartX = leftX + padH + dotSpace
            canvas.drawText(statusLabel, textStartX, baseline, pillTextPaint)
            if (showRecentAction) {
                canvas.drawText(actionText, textStartX + pillTextPaint.measureText(statusLabel), baseline, actionBadgePaint)
            }
        }

        // 2. Draw floating Air Cursor
        if (settings.showFloatingCursor) {
            val cx = (engineState.cursorX * w).coerceIn(20f * density, w - 20f * density)
            val cy = (engineState.cursorY * h).coerceIn(20f * density, h - 20f * density)
            val scale = settings.cursorSizeScale
            val radius = 16f * density * scale

            val activeColor = if (engineState.handDetected) {
                Color.parseColor("#22D3EE")
            } else {
                Color.parseColor("#94A3B8")
            }

            glowPaint.color = activeColor
            glowPaint.alpha = if (engineState.handDetected) 52 else 28
            canvas.drawCircle(cx, cy, radius * 1.45f, glowPaint)

            ringPaint.color = activeColor
            ringPaint.alpha = if (engineState.handDetected) 235 else 140
            canvas.drawCircle(cx, cy, radius, ringPaint)

            centerDotPaint.color = if (engineState.handDetected) {
                Color.parseColor("#F1F5F9")
            } else {
                Color.parseColor("#94A3B8")
            }
            canvas.drawCircle(cx, cy, 4f * density * scale, centerDotPaint)

            // Dwell radial arc
            if (engineState.dwellProgress > 0.03f) {
                val arcRadius = radius + 6f * density
                arcRect.set(cx - arcRadius, cy - arcRadius, cx + arcRadius, cy + arcRadius)
                canvas.drawArc(arcRect, -90f, engineState.dwellProgress * 360f, false, dwellArcPaint)
            }

            // Tap pulse ripple animation
            val pulseAge = now - engineState.tapPulseTimestampMs
            if (pulseAge in 0L..420L) {
                val progress = pulseAge / 420f
                ripplePaint.color = Color.parseColor("#34D399")
                ripplePaint.alpha = ((1f - progress) * 240).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, cy, radius + progress * 30f * density, ripplePaint)
                postInvalidateOnAnimation()
            }
        }
    }
}
