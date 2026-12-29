package cn.hie.engine

import android.graphics.RectF
import android.view.animation.PathInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analytical two-parameter damped harmonic spring model matching:
 * - Apple WWDC23 Fluid Interfaces `spring(duration:bounce:)`
 * - Xiaomi HyperOS Folme response / damping ratio mapping
 *
 * Exact closed-form integration guarantees identical physical trajectories
 * at 60Hz, 90Hz, 120Hz, and 144Hz with zero Euler numerical drift.
 */
data class HieSpring(
    val duration: Float,
    val bounce: Float = 0f,
) {
    val safeDuration: Float = duration.coerceAtLeast(0.05f)
    val safeBounce: Float = bounce.coerceIn(-0.90f, 0.90f)
    val omega0: Float = (2.0 * PI / safeDuration).toFloat()
    val dampingRatio: Float = if (safeBounce >= 0f) {
        (1f - safeBounce).coerceAtLeast(0.05f)
    } else {
        1f / (1f + safeBounce).coerceAtLeast(0.05f)
    }
    val stiffness: Float = omega0 * omega0
    val damping: Float = 2f * dampingRatio * omega0

    companion object {
        /** One-shot shared-element container expand (card -> page/split workbench). */
        val ONE_SHOT_EXPAND = HieSpring(duration = 0.44f, bounce = 0.06f)

        /** One-shot shared-element container collapse (page -> origin card). */
        val ONE_SHOT_COLLAPSE = HieSpring(duration = 0.36f, bounce = 0.0f)

        /** Fast critically-damped settle when user scrolls or interrupts a morph mid-flight. */
        val ONE_SHOT_FAST_SETTLE = HieSpring(duration = 0.20f, bounce = 0.0f)

        /** Smooth critically-damped spring (sheets, modals, layout resizes). */
        val SMOOTH = HieSpring(duration = 0.42f, bounce = 0.0f)

        /** Crisp responsive spring (dock pill, segmented controls, tab switches). */
        val SNAPPY = HieSpring(duration = 0.34f, bounce = 0.14f)

        /** Expressive spring (celebration badges, star pop-ins, tactile confirmations). */
        val BOUNCY = HieSpring(duration = 0.48f, bounce = 0.28f)

        /** Liquid Glass lens inflation / jelly stretch (iOS 26 slider thumb & HyperOS dock). */
        val LIQUID_LENS = HieSpring(duration = 0.30f, bounce = 0.18f)

        /** Near-instant 1:1 tracking spring for dragged elements. */
        val INTERACTIVE_TRACK = HieSpring(duration = 0.14f, bounce = 0.0f)

        /** HyperOS 4.0.8 90deg screen rotation spring (damping=0.93, response=0.36s, solved 485ms). */
        val ROTATION = HieSpring(duration = 0.36f, bounce = 0.07f)

        /** HyperOS 4.0.8 exit snapshot alpha spring (damping=0.95, response=0.15s, solved 237ms). */
        val ROTATION_ALPHA = HieSpring(duration = 0.15f, bounce = 0.05f)

        /** WidgetStack-style dock card swap spring (damping=0.96, stiffness=400). */
        val DOCK_STACK = HieSpring(duration = 0.314f, bounce = 0.04f)

        /** One-take bottom search content lift spring (Folme 0.97, 0.4). */
        val SEARCH_CONTENT = HieSpring(duration = 0.40f, bounce = 0.03f)

        /** One-take bottom search tab bar drop spring (Folme 0.97, 0.3). */
        val SEARCH_TAB_BAR = HieSpring(duration = 0.30f, bounce = 0.03f)
    }
}

/**
 * Shared non-linear Bezier curves for property animations where a fixed interpolator is used.
 */
