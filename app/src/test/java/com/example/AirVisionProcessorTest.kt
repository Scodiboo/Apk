package com.example

import com.example.model.AirGestureType
import com.example.model.AirSettings
import com.example.vision.AirVisionProcessor
import com.example.vision.FrameSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AirVisionProcessorTest {

    private fun makeHandFrame(
        centerX: Float,
        centerY: Float,
        radiusCells: Int = 5,
        timestampMs: Long
    ): FrameSample {
        val w = 48
        val h = 36
        val count = w * h
        val luma = IntArray(count) { 30 }
        val cb = IntArray(count) { 128 }
        val cr = IntArray(count) { 128 }

        val cx = (centerX * w).toInt()
        val cy = (centerY * h).toInt()

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= radiusCells * radiusCells) {
                    val idx = y * w + x
                    luma[idx] = 175
                    cb[idx] = 104
                    cr[idx] = 152
                }
            }
        }
        return FrameSample(w, h, luma, cb, cr, timestampMs)
    }

    @Test
    fun `detects upward air wave for scrolling`() {
        val processor = AirVisionProcessor()
        val settings = AirSettings(sensitivity = 1.0f, dwellEnabled = false, pushTapEnabled = false)

        // Initialize background
        processor.processFrame(makeHandFrame(-1f, -1f, 0, 1000L), settings)

        val detected = mutableListOf<AirGestureType>()
        // Hand moves upward from y=0.78 to y=0.22 over 200ms
        val ys = listOf(0.78f, 0.66f, 0.52f, 0.38f, 0.22f)
        ys.forEachIndexed { idx, y ->
            val res = processor.processFrame(makeHandFrame(0.5f, y, 5, 1100L + idx * 45L), settings)
            res.detectedGesture?.let { detected.add(it) }
        }

        assertTrue("Expected WAVE_UP to be detected, got $detected", detected.contains(AirGestureType.WAVE_UP))
    }

    @Test
    fun `detects downward air wave`() {
        val processor = AirVisionProcessor()
        val settings = AirSettings(sensitivity = 1.0f, dwellEnabled = false, pushTapEnabled = false)

        processor.processFrame(makeHandFrame(-1f, -1f, 0, 1000L), settings)

        val detected = mutableListOf<AirGestureType>()
        val ys = listOf(0.20f, 0.34f, 0.48f, 0.64f, 0.80f)
        ys.forEachIndexed { idx, y ->
            val res = processor.processFrame(makeHandFrame(0.5f, y, 5, 1100L + idx * 45L), settings)
            res.detectedGesture?.let { detected.add(it) }
        }

        assertTrue("Expected WAVE_DOWN to be detected, got $detected", detected.contains(AirGestureType.WAVE_DOWN))
    }

    @Test
    fun `detects dwell hold tap when hand stays steady`() {
        val processor = AirVisionProcessor()
        val settings = AirSettings(
            sensitivity = 1.0f,
            dwellEnabled = true,
            dwellDurationMs = 500,
            pushTapEnabled = false
        )

        processor.processFrame(makeHandFrame(-1f, -1f, 0, 1000L), settings)

        var emittedGesture: AirGestureType? = null
        var sawProgress = false
        for (i in 0..16) {
            val res = processor.processFrame(makeHandFrame(0.5f, 0.5f, 5, 1100L + i * 50L), settings)
            if (res.dwellProgress > 0.2f) sawProgress = true
            if (res.detectedGesture != null) {
                emittedGesture = res.detectedGesture
            }
        }

        assertTrue("Expected dwell progress to increase", sawProgress)
        assertEquals(AirGestureType.DWELL_HOLD, emittedGesture)
    }

    @Test
    fun `detects leftward air wave`() {
        val processor = AirVisionProcessor()
        val settings = AirSettings(
            sensitivity = 1.0f,
            dwellEnabled = false,
            pushTapEnabled = false
        )

        processor.processFrame(makeHandFrame(-1f, -1f, 0, 1000L), settings)

        val detected = mutableListOf<AirGestureType>()
        val xs = listOf(0.80f, 0.65f, 0.50f, 0.35f, 0.20f)
        xs.forEachIndexed { idx, x ->
            val res = processor.processFrame(makeHandFrame(x, 0.5f, 5, 1100L + idx * 45L), settings)
            res.detectedGesture?.let { detected.add(it) }
        }
        // Advance clock past double-wave disambiguation window
        val flushRes = processor.processFrame(makeHandFrame(0.20f, 0.5f, 5, 1500L), settings)
        flushRes.detectedGesture?.let { detected.add(it) }

        assertTrue("Expected WAVE_LEFT to be detected, got $detected", detected.contains(AirGestureType.WAVE_LEFT))
    }
}
