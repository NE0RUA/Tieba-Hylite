package cn.hie.engine

import android.content.Context
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Runtime optical capability tier inspired by HyperCeiler's OS-version adaptive styling.
 * Allows host apps to adapt glass complexity cleanly without scattering SDK checks across UI code.
 */
enum class HieRenderTier {
    /** API 26–30 or effects disabled: translucent Miuix luminous mist + Fresnel rim */
    TIER_1_LUMINOUS_MIST,
    /** API 31–32: hardware RenderNode dual-tier Gaussian blur + cached zoom lens */
    TIER_2_SOFT_GLASS_BLUR,
    /** API 33+: full AGSL RuntimeShader SDF refraction, touch bloom & metaball fusion */
    TIER_3_LIQUID_AGSL;

    companion object {
        fun detect(effectsEnabled: Boolean = true): HieRenderTier {
            if (!effectsEnabled) return TIER_1_LUMINOUS_MIST
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> TIER_3_LIQUID_AGSL
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> TIER_2_SOFT_GLASS_BLUR
                else -> TIER_1_LUMINOUS_MIST
            }
        }
    }
}

/**
 * Device geometry, physical screen corner matching (bdFun), and continuous-curvature
 * Squircle path generation (NexioSchedule / HyperOS 4 / iOS).
 */
object HieGeometryKit {

    /**
     * Strict tablet/foldable breakpoint (`sw >= 595dp`, leaving 5dp tolerance for compact
     * tablets reporting slightly below 600dp). Never uses rotated `screenWidthDp`.
     */
    const val TABLET_MIN_SMALLEST_WIDTH_DP = 595

    fun isTabletDevice(context: Context): Boolean =
        context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP

    /**
     * Reads the hardware display's physical corner radius on Android 12+ (API 31+) so
     * full-screen One-Shot morphs expand seamlessly into the OLED panel's real curvature
     * instead of snapping to sharp 0px corners.
     */
    fun resolveScreenCornerRadiusPx(view: View): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val insets = view.rootWindowInsets ?: return 0f
            val rTL = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            val rTR = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
            val rBL = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
            val rBR = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
            val maxR = maxOf(rTL, rTR, rBL, rBR)
            if (maxR > 0) return maxR.toFloat()
        }
        return 0f
    }

    /**
     * Checks whether [candidate] lives inside [ancestor]'s view hierarchy.
     * Used by [HieProgressiveBlurFrame] to prevent self-sampling RenderNode recursion (SIGSEGV).
     */
    fun isDescendantOf(candidate: View?, ancestor: View?): Boolean {
        if (candidate == null || ancestor == null) return false
        var cur: Any? = candidate
        while (cur is View) {
            if (cur === ancestor) return true
            cur = cur.parent
        }
        return false
    }

    /**
     * Builds a G2 continuous-curvature Squircle (superellipse-blended rounded rect) path
     * into [outPath]. Matches the organic corner flow of HyperOS 4 / iOS / NexioSchedule.
     *
     * @param smoothness 0f = standard circular arc, 0.6f = Apple/HyperOS squircle (default), 1f = ultra-smooth
     */
    fun buildSquirclePath(
        rect: RectF,
        cornerRadiusPx: Float,
        outPath: Path,
        smoothness: Float = 0.6f,
    ) {
        outPath.reset()
        val w = rect.width()
        val h = rect.height()
        if (w <= 0f || h <= 0f) return
        val maxR = min(w, h) * 0.5f
        val r = cornerRadiusPx.coerceIn(0f, maxR)
        if (r < 0.5f || smoothness <= 0.01f) {
            outPath.addRoundRect(rect, r, r, Path.Direction.CW)
            return
        }

        // Superellipse exponent n in [2.6, 4.4] gives crisp G2 continuity without pinching flat edges
        val s = smoothness.coerceIn(0f, 1f)
        val p = min(maxR, r * (1f + 0.28f * s))
        val c = p * (0.448f - 0.16f * s) // cubic control handle length

        val l = rect.left
        val t = rect.top
        val ri = rect.right
        val b = rect.bottom

        outPath.moveTo(l + p, t)
        // Top edge -> Top-Right squircle corner
        outPath.lineTo(ri - p, t)
        outPath.cubicTo(ri - c, t, ri, t + c, ri, t + p)
        // Right edge -> Bottom-Right squircle corner
        outPath.lineTo(ri, b - p)
        outPath.cubicTo(ri, b - c, ri - c, b, ri - p, b)
        // Bottom edge -> Bottom-Left squircle corner
        outPath.lineTo(l + p, b)
        outPath.cubicTo(l + c, b, l, b - c, l, b - p)
        // Left edge -> Top-Left squircle corner
        outPath.lineTo(l, t + p)
        outPath.cubicTo(l, t + c, l + c, t, l + p, t)
        outPath.close()
    }

    /**
     * Evaluates a pure superellipse point (for unit/geometry parity with Web).
     */
    fun superellipsePoint(thetaRad: Double, a: Double, b: Double, n: Double = 4.0): Pair<Double, Double> {
        val ct = cos(thetaRad)
        val st = sin(thetaRad)
        val exp = 2.0 / n
        val x = a * sign(ct) * abs(ct).pow(exp)
        val y = b * sign(st) * abs(st).pow(exp)
        return x to y
    }

    /**
     * Adaptive downsampling divisor for progressive blur transitions (bdFun `PhotoBackdrop.kt`).
     * Preserves crisp micro-blur at start (`1x`) while slashing fill-rate at high blur (`4x`).
     */
    fun adaptiveBlurDivisor(progress: Float): Int = when {
        progress < 0.075f -> 1
        progress < 0.25f -> 2
        else -> 4
    }
}