object HieCurves {
    val EASE_IOS = PathInterpolator(0.32f, 0.72f, 0f, 1f)
    val EASE_SOFT_GLASS = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
    val EASE_HYPER_EXIT = PathInterpolator(0.40f, 0f, 1f, 1f)
    val EASE_SPRING_CURVE = PathInterpolator(0.22f, 1.18f, 0.36f, 1.0f)
    val EASE_TEXT_FOLD = PathInterpolator(0.25f, 0.08f, 0.23f, 1.0f)

    /** Smooth C1 Hermite interpolation between [edge0] and [edge1]. */
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Apple Fluid Interfaces momentum projection (WWDC18):
     * predicts the natural resting offset after a release gesture.
     */
    fun projectMomentum(position: Float, velocityPxPerSec: Float, decelerationRate: Float = 0.998f): Float {
        val d = decelerationRate.coerceIn(0.90f, 0.9999f)
        return position + (velocityPxPerSec / 1000f) * d / (1f - d)
    }

    /**
     * Apple classic logarithmic rubber-band resistance beyond scroll/drag bounds.
     */
    fun rubberBand(offset: Float, dimension: Float, coefficient: Float = 0.55f): Float {
        if (offset == 0f || dimension <= 0f) return 0f
        val absOff = abs(offset)
        val sign = if (offset >= 0f) 1f else -1f
        return sign * (1f - (1f / ((absOff * coefficient / dimension) + 1f))) * dimension
    }
}

/**
 * Interruptible 1D analytical spring accumulator.
 * Calling [retarget] mid-flight preserves live velocity for seamless velocity handoff.
 */
class Spring1D(
    initial: Float,
    var spring: HieSpring = HieSpring.SMOOTH,
) {
    var value: Float = initial
    var target: Float = initial
    var velocity: Float = 0f

    fun snap(v: Float) {
        value = v
        target = v
        velocity = 0f
    }

    fun retarget(newTarget: Float, preserveVelocity: Boolean = true, nextSpring: HieSpring? = null) {
        if (nextSpring != null) spring = nextSpring
        target = newTarget
        if (!preserveVelocity) velocity = 0f
    }

    fun injectVelocity(vel: Float) {
        velocity = vel
    }

    fun isSettled(posEps: Float = 0.25f, velEps: Float = 2.0f): Boolean =
        abs(value - target) <= posEps && abs(velocity) <= velEps

    /**
     * Advances the spring by [dtSec] seconds using exact analytical integration.
     * @return true if the spring is still in motion; false once snapped to [target].
     */
    fun step(dtSec: Float, posEps: Float = 0.25f, velEps: Float = 2.0f): Boolean {
        if (isSettled(posEps, velEps)) {
            value = target
            velocity = 0f
            return false
        }
        val dt = dtSec.coerceIn(0.001f, 0.050f)
        val x0 = value - target
        val v0 = velocity
        val w0 = spring.omega0
        val zeta = spring.dampingRatio

        val x: Float
        val v: Float
        when {
            zeta < 0.9999f -> {
                val wd = w0 * sqrt((1f - zeta * zeta).coerceAtLeast(1e-6f))
                val e = exp(-zeta * w0 * dt)
                val c1 = x0
                val c2 = (v0 + zeta * w0 * x0) / wd
                val cosT = cos(wd * dt)
                val sinT = sin(wd * dt)
                x = e * (c1 * cosT + c2 * sinT)
                v = -zeta * w0 * x + e * (-c1 * wd * sinT + c2 * wd * cosT)
            }
            zeta <= 1.0001f -> {
                val e = exp(-w0 * dt)
                val c1 = x0
                val c2 = v0 + w0 * x0
                x = e * (c1 + c2 * dt)
                v = e * (c2 - w0 * (c1 + c2 * dt))
            }
            else -> {
                val s = sqrt((zeta * zeta - 1f).coerceAtLeast(1e-6f))
                val r1 = -w0 * (zeta - s)
                val r2 = -w0 * (zeta + s)
                val denom = (r2 - r1).takeIf { abs(it) > 1e-6f } ?: -1e-6f
                val c2 = (v0 - r1 * x0) / denom
                val c1 = x0 - c2
                val e1 = exp(r1 * dt)
                val e2 = exp(r2 * dt)
                x = c1 * e1 + c2 * e2
                v = c1 * r1 * e1 + c2 * r2 * e2
            }
        }
        value = target + x
        velocity = v

        if (isSettled(posEps, velEps)) {
            value = target
            velocity = 0f
            return false
        }
        return true
    }
}

