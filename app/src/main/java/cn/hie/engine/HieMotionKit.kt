package cn.hie.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Tactile spring press scale that never consumes touch events.
 */
@SuppressLint("ClickableViewAccessibility")
fun View.hieAttachPressSpring(motionProvider: () -> Boolean = { true }) {
    setOnTouchListener { v, event ->
        if (!motionProvider()) return@setOnTouchListener false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate().scaleX(0.972f).scaleY(0.972f).setDuration(90L).setInterpolator(HieCurves.EASE_IOS).start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate().scaleX(1f).scaleY(1f).setDuration(190L).setInterpolator(HieCurves.EASE_SPRING_CURVE).start()
            }
        }
        false
    }
}

/**
 * Apple Face ID-inspired animated emerald circle + checkmark view.
 * Phase 1 (0.00..0.44): circular ring sweeps -90deg -> +270deg with subtle fill.
 * Phase 2 (0.34..0.78): single checkmark stroke draws smoothly via [PathMeasure].
 * Phase 3 (0.70..1.00): micro-spring pop + single outward pulse ring + optional CONFIRM haptic.
 */
class HieFaceIdCheckmarkView(context: Context) : View(context), Choreographer.FrameCallback {
    private val density = resources.displayMetrics.density
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.6f * density
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 4.4f * density
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val arcRect = RectF()
    private val checkPath = Path()
    private val drawCheckPath = Path()
    private val pathMeasure = PathMeasure()
    private var checkLen = 0f

    var accentColor: Int = 0xFF30D158.toInt()
    var darkMode: Boolean = false
    var hapticEnabled: Boolean = true
    var progress: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    private var playing = false
    private var startNanos = 0L
    private var confirmFired = false

    fun play(durationSec: Float = 0.80f) {
        confirmFired = false
        startNanos = 0L
        progress = 0f
        playDurationSec = durationSec.coerceAtLeast(0.2f)
        if (!playing) {
            playing = true
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private var playDurationSec = 0.80f

    override fun doFrame(frameTimeNanos: Long) {
        if (!playing) return
        if (startNanos == 0L) startNanos = frameTimeNanos
        val elapsed = (frameTimeNanos - startNanos) / 1_000_000_000f
        progress = (elapsed / playDurationSec).coerceIn(0f, 1f)
        if (!confirmFired && elapsed >= 0.56f * (playDurationSec / 0.80f)) {
            confirmFired = true
            HieHooks.triggerHaptic(this, hapticEnabled, confirm = true)
            HieHooks.playSound(HieHooks.SoundCue.CONFIRM, 0.9f)
        }
        if (progress < 1f) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            playing = false
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h).toFloat()
        val inset = 7f * density
        val left = (w - size) / 2f + inset
        val top = (h - size) / 2f + inset
        arcRect.set(left, top, left + size - inset * 2f, top + size - inset * 2f)

        val x0 = arcRect.left + arcRect.width() * 0.255f
        val y0 = arcRect.top + arcRect.height() * 0.515f
        val x1 = arcRect.left + arcRect.width() * 0.425f
        val y1 = arcRect.top + arcRect.height() * 0.685f
        val x2 = arcRect.left + arcRect.width() * 0.755f
        val y2 = arcRect.top + arcRect.height() * 0.340f
        checkPath.rewind()
        checkPath.moveTo(x0, y0)
        checkPath.lineTo(x1, y1)
        checkPath.lineTo(x2, y2)
        pathMeasure.setPath(checkPath, false)
        checkLen = pathMeasure.length
    }

    private fun easeOutCubic(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).pow(3)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val rgb = accentColor and 0x00FFFFFF
        val cx = width / 2f
        val cy = height / 2f
        val baseR = arcRect.width() / 2f

        val ringT = easeOutCubic(progress / 0.44f)
        val checkT = easeOutCubic((progress - 0.34f) / 0.44f)
        val popT = ((progress - 0.70f) / 0.30f).coerceIn(0f, 1f)
        val scale = if (popT > 0f) 1f + sin(popT * PI.toFloat()) * 0.085f else 1f

        if (popT > 0f && popT < 1f) {
            val pulseAlpha = ((1f - popT) * 0.38f * 255f).toInt().coerceIn(0, 255)
            haloPaint.color = (pulseAlpha shl 24) or rgb
            haloPaint.strokeWidth = (2.8f - 1.6f * popT) * density
            canvas.drawCircle(cx, cy, baseR + popT * 10f * density, haloPaint)
        }

        canvas.save()
        canvas.scale(scale, scale, cx, cy)
        if (ringT > 0f) {
            val fillAlpha = ((if (darkMode) 0x28 else 0x1A) * ringT).toInt().coerceIn(0, 255)
            fillPaint.color = (fillAlpha shl 24) or rgb
            canvas.drawCircle(cx, cy, baseR, fillPaint)
        }
        ringPaint.color = ((if (darkMode) 0x2E else 0x22) shl 24) or rgb
        canvas.drawCircle(cx, cy, baseR, ringPaint)
        if (ringT > 0f) {
            ringPaint.color = accentColor
            canvas.drawArc(arcRect, -90f, 360f * ringT, false, ringPaint)
        }
        if (checkT > 0f && checkLen > 0f) {
            drawCheckPath.rewind()
            pathMeasure.getSegment(0f, checkLen * checkT, drawCheckPath, true)
            checkPaint.color = accentColor
            canvas.drawPath(drawCheckPath, checkPaint)
        }
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        playing = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }
}


