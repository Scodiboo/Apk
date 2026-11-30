package com.example.vision

import androidx.camera.core.ImageProxy
import com.example.model.AirGestureType
import com.example.model.AirSettings
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class FrameSample(
    val width: Int,
    val height: Int,
    val luma: IntArray,
    val cb: IntArray,
    val cr: IntArray,
    val timestampMs: Long
)

data class VisionFrameResult(
    val handDetected: Boolean,
    val confidence: Float,
    val cursorX: Float,
    val cursorY: Float,
    val motionDx: Float,
    val motionDy: Float,
    val dwellProgress: Float,
    val detectedGesture: AirGestureType?
)

class AirVisionProcessor {

    private var gridWidth = 0
    private var gridHeight = 0
    private var prevLuma: FloatArray = FloatArray(0)
    private var bgLuma: FloatArray = FloatArray(0)
    private var hasInitialized = false

    private var smoothX = 0.5f
    private var smoothY = 0.5f
    private var smoothArea = 0f

    private var dwellAnchorX = 0.5f
    private var dwellAnchorY = 0.5f
    private var dwellStartMs = 0L
    private var dwellCooldownUntilMs = 0L

    private var lastGestureTimeMs = 0L
    private var pendingHorizontalSwipe: Pair<AirGestureType, Long>? = null
    private var lastHorizontalDirection = 0 // -1 left, +1 right
    private var lastHorizontalTimeMs = 0L

    private data class TrackPoint(
        val timestampMs: Long,
        val x: Float,
        val y: Float,
        val area: Float
    )

    private val trackHistory = ArrayDeque<TrackPoint>()

    fun reset() {
        hasInitialized = false
        trackHistory.clear()
        smoothX = 0.5f
        smoothY = 0.5f
        smoothArea = 0f
        dwellStartMs = 0L
        pendingHorizontalSwipe = null
        lastHorizontalDirection = 0
    }