/**
 * Coupled 5-axis analytical spring geometry (`left`, `top`, `right`, `bottom`, `cornerRadius`)
 * powering One-Shot shared-element container morphs and interactive edge swipe-back.
 */
class SpringRect(
    initial: RectF = RectF(),
    initialRadius: Float = 0f,
    spring: HieSpring = HieSpring.ONE_SHOT_EXPAND,
) {
    private val left = Spring1D(initial.left, spring)
    private val top = Spring1D(initial.top, spring)
    private val right = Spring1D(initial.right, spring)
    private val bottom = Spring1D(initial.bottom, spring)
    private val radius = Spring1D(initialRadius, spring)

    val currentRadius: Float get() = radius.value.coerceAtLeast(0f)

    fun currentRect(out: RectF): RectF {
        val l = left.value
        val t = top.value
        val r = right.value.coerceAtLeast(l + 1f)
        val b = bottom.value.coerceAtLeast(t + 1f)
        out.set(l, t, r, b)
        return out
    }

    fun snap(rect: RectF, cornerRadiusPx: Float) {
        left.snap(rect.left)
        top.snap(rect.top)
        right.snap(rect.right)
        bottom.snap(rect.bottom)
        radius.snap(cornerRadiusPx.coerceAtLeast(0f))
    }

    fun retarget(
        rect: RectF,
        cornerRadiusPx: Float,
        spring: HieSpring,
        vx: Float = 0f,
        vy: Float = 0f,
        preserveVelocity: Boolean = true,
    ) {
        left.retarget(rect.left, preserveVelocity, spring)
        top.retarget(rect.top, preserveVelocity, spring)
        right.retarget(rect.right, preserveVelocity, spring)
        bottom.retarget(rect.bottom, preserveVelocity, spring)
        radius.retarget(cornerRadiusPx.coerceAtLeast(0f), preserveVelocity, spring)
        if (vx != 0f) {
            left.injectVelocity(left.velocity + vx)
            right.injectVelocity(right.velocity + vx)
        }
        if (vy != 0f) {
            top.injectVelocity(top.velocity + vy)
            bottom.injectVelocity(bottom.velocity + vy)
        }
    }

    /** Shifts both current and target vertical bounds so a collapsing card tracks live list scroll 1:1. */
    fun shiftY(dy: Float) {
        if (dy == 0f) return
        top.value += dy
        top.target += dy
        bottom.value += dy
        bottom.target += dy
    }

    fun step(dtSec: Float): Boolean {
        val a = left.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val b = top.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val c = right.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val d = bottom.step(dtSec, posEps = 0.4f, velEps = 2.5f)
        val e = radius.step(dtSec, posEps = 0.25f, velEps = 1.5f)
        return a || b || c || d || e
    }
}

/**
 * Exact Xiaomi OneTake analytical motion math ported from `QxTeak/bdFun` (`Scale203.kt`).
 * Features anisotropic window curves that vanish at endpoints, velocity-continuous close time
 * warping, critically damped opacity fade, and distance-scaled text-fold duration.
 */