/**
 * Zero-allocation 7-stop DST_IN atmospheric bottom dissolve helper.
 * Melts hero sky/banner backgrounds smoothly into the underlying page gradient
 * without a hard horizontal cut (works identically in Light and Dark themes).
 */
class HieAtmosphericFadeHelper {
    private val fadePaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val fadeGrad = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xDEFFFFFF.toInt(),
            0x99FFFFFF.toInt(),
            0x45FFFFFF.toInt(),
            0x14FFFFFF.toInt(),
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.48f, 0.64f, 0.77f, 0.88f, 0.95f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fadeMatrix = Matrix()

    /**
     * Wraps [drawBackdrop] in an isolated layer and smoothly dissolves its bottom half to transparent,
     * leaving any foreground elements drawn after this call crisp and unclipped.
     */
    inline fun drawWithBottomFade(canvas: Canvas, width: Float, height: Float, drawBackdrop: () -> Unit) {
        if (width <= 0f || height <= 0f) return
        val layer = canvas.saveLayer(0f, 0f, width, height, null)
        drawBackdrop()
        applyFadeMask(canvas, width, height)
        canvas.restoreToCount(layer)
    }

    fun applyFadeMask(canvas: Canvas, width: Float, height: Float) {
        fadeMatrix.setScale(1f, height)
        fadeGrad.setLocalMatrix(fadeMatrix)
        fadePaint.shader = fadeGrad
        canvas.drawRect(0f, 0f, width, height, fadePaint)
    }
}

/**
 * Production-hardened Android Edge-to-Edge Dialog/Sheet Window helper (API 26–35+).
 * Call in Dialog `init` AND again immediately after `super.show()` so Android never
 * resets transparent system bars, cutout layout, or contrast enforcement.
 */
object HieEdgeToEdgeWindow {
    fun apply(window: Window?, darkTheme: Boolean) {
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
            @Suppress("DEPRECATION")
            statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 29) {
                isStatusBarContrastEnforced = false
                isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= 28) {
                attributes = attributes.apply {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 30) {
                setDecorFitsSystemWindows(false)
                insetsController?.setSystemBarsAppearance(
                    if (darkTheme) 0 else (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS),
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
            } else {
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        or (if (!darkTheme && Build.VERSION.SDK_INT >= 23) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0)
                        or (if (!darkTheme && Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
                )
            }
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }
}