    fun processFrame(sample: FrameSample, settings: AirSettings): VisionFrameResult {
        val count = sample.width * sample.height
        if (count == 0 || sample.luma.size < count) {
            return VisionFrameResult(
                handDetected = false,
                confidence = 0f,
                cursorX = smoothX,
                cursorY = smoothY,
                motionDx = 0f,
                motionDy = 0f,
                dwellProgress = 0f,
                detectedGesture = null
            )
        }

        if (!hasInitialized || gridWidth != sample.width || gridHeight != sample.height) {
            gridWidth = sample.width
            gridHeight = sample.height
            prevLuma = FloatArray(count) { sample.luma[it].toFloat() }
            bgLuma = FloatArray(count) { sample.luma[it].toFloat() }
            hasInitialized = true
            dwellStartMs = sample.timestampMs
            return VisionFrameResult(
                handDetected = false,
                confidence = 0f,
                cursorX = smoothX,
                cursorY = smoothY,
                motionDx = 0f,
                motionDy = 0f,
                dwellProgress = 0f,
                detectedGesture = null
            )
        }

        var weightedSumX = 0f
        var weightedSumY = 0f
        var totalWeight = 0f
        var activeCells = 0
        var motionSumX = 0f
        var motionSumY = 0f
        var motionWeightSum = 0f

        val w = sample.width
        val h = sample.height

        for (y in 0 until h) {
            val rowOffset = y * w
            val normY = (y + 0.5f) / h
            for (x in 0 until w) {
                val idx = rowOffset + x
                val luma = sample.luma[idx].toFloat()
                val cb = sample.cb[idx]
                val cr = sample.cr[idx]

                val motion = abs(luma - prevLuma[idx])
                val bgDiff = abs(luma - bgLuma[idx])

                // Slowly adapt background model when pixel is calm
                if (motion < 14f) {
                    bgLuma[idx] = bgLuma[idx] * 0.96f + luma * 0.04f
                }
                prevLuma[idx] = luma

                val isSkin = cb in 76..132 && cr in 130..178 && luma > 36f
                var weight = 0f

                if (motion > 15f) {
                    weight += motion * (if (isSkin) 1.75f else 1.0f)
                    val normX = (x + 0.5f) / w
                    motionSumX += normX * motion
                    motionSumY += normY * motion
                    motionWeightSum += motion
                }

                if (isSkin && bgDiff > 14f) {
                    weight += bgDiff * 1.35f
                }

                if (weight > 18f) {
                    val normX = (x + 0.5f) / w
                    weightedSumX += normX * weight
                    weightedSumY += normY * weight
                    totalWeight += weight
                    activeCells++
                }
            }
        }

        val areaRatio = activeCells.toFloat() / count.toFloat()
        val handDetected = activeCells >= max(8, (count * 0.008f).toInt()) && totalWeight > 220f
        val confidence = (areaRatio / 0.14f).coerceIn(0f, 1f)

        val now = sample.timestampMs
        var gestureToEmit: AirGestureType? = null
        var dwellProgress = 0f
        var instantDx = 0f
        var instantDy = 0f

        if (handDetected) {
            val rawX = (weightedSumX / totalWeight).coerceIn(0.03f, 0.97f)
            val rawY = (weightedSumY / totalWeight).coerceIn(0.03f, 0.97f)

            val prevSmoothX = smoothX
            val prevSmoothY = smoothY
            val alpha = (0.30f * settings.sensitivity).coerceIn(0.15f, 0.58f)

            val deltaFromSmooth = hypot(rawX - smoothX, rawY - smoothY)
            // Micro-jitter deadzone when nearly stationary
            if (deltaFromSmooth > 0.012f) {
                smoothX = (smoothX + alpha * (rawX - smoothX)).coerceIn(0.03f, 0.97f)
                smoothY = (smoothY + alpha * (rawY - smoothY)).coerceIn(0.03f, 0.97f)
            }

            instantDx = smoothX - prevSmoothX
            instantDy = smoothY - prevSmoothY

            val prevSmoothArea = if (smoothArea == 0f) areaRatio else smoothArea
            smoothArea = prevSmoothArea * 0.75f + areaRatio * 0.25f

            trackHistory.addLast(TrackPoint(now, rawX, rawY, areaRatio))
            while (trackHistory.isNotEmpty() && now - trackHistory.first().timestampMs > 340L) {
                trackHistory.removeFirst()
            }

            // 1. Check pending horizontal swipe (to distinguish single wave vs double wave)
            val pending = pendingHorizontalSwipe
            if (pending != null) {
                val (pendingGesture, pendingTime) = pending
                val doubleWaveEnabled = settings.actionFor(AirGestureType.DOUBLE_WAVE) != com.example.model.SystemTouchAction.DISABLED
                if (!doubleWaveEnabled || now - pendingTime >= 150L) {
                    if (now - lastGestureTimeMs >= settings.cooldownMs) {
                        gestureToEmit = pendingGesture
                        lastGestureTimeMs = now
                    }
                    pendingHorizontalSwipe = null
                }
            }

            // 2. Swipe & Air Push classification
            if (gestureToEmit == null && now - lastGestureTimeMs >= settings.cooldownMs) {
                val reference = trackHistory.firstOrNull { now - it.timestampMs in 90L..270L }
                if (reference != null) {
                    val dx = rawX - reference.x
                    val dy = rawY - reference.y
                    val swipeThreshold = (0.19f / settings.sensitivity).coerceIn(0.10f, 0.30f)

                    if (abs(dx) > swipeThreshold && abs(dx) > abs(dy) * 1.55f) {
                        val dir = if (dx < 0f) -1 else 1
                        val swipeGesture = if (dir < 0) AirGestureType.WAVE_LEFT else AirGestureType.WAVE_RIGHT

                        if (lastHorizontalDirection != 0 &&
                            lastHorizontalDirection != dir &&
                            now - lastHorizontalTimeMs <= 550L &&
                            settings.actionFor(AirGestureType.DOUBLE_WAVE) != com.example.model.SystemTouchAction.DISABLED
                        ) {
                            gestureToEmit = AirGestureType.DOUBLE_WAVE
                            lastGestureTimeMs = now
                            pendingHorizontalSwipe = null
                            lastHorizontalDirection = 0
                        } else {
                            lastHorizontalDirection = dir
                            lastHorizontalTimeMs = now
                            if (settings.actionFor(AirGestureType.DOUBLE_WAVE) != com.example.model.SystemTouchAction.DISABLED) {
                                pendingHorizontalSwipe = swipeGesture to now
                            } else {
                                gestureToEmit = swipeGesture
                                lastGestureTimeMs = now
                            }
                        }
                        trackHistory.clear()
                    } else if (abs(dy) > swipeThreshold && abs(dy) > abs(dx) * 1.55f) {
                        gestureToEmit = if (dy < 0f) AirGestureType.WAVE_UP else AirGestureType.WAVE_DOWN
                        lastGestureTimeMs = now
                        pendingHorizontalSwipe = null
                        trackHistory.clear()
                    } else if (settings.pushTapEnabled &&
                        reference.area > 0.015f &&
                        areaRatio > reference.area * 1.55f &&
                        hypot(dx, dy) < 0.085f
                    ) {
                        gestureToEmit = AirGestureType.AIR_PUSH
                        lastGestureTimeMs = now
                        trackHistory.clear()
                    }
                }
            }

            // 3. Dwell-to-Tap detector
            if (settings.dwellEnabled && gestureToEmit == null && now >= dwellCooldownUntilMs) {
                val distFromAnchor = hypot(smoothX - dwellAnchorX, smoothY - dwellAnchorY)
                if (distFromAnchor <= 0.052f) {
                    val elapsed = (now - dwellStartMs).coerceAtLeast(0L)
                    dwellProgress = (elapsed.toFloat() / settings.dwellDurationMs.toFloat()).coerceIn(0f, 1f)
                    if (dwellProgress >= 1f) {
                        gestureToEmit = AirGestureType.DWELL_HOLD
                        dwellCooldownUntilMs = now + 850L
                        dwellStartMs = now + 850L
                        lastGestureTimeMs = now
                        dwellProgress = 0f
                    }
                } else {
                    dwellAnchorX = smoothX
                    dwellAnchorY = smoothY
                    dwellStartMs = now
                    dwellProgress = 0f
                }
            } else {
                dwellAnchorX = smoothX
                dwellAnchorY = smoothY
                dwellStartMs = now
                dwellProgress = 0f
            }
        } else {
            trackHistory.clear()
            dwellStartMs = now
            dwellProgress = 0f
            // Flush pending swipe if hand left frame right after swiping
            val pending = pendingHorizontalSwipe
            if (pending != null && now - lastGestureTimeMs >= settings.cooldownMs) {
                gestureToEmit = pending.first
                lastGestureTimeMs = now
                pendingHorizontalSwipe = null
            }
        }

        return VisionFrameResult(
            handDetected = handDetected,
            confidence = confidence,
            cursorX = smoothX,
            cursorY = smoothY,
            motionDx = instantDx,
            motionDy = instantDy,
            dwellProgress = dwellProgress,
            detectedGesture = gestureToEmit
        )
    }