object HieScale203 {
    const val OPEN_STIFFNESS = 247f
    const val CLOSE_STIFFNESS = 305f
    const val DAMPING_RATIO = 0.9f
    const val OPEN_MS = 400L
    const val CLOSE_MS = 360L
    const val WINDOW_OPEN_MS = 360L
    const val WINDOW_CLOSE_MS = 560L
    const val TURN_SEC = 0.36f
    const val OVERSHOOT = 0.01f
    const val CENTER_X_BIAS = 0.52f
    const val WIDTH_BIAS = 0.14f
    const val HEIGHT_BIAS = -0.08f
    const val FADE_FREQ = 4407f
    const val PREDICTIVE_BACK_FRACTION = 0.80f
    const val BACKDROP_DOWNSCALE = 0.20f

    private val windowOpenEnd: Float by lazy { travel((WINDOW_OPEN_MS / 1000f) * 1.1f, open = true).coerceAtLeast(1e-4f) }
    private val overshootDecay: Float by lazy { -kotlin.math.ln(OVERSHOOT.toDouble()).toFloat() }

    /** Exact underdamped harmonic step response clamped to [0, 1]. */
    fun travel(seconds: Float, open: Boolean = true): Float {
        if (seconds <= 0f) return 0f
        val k = if (open) OPEN_STIFFNESS else CLOSE_STIFFNESS
        val w0 = sqrt(k)
        val zeta = DAMPING_RATIO
        val wd = w0 * sqrt((1f - zeta * zeta).coerceAtLeast(1e-6f))
        val e = exp(-zeta * w0 * seconds)
        val c = cos(wd * seconds)
        val s = sin(wd * seconds)
        return (1f - e * (c + (zeta * w0 / wd) * s)).coerceIn(0f, 1f)
    }

    /** Normalized open curve reaching exactly 1.0 at `WINDOW_OPEN_MS`. */
    fun windowOpenProgress(elapsedSec: Float): Float =
        (travel(elapsedSec.coerceAtLeast(0f) * 1.1f, open = true) / windowOpenEnd).coerceIn(0f, 1f)

    /** Velocity-continuous close time warp for the first `TURN_SEC` (360ms). */
    fun closeTimeWarp(seconds: Float): Float {
        val s = seconds.coerceAtLeast(0f)
        if (s >= TURN_SEC) return s
        val u = s / TURN_SEC
        return s * u * (2f - u)
    }

    /** Center rebound remaining factor over the 560ms close window (1% overshoot + tail fade). */
    fun windowCloseCenterRemaining(seconds: Float): Float {
        val s = seconds.coerceAtLeast(0f)
        val t = closeTimeWarp(s) / TURN_SEC
        val wave = exp(-overshootDecay * t) * cos(t * PI.toFloat())
        val tail = 1f - HieCurves.smoothstep(0.44f, 0.56f, s)
        return (wave * tail).coerceIn(-0.05f, 1f)
    }

    /** Anisotropic horizontal center progression (vanishes at p = 0 and p = 1). */
    fun horizontalCenter(p: Float): Float = p + CENTER_X_BIAS * p * p * (1f - p)

    /** Anisotropic width progression (wider mid-flight feel). */
    fun widthProgress(p: Float): Float = p + WIDTH_BIAS * p * (1f - p)

    /** Anisotropic height progression (slightly tauter mid-flight height). */
    fun heightProgress(p: Float): Float = p + HEIGHT_BIAS * p * (1f - p)

    /** Critically damped fade curve `1 - (1 + t) * exp(-t)` with `t = s * sqrt(4407)`. */
    fun criticallyDampedFade(seconds: Float): Float {
        if (seconds <= 0f) return 0f
        val t = seconds * sqrt(FADE_FREQ)
        return (1f - (1f + t) * exp(-t)).coerceIn(0f, 1f)
    }

    /** Distance-scaled text fold/expand duration (bdFun `TextFoldMotion.kt`). */
    fun textFoldDurationMs(travelDp: Float, expanded: Boolean): Int {
        val base = 180f + travelDp.coerceAtLeast(0f) * 0.85f
        return (if (expanded) base else base * 0.83f).toInt().coerceAtMost(2400)
    }
}