/**
 * Reusable cached Squircle [android.view.ViewOutlineProvider] (bdFun `OneTakeCorners.kt`).
 * Rewinds a single [Path] and skips rebuild when bounds and radius are unchanged.
 */
class HieSquircleOutlineProvider(
    var cornerRadiusPx: Float = 0f,
    var smoothness: Float = 0.6f,
) : android.view.ViewOutlineProvider() {
    private val cachedPath = Path()
    private val cachedRect = RectF()
    private var lastW = -1
    private var lastH = -1
    private var lastR = -1f
    private var lastS = -1f

    override fun getOutline(view: View, outline: android.graphics.Outline) {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return
        val r = cornerRadiusPx.coerceIn(0f, min(w, h) * 0.5f)
        if (r < 0.5f || smoothness <= 0.01f || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            outline.setRoundRect(0, 0, w, h, r)
            return
        }
        if (w != lastW || h != lastH || r != lastR || smoothness != lastS) {
            lastW = w
            lastH = h
            lastR = r
            lastS = smoothness
            cachedRect.set(0f, 0f, w.toFloat(), h.toFloat())
            HieGeometryKit.buildSquirclePath(cachedRect, r, cachedPath, smoothness)
        }
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            outline.setPath(cachedPath)
        }
    }
}

/**
 * Zero-allocation 3-layer ambient diffuse shadow painter (bdFun / Deadliner `BalancedDiffuse`).
 * Always invoke strictly *outside* the glass clip path so rounded clipping never eats the halo.
 */
class HieDiffuseShadowPainter {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.FILL
    }
    private val layerRect = RectF()
    private val layerPath = Path()
    private val cachedBlurKeys = FloatArray(3) { -1f }
    private val cachedMasks = arrayOfNulls<android.graphics.BlurMaskFilter>(3)

    fun draw(
        canvas: android.graphics.Canvas,
        bounds: RectF,
        cornerRadiusPx: Float,
        density: Float,
        preset: HieGlassShadowPreset,
        darkTheme: Boolean,
        alphaMultiplier: Float = 1f,
        smoothness: Float = 0.6f,
    ) {
        if (!preset.hasVisibleShadow || bounds.width() <= 0f || bounds.height() <= 0f) return
        val themeScale = if (darkTheme) 1.85f else 1f
        val mult = alphaMultiplier.coerceAtLeast(0f) * themeScale
        drawLayer(canvas, bounds, cornerRadiusPx, density, preset.ambient, mult, smoothness, slot = 0)
        drawLayer(canvas, bounds, cornerRadiusPx, density, preset.outer, mult, smoothness, slot = 1)
        drawLayer(canvas, bounds, cornerRadiusPx, density, preset.edge, mult, smoothness, slot = 2)
    }

    private fun drawLayer(
        canvas: android.graphics.Canvas,
        bounds: RectF,
        cornerRadiusPx: Float,
        density: Float,
        layer: HieShadowLayer,
        alphaMult: Float,
        smoothness: Float,
        slot: Int,
    ) {
        val alphaInt = (layer.alpha * alphaMult * 255f).toInt().coerceIn(0, 255)
        if (alphaInt <= 0 || layer.blurDp <= 0f) return
        val spreadPx = layer.spreadDp * density
        layerRect.set(
            bounds.left - spreadPx,
            bounds.top - spreadPx,
            bounds.right + spreadPx,
            bounds.bottom + spreadPx,
        )
        if (layerRect.width() <= 0f || layerRect.height() <= 0f) return
        val blurPx = (layer.blurDp * density * 0.5f).coerceAtLeast(0.5f)
        if (blurPx != cachedBlurKeys[slot]) {
            cachedBlurKeys[slot] = blurPx
            cachedMasks[slot] = android.graphics.BlurMaskFilter(blurPx, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        paint.maskFilter = cachedMasks[slot]
        paint.color = (alphaInt shl 24)
        val r = (cornerRadiusPx + spreadPx).coerceAtLeast(0f)
        if (r >= min(layerRect.width(), layerRect.height()) * 0.49f || smoothness <= 0.01f) {
            canvas.drawRoundRect(layerRect, r, r, paint)
        } else {
            HieGeometryKit.buildSquirclePath(layerRect, r, layerPath, smoothness)
            canvas.drawPath(layerPath, paint)
        }
        paint.maskFilter = null
    }
}