    companion object {
        private const val TARGET_W = 48
        private const val TARGET_H = 36

        /**
         * Downsamples an Android CameraX YUV_420_888 ImageProxy into a rotation-corrected,
         * front-camera mirrored 48x36 grid for ultra-fast, low-power gesture tracking.
         */
        fun extractFrameSample(imageProxy: ImageProxy, mirrorHorizontally: Boolean = true): FrameSample {
            val srcW = imageProxy.width
            val srcH = imageProxy.height
            val rotation = imageProxy.imageInfo.rotationDegrees

            val planes = imageProxy.planes
            val yPlane = planes[0]
            val uPlane = planes[1]
            val vPlane = planes[2]

            val yBuffer = yPlane.buffer
            val uBuffer = uPlane.buffer
            val vBuffer = vPlane.buffer

            val yRowStride = yPlane.rowStride
            val yPixelStride = yPlane.pixelStride
            val uRowStride = uPlane.rowStride
            val uPixelStride = uPlane.pixelStride
            val vRowStride = vPlane.rowStride
            val vPixelStride = vPlane.pixelStride

            val outW = TARGET_W
            val outH = TARGET_H
            val total = outW * outH

            val lumaArr = IntArray(total)
            val cbArr = IntArray(total)
            val crArr = IntArray(total)

            for (oy in 0 until outH) {
                val ny = (oy + 0.5f) / outH
                for (ox in 0 until outW) {
                    val nx = if (mirrorHorizontally) {
                        1f - (ox + 0.5f) / outW
                    } else {
                        (ox + 0.5f) / outW
                    }

                    // Map normalized screen coords back into unrotated sensor buffer coords
                    val (sxNorm, syNorm) = when (rotation) {
                        90 -> syNormInverse90(nx, ny)
                        180 -> Pair(1f - nx, 1f - ny)
                        270 -> Pair(1f - ny, nx)
                        else -> Pair(nx, ny)
                    }

                    val sx = (sxNorm * (srcW - 1)).toInt().coerceIn(0, srcW - 1)
                    val sy = (syNorm * (srcH - 1)).toInt().coerceIn(0, srcH - 1)

                    val yIndex = sy * yRowStride + sx * yPixelStride
                    val uvX = sx / 2
                    val uvY = sy / 2
                    val uIndex = uvY * uRowStride + uvX * uPixelStride
                    val vIndex = uvY * vRowStride + uvX * vPixelStride

                    val outIdx = oy * outW + ox
                    lumaArr[outIdx] = (yBuffer.get(yIndex).toInt() and 0xFF)
                    cbArr[outIdx] = (uBuffer.get(uIndex).toInt() and 0xFF)
                    crArr[outIdx] = (vBuffer.get(vIndex).toInt() and 0xFF)
                }
            }

            return FrameSample(
                width = outW,
                height = outH,
                luma = lumaArr,
                cb = cbArr,
                cr = crArr,
                timestampMs = System.currentTimeMillis()
            )
        }

        private fun syNormInverse90(nx: Float, ny: Float): Pair<Float, Float> {
            return Pair(ny, 1f - nx)
        }
    }
}
