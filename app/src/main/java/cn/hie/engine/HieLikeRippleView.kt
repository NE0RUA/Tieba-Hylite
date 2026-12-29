package cn.hie.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Escalating charge haptic choreography (ported from `QxTeak/bdFun` `VideoActionPressState.kt` / `VideoActionHaptics.kt`).
 *
 * Fires pulses at absolute uptime (`0 / 400 / 750 / 1050 ms` with amplitudes `42 / 62 / 86 / 115`),
 * skips any pulse delayed `>= 80ms` (never queues catch-up buzzes), and ends with a `100ms @ 255` confirm burst.
 */
class HieChargeHaptics(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private var startUptimeMs = 0L
    private var nextBeatIdx = 0

    fun begin() {
        startUptimeMs = SystemClock.uptimeMillis()
        nextBeatIdx = 0
    }

    fun tick(enabled: Boolean = true) {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        val elapsed = SystemClock.uptimeMillis() - startUptimeMs
        while (nextBeatIdx < CHARGE_BEATS_MS.size && elapsed >= CHARGE_BEATS_MS[nextBeatIdx]) {
            val lag = elapsed - CHARGE_BEATS_MS[nextBeatIdx]
            val amp = CHARGE_AMPS[nextBeatIdx]
            nextBeatIdx++
            if (lag < SKIP_IF_DELAYED_MS) {
                pulse(CHARGE_PULSE_MS, amp)
            }
        }
    }

    fun confirm(enabled: Boolean = true) {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        pulse(CONFIRM_BURST_MS, CONFIRM_BURST_AMP)
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        runCatching {
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        }
    }

    companion object {
        val CHARGE_BEATS_MS = longArrayOf(0L, 400L, 750L, 1050L)
        val CHARGE_AMPS = intArrayOf(42, 62, 86, 115)
        const val CHARGE_PULSE_MS = 16L
        const val SKIP_IF_DELAYED_MS = 80L
        const val CONFIRM_BURST_MS = 100L
        const val CONFIRM_BURST_AMP = 255
    }
}

/**
 * Zero-allocation 8-bucket quantized particle ripple view (ported from `QxTeak/bdFun` `LikeWaveParticles`).
 *
 * Groups up to 1024 particles into 8 brightness buckets (`g / 32`), collapsing 1024 draw calls
 * into **<= 8 `canvas.drawPoints` calls** with preallocated `FloatArray(2048)` buffers.
 */
class HieLikeRippleView(context: Context) : View(context), Choreographer.FrameCallback {
    private val density = resources.displayMetrics.density
    private val bucketCount = 8
    private val maxParticles = 256
    private val bucketPoints = Array(bucketCount) { FloatArray(maxParticles * 2) }
    private val bucketCounts = IntArray(bucketCount)

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }
    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.6f * density
    }

    private val angles = FloatArray(maxParticles)
    private val speeds = FloatArray(maxParticles)
    private val brightness = FloatArray(maxParticles)
    private val phase = FloatArray(maxParticles)

    var accentColor: Int = 0xFF3E8AFF.toInt()
    private var centerX = 0f
    private var centerY = 0f
    private var running = false
    private var startNanos = 0L
    private var durationMs = 720f

    init {
        val rng = Random(42)
        for (i in 0 until maxParticles) {
            angles[i] = (rng.nextFloat() * 2f * PI.toFloat())
            speeds[i] = 0.35f + rng.nextFloat() * 0.65f
            brightness[i] = rng.nextFloat()
            phase[i] = rng.nextFloat() * 0.18f
        }
    }

    fun burst(x: Float = width * 0.5f, y: Float = height * 0.5f, color: Int = accentColor) {
        centerX = x
        centerY = y
        accentColor = color
        startNanos = 0L
        if (!running) {
            running = true
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (startNanos == 0L) startNanos = frameTimeNanos
        val elapsedMs = (frameTimeNanos - startNanos) / 1_000_000f
        invalidate()
        if (elapsedMs < durationMs) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            running = false
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (!running) return
        val elapsedMs = if (startNanos == 0L) 0f else (System.nanoTime() - startNanos) / 1_000_000f
        val p = (elapsedMs / durationMs).coerceIn(0f, 1f)
        val maxR = 84f * density
        val rgb = accentColor and 0x00FFFFFF

        // Chromatic lens ring halo
        val ringR = maxR * (0.18f + 0.82f * (1f - (1f - p) * (1f - p)))
        val ringAlpha = ((1f - p) * 0.55f * 255f).toInt().coerceIn(0, 255)
        ringPaint.color = (ringAlpha shl 24) or rgb
        canvas.drawCircle(centerX, centerY, ringR, ringPaint)

        // Reset 8 brightness buckets (zero allocation)
        bucketCounts.fill(0)
        for (i in 0 until maxParticles) {
            val localP = ((p - phase[i]) / (1f - phase[i])).coerceIn(0f, 1f)
            if (localP <= 0f || localP >= 1f) continue
            val ease = 1f - (1f - localP) * (1f - localP) * (1f - localP)
            val r = maxR * speeds[i] * ease
            val lum = ((1f - localP) * brightness[i]).coerceIn(0f, 1f)
            val b = (lum * (bucketCount - 1)).toInt().coerceIn(0, bucketCount - 1)
            val idx = bucketCounts[b]
            if (idx + 1 < maxParticles) {
                bucketPoints[b][idx * 2] = centerX + cos(angles[i]) * r
                bucketPoints[b][idx * 2 + 1] = centerY + sin(angles[i]) * r
                bucketCounts[b] = idx + 1
            }
        }

        // At most 8 drawPoints calls total
        for (b in 0 until bucketCount) {
            val count = bucketCounts[b]
            if (count <= 0) continue
            val alpha = (((b + 1f) / bucketCount) * 235f).toInt().coerceIn(0, 255)
            pointPaint.color = (alpha shl 24) or rgb
            canvas.drawPoints(bucketPoints[b], 0, count * 2, pointPaint)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }
}
