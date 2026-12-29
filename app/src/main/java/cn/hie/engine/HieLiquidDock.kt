package cn.hie.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * Shadow-free Xiaomi HyperOS 4 Soft-Glass x Apple iOS 26 Liquid Glass floating dock.
 * - Direct pointer dragging with velocity-linked jelly stretch and analytical [Spring1D] settling
 * - Supports both horizontal floating capsule and iPhone Duo-style vertical side-rail mode ([setVertical])
 * - Zero elevation / zero drop shadow (pure luminous specular rim + frosted backdrop via [HieDockHost])
 * - Smooth slide-out auto-hide API (automatically disabled in persistent vertical side-rail mode)
 */
class HieLiquidDock(
    context: Context,
    private val items: List<DockItem>,
    private val onSelect: (Int) -> Unit,
    private val onReselect: ((Int) -> Unit)? = null,
) : View(context), HieDockHost, Choreographer.FrameCallback {

    data class DockItem(val label: String, val iconDrawer: (Canvas, Float, Float, Float, Paint) -> Unit)

    private val density = resources.displayMetrics.density
    private val posSpring = Spring1D(0f, HieSpring.SNAPPY)
    private val lensSpring = Spring1D(0f, HieSpring.LIQUID_LENS)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * density }
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = 2.0f * density }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 10.5f * density; typeface = Typeface.DEFAULT_BOLD }
    private val bounds = RectF()
    private val pillRect = RectF()
    private val cachedDockPath = Path()
    private val cachedPillPath = Path()
    private var cachedPathW = -1f
    private var cachedPathH = -1f
    private var cachedPillW = -1f
    private var cachedPillH = -1f
    private val diffuseShadowPainter = HieDiffuseShadowPainter()

    override val lensProgress: Float get() = lensSpring.value.coerceIn(0f, 1f)
    override val indicatorRectLocal: RectF = RectF()
    override var verticalMode: Boolean = false
        private set
    override var touchLocalX: Float = -1f
        private set
    override var touchLocalY: Float = -1f
        private set
    override val touchBloom: Float get() = lensProgress

    var onVisualChanged: (() -> Unit)? = null
    var darkTheme: Boolean = false
    var motionEnabled: Boolean = true
    var hapticEnabled: Boolean = true
    /** Optional 3-layer ambient diffuse shadow (set on dock only when drawn outside HieProgressiveBlurFrame). */
    var shadowPreset: HieGlassShadowPreset = HieGlassShadowPreset.NONE
    /** Specular rim width in dp (`0.6f` for HyperOS subtle hairline, `1.2f` default Liquid Glass). */
    var rimWidthDp: Float = 1.2f
        set(value) {
            val v = value.coerceIn(0.4f, 3f)
            if (field != v) {
                field = v
                rimPaint.strokeWidth = v * density
                invalidate()
            }
        }
    /** When true in vertical side-rail mode, scroll-driven auto-hide is suppressed so the rail stays pinned. */
    var keepSideRailVisible: Boolean = true

    private var selectedIndex = 0
    private var dragging = false
    private var frameActive = false
    private var lastNanos = 0L
    private var lastTickIdx = 0
    private var dockVisible = true
    private var cachedGradW = -1f
    private var cachedGradH = -1f
    private var cachedGradDark: Boolean? = null
    private var fillGrad: LinearGradient? = null
    private var rimGrad: LinearGradient? = null

    private fun startLoop() {
        if (!frameActive) {
            frameActive = true
            lastNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun setVertical(vertical: Boolean) {
        if (verticalMode == vertical) return
        verticalMode = vertical
        animate().cancel()
        translationX = 0f
        translationY = 0f
        if (vertical && keepSideRailVisible) {
            dockVisible = true
            alpha = 1f
        }
        invalidate()
        onVisualChanged?.invoke()
    }

    fun setSelectedTab(index: Int, animate: Boolean = true) {
        val clamped = index.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        selectedIndex = clamped
        if (animate && motionEnabled) {
            posSpring.retarget(clamped.toFloat(), preserveVelocity = true, nextSpring = HieSpring.SNAPPY)
            startLoop()
        } else {
            posSpring.snap(clamped.toFloat())
            invalidate()
        }
    }

    fun setDockVisible(show: Boolean, animate: Boolean = true, fromScroll: Boolean = false) {
        val effectiveShow = if (fromScroll && verticalMode && keepSideRailVisible) true else show
        if (dockVisible == effectiveShow) return
        dockVisible = effectiveShow
        val axisSize = (if (verticalMode) width else height).takeIf { it > 0 }?.toFloat() ?: (62f * density)
        val hideOffset = axisSize + 26f * density
        val targetX = if (verticalMode && !effectiveShow) -hideOffset else 0f
        val targetY = if (!verticalMode && !effectiveShow) hideOffset else 0f
        val targetAlpha = if (effectiveShow) 1f else 0f
        animate().cancel()
        if (animate && motionEnabled) {
            animate().translationX(targetX).translationY(targetY).alpha(targetAlpha)
                .setDuration(if (effectiveShow) 300L else 220L)
                .setInterpolator(if (effectiveShow) HieCurves.EASE_SOFT_GLASS else HieCurves.EASE_HYPER_EXIT)
                .setUpdateListener { onVisualChanged?.invoke() }
                .start()
        } else {
            translationX = targetX
            translationY = targetY
            alpha = targetAlpha
            onVisualChanged?.invoke()
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        val dt = if (lastNanos == 0L) 0.016f else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
        lastNanos = frameTimeNanos
        val a = posSpring.step(dt, posEps = 0.003f, velEps = 0.01f)
        val b = lensSpring.step(dt, posEps = 0.004f, velEps = 0.01f)
        invalidate()
        onVisualChanged?.invoke()
        if (a || b) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            frameActive = false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val axisSpan = if (verticalMode) height else width
        if (items.isEmpty() || axisSpan <= 0) return false
        val pad = 5f * density
        val slotLen = (axisSpan - pad * 2f) / items.size
        val pointerAxis = if (verticalMode) event.y else event.x
        val localIdx = ((pointerAxis - pad) / slotLen).toInt().coerceIn(0, items.lastIndex)
        val floatPos = ((pointerAxis - pad) / slotLen - 0.5f).coerceIn(0f, items.lastIndex.toFloat())
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                touchLocalX = event.x
                touchLocalY = event.y
                lastTickIdx = localIdx
                parent?.requestDisallowInterceptTouchEvent(true)
                posSpring.retarget(floatPos, preserveVelocity = true, nextSpring = HieSpring.INTERACTIVE_TRACK)
                lensSpring.retarget(1f, preserveVelocity = true, nextSpring = HieSpring.LIQUID_LENS)
                startLoop()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    touchLocalX = event.x
                    touchLocalY = event.y
                    posSpring.retarget(floatPos, preserveVelocity = true, nextSpring = HieSpring.INTERACTIVE_TRACK)
                    if (localIdx != lastTickIdx) {
                        lastTickIdx = localIdx
                        HieHooks.triggerHaptic(this, hapticEnabled)
                        HieHooks.playSound(HieHooks.SoundCue.TICK, 0.7f)
                    }
                    startLoop()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                lensSpring.retarget(0f, preserveVelocity = true, nextSpring = HieSpring.LIQUID_LENS)
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (localIdx == selectedIndex) {
                        onReselect?.invoke(localIdx)
                    } else {
                        selectedIndex = localIdx
                        onSelect(localIdx)
                        HieHooks.playSound(HieHooks.SoundCue.TAP, 0.8f)
                    }
                }
                posSpring.retarget(selectedIndex.toFloat(), preserveVelocity = true, nextSpring = HieSpring.SNAPPY)
                startLoop()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        if (items.isEmpty() || width <= 0 || height <= 0) return
        val pal = HiePalette.of(darkTheme)
        val wF = width.toFloat()
        val hF = height.toFloat()
        val r = minOf(wF, hF) / 2f
        bounds.set(0.6f * density, 0.6f * density, wF - 0.6f * density, hF - 0.6f * density)

        if (cachedPathW != wF || cachedPathH != hF) {
            cachedPathW = wF
            cachedPathH = hF
            HieGeometryKit.buildSquirclePath(bounds, r, cachedDockPath, smoothness = 0.6f)
        }
        if (shadowPreset.hasVisibleShadow) {
            diffuseShadowPainter.draw(canvas, bounds, r, density, shadowPreset, darkTheme)
        }

        if (cachedGradW != wF || cachedGradH != hF || cachedGradDark != darkTheme) {
            cachedGradW = wF
            cachedGradH = hF
            cachedGradDark = darkTheme
            fillGrad = LinearGradient(
                0f, 0f, 0f, hF,
                intArrayOf(pal.glassFillTop, pal.glassFillMid, pal.glassFillBot),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            // Directional dual-cap Fresnel specular rim (bright top-left + subtle bottom-right caustic)
            val rimWaist = if (darkTheme) 0x18FFFFFF else 0x38FFFFFF
            rimGrad = LinearGradient(
                0f, 0f, wF, hF,
                intArrayOf(pal.specularRimTop, rimWaist, rimWaist, pal.specularRimBot),
                floatArrayOf(0f, 0.42f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        fillPaint.shader = fillGrad
        canvas.drawPath(cachedDockPath, fillPaint)
        fillPaint.shader = null

        val pad = 5f * density
        val lp = lensProgress
        val stretch = (abs(posSpring.velocity) * 0.045f + lp * 0.06f).coerceIn(0f, 0.14f)
        if (verticalMode) {
            val slotH = (hF - pad * 2f) / items.size
            val pCy = pad + (posSpring.value + 0.5f) * slotH
            val halfPw = ((wF - pad * 2f) * 0.5f) * (1f + lp * 0.08f)
            val halfPh = (slotH * 0.5f) * (1f + stretch)
            pillRect.set(wF / 2f - halfPw, pCy - halfPh, wF / 2f + halfPw, pCy + halfPh)
        } else {
            val slotW = (wF - pad * 2f) / items.size
            val pCx = pad + (posSpring.value + 0.5f) * slotW
            val halfPw = (slotW * 0.5f) * (1f + stretch)
            val halfPh = ((hF - pad * 2f) * 0.5f) * (1f + lp * 0.09f)
            pillRect.set(pCx - halfPw, hF / 2f - halfPh, pCx + halfPw, hF / 2f + halfPh)
        }
        indicatorRectLocal.set(pillRect)

        // Cached pill Path translated in draw phase (TeakSlidingChipRow zero-alloc pattern)
        val pw = pillRect.width()
        val ph = pillRect.height()
        if (abs(pw - cachedPillW) > 0.25f || abs(ph - cachedPillH) > 0.25f) {
            cachedPillW = pw
            cachedPillH = ph
            val pr = minOf(pw, ph) / 2f
            val localRect = RectF(0f, 0f, pw, ph)
            HieGeometryKit.buildSquirclePath(localRect, pr, cachedPillPath, smoothness = 0.6f)
        }
        pillPaint.color = if (darkTheme) (0x2EFFFFFF) else (0xCCFFFFFF.toInt())
        canvas.save()
        canvas.translate(pillRect.left, pillRect.top)
        canvas.drawPath(cachedPillPath, pillPaint)
        canvas.restore()

        items.forEachIndexed { idx, item ->
            val active = (1f - abs(posSpring.value - idx)).coerceIn(0f, 1f)
            val col = if (active > 0.45f) pal.accent else pal.sub
            iconPaint.color = col
            textPaint.color = col
            if (verticalMode) {
                val slotH = (hF - pad * 2f) / items.size
                val cy = pad + (idx + 0.5f) * slotH
                item.iconDrawer(canvas, wF * 0.5f, cy - 5.5f * density, 17f * density, iconPaint)
                canvas.drawText(item.label, wF * 0.5f, cy + 14.5f * density, textPaint)
            } else {
                val slotW = (wF - pad * 2f) / items.size
                val cx = pad + (idx + 0.5f) * slotW
                item.iconDrawer(canvas, cx, hF * 0.37f, 19f * density, iconPaint)
                canvas.drawText(item.label, cx, hF * 0.78f, textPaint)
            }
        }

        rimPaint.shader = rimGrad
        canvas.drawPath(cachedDockPath, rimPaint)
        rimPaint.shader = null
    }

    override fun onDetachedFromWindow() {
        frameActive = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }
}

/**
 * Scroll-driven dock collapse accumulator (bdFun / Deadliner `MainDockScrollStateHolder.kt`).
 * Only accumulates user-initiated consumed vertical scroll deltas, resets immediately on
 * direction reversal, and enforces a crisp `6dp` hysteresis threshold.
 */
class HieDockScrollCollapseAccumulator(
    private val thresholdPx: Float,
) {
    var travelPx: Float = 0f
        private set
    var collapsed: Boolean = false
        private set

    /** @return true if [collapsed] state changed. */
    fun onConsumedScroll(dyPx: Float, fromUserInput: Boolean = true): Boolean {
        if (!fromUserInput || dyPx == 0f) return false
        if (travelPx * dyPx < 0f) travelPx = 0f
        travelPx = (travelPx + dyPx).coerceIn(-thresholdPx, thresholdPx)
        val next = when {
            travelPx >= thresholdPx -> true
            travelPx <= -thresholdPx -> false
            else -> collapsed
        }
        val changed = next != collapsed
        collapsed = next
        return changed
    }

    fun reset() {
        travelPx = 0f
        collapsed = false
    }
}