/**
 * Extracted Xiaomi HyperOS 4.0.8 (`OS4.0.8.0.XPCCNXM`) screen rotation spring specification
 * ported from `QxTeak/bdFun/docs/hyperos-rotation-animation/`.
 */
object HieRotationSpec {
    const val ROTATION_DAMPING = 0.93f
    const val ROTATION_RESPONSE = 0.36f
    const val ROTATION_DURATION_MS = 485
    const val ALPHA_DAMPING = 0.95f
    const val ALPHA_RESPONSE = 0.15f
    const val ALPHA_DURATION_MS = 237
    const val FLIP_180_MS = 500
    const val FLIP_180_LITE_MS = 300
    const val FLIP_MID_SCALE = 0.94f

    /** Evaluates the exact MIUI `SpringInterpolator` step response at time [tSec]. */
    fun evaluateSpring(tSec: Float, damping: Float, response: Float, mass: Float = 1f): Float {
        if (tSec <= 0f) return 0f
        val omega = (2.0 * PI / response).toFloat()
        val k = omega * omega * mass
        val c = damping * 2f * omega * mass
        val p = c / mass
        val q = k / mass
        val disc = p * p - 4f * q
        return if (disc < 0f) {
            val alpha = -p * 0.5f
            val beta = sqrt(-disc) * 0.5f
            val c1 = -1f
            val c2 = alpha / beta
            (exp(alpha * tSec) * (c1 * cos(beta * tSec) + c2 * sin(beta * tSec)) + 1f)
        } else {
            val s = sqrt(disc) * 0.5f
            val r1 = -p * 0.5f + s
            val r2 = -p * 0.5f - s
            val c2 = r1 / (r2 - r1).takeIf { abs(it) > 1e-6f }!!
            val c1 = -1f - c2
            (c1 * exp(r1 * tSec) + c2 * exp(r2 * tSec) + 1f)
        }
    }

    /** Float-accumulated duration solver with analytical signed derivative matching MIUI's exact 485ms / 237ms results. */
    fun solveDurationMs(damping: Float, response: Float): Int {
        val zeta = damping.toDouble()
        val omega = 2.0 * Math.PI / response.toDouble()
        val k = omega * omega
        val c = zeta * 2.0 * omega
        val p = c
        val q = k
        val delta = p * p - 4.0 * q
        if (delta >= 0.0) return (response * 1000f).toInt()
        val alpha = -p * 0.5
        val beta = kotlin.math.sqrt(-delta) * 0.5
        val c1 = -1.0
        val c2 = alpha / beta
        var tr = 0f
        while (tr < 5f) {
            tr += 0.001f
            val td = tr.toDouble()
            val e = kotlin.math.exp(alpha * td)
            val cosT = kotlin.math.cos(beta * td)
            val sinT = kotlin.math.sin(beta * td)
            val x = e * (c1 * cosT + c2 * sinT) + 1.0
            val dx = e * ((c1 * alpha + c2 * beta) * cosT + (c2 * alpha - c1 * beta) * sinT)
            if (kotlin.math.abs(x - 1.0) <= 5.0e-4 && dx <= 5.0e-4) {
                return (tr * 1000.0).toLong().toInt()
            }
        }
        return (tr * 1000.0).toLong().toInt()
    }

    /** 180-degree flip shared center scale dipping to `0.94` at `p = 1/3`. */
    fun flip180Scale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (p <= 1f / 3f) {
            val u = p * 3f
            val qOut = 1f - (1f - u) * (1f - u) * (1f - u) * (1f - u)
            1f + (FLIP_MID_SCALE - 1f) * qOut
        } else {
            val u = ((p - 1f / 3f) * 1.5f).coerceIn(0f, 1f)
            val sineIO = 0.5f - 0.5f * cos(PI.toFloat() * u)
            FLIP_MID_SCALE + (1f - FLIP_MID_SCALE) * sineIO
        }
    }
}

