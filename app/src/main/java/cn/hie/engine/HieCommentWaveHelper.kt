package cn.hie.engine

import kotlin.math.min

/**
 * Neighbor-row ripple compression/relaxation helper (ported from `QxTeak/bdFun` `CommentExpansionMotion.kt`).
 *
 * Applies a staggered smoothstep triangle pulse across rows at distance `1..8` below an expanding
 * or collapsing row, using a preallocated `FloatArray(8)` for smooth mid-flight direction reversals.
 */
class HieCommentWaveHelper(
    private val maxOffsetPx: Float,
) {
    private val prevOffsets = FloatArray(MAX_DISTANCE)
    var active: Boolean = false
        private set

    fun sampleOffsetPx(distance: Int, progress: Float): Float {
        if (distance !in 1..MAX_DISTANCE) return 0f
        val slot = distance - 1
        val t = ((progress - slot * STAGGER) / PULSE_WINDOW).coerceIn(0f, 1f)
        val u = 2f * min(t, 1f - t)
        val pulse = u * u * (3f - 2f * u)
        val value = maxOffsetPx * pulse
        prevOffsets[slot] = value
        active = progress > 0f && progress < 1f
        return value
    }

    fun sampleBlendedOffsetPx(distance: Int, progress: Float, blendFactor: Float): Float {
        if (distance !in 1..MAX_DISTANCE) return 0f
        val slot = distance - 1
        val prev = prevOffsets[slot]
        val next = sampleOffsetPx(distance, progress)
        val b = blendFactor.coerceIn(0f, 1f)
        return prev + (next - prev) * b
    }

    fun reset() {
        prevOffsets.fill(0f)
        active = false
    }

    companion object {
        const val MAX_DISTANCE = 8
        const val STAGGER = 0.05f
        const val PULSE_WINDOW = 0.65f
    }
}
