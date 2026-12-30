package com.huanchengfly.tieba.post.ui.common.hie

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import cn.hie.engine.HieGeometryKit
import cn.hie.engine.HieScale203
import com.huanchengfly.tieba.post.ui.common.isTranslucentTheme
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.ramcosta.composedestinations.scope.DestinationScope
import com.ramcosta.composedestinations.spec.DestinationSpec
import com.ramcosta.composedestinations.spec.DestinationStyle
import com.ramcosta.composedestinations.spec.DestinationStyleBottomSheet
import com.ramcosta.composedestinations.spec.NavGraphSpec
import com.ramcosta.composedestinations.spec.Route

/**
 * Screen-space bounds and corner radius of a tapped card/button used to drive
 * HIE v1.5.0 One-Shot ("一镜到底") container-transform transitions.
 */
data class HieOneShotOrigin(
    val rectInWindow: Rect,
    val cornerRadiusPx: Float,
    val capturedAtMs: Long,
)

/**
 * Lightweight, lock-protected registry mapping Compose Navigation back-stack entry IDs
 * to their clicked source card bounds for One-Shot expand & reverse collapse morphs.
 */
object HieOneShotMorphRegistry {
    private const val MAX_ORIGIN_AGE_MS = 650L
    private const val MAX_STORED_ENTRIES = 24

    private val lock = Any()
    private var pendingOrigin: HieOneShotOrigin? = null
    private val entryOrigins = object : LinkedHashMap<String, HieOneShotOrigin>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, HieOneShotOrigin>?): Boolean {
            return size > MAX_STORED_ENTRIES
        }
    }

    fun captureOrigin(
        rectInWindow: Rect,
        cornerRadiusPx: Float,
        nowMs: Long = SystemClock.uptimeMillis(),
    ) {
        if (rectInWindow.width < 20f || rectInWindow.height < 20f) return
        synchronized(lock) {
            pendingOrigin = HieOneShotOrigin(
                rectInWindow = rectInWindow,
                cornerRadiusPx = cornerRadiusPx.coerceAtLeast(0f),
                capturedAtMs = nowMs,
            )
        }
    }

    fun peekFreshPending(nowMs: Long = SystemClock.uptimeMillis()): HieOneShotOrigin? {
        synchronized(lock) {
            val candidate = pendingOrigin ?: return null
            if (nowMs - candidate.capturedAtMs > MAX_ORIGIN_AGE_MS) {
                pendingOrigin = null
                return null
            }
            return candidate
        }
    }

    /**
     * Binds the freshest pending origin (if any) to [entryId], or returns the
     * origin already bound to [entryId] so reverse pop collapses back to the same card.
     */
    fun bindEntry(
        entryId: String,
        nowMs: Long = SystemClock.uptimeMillis(),
    ): HieOneShotOrigin? {
        synchronized(lock) {
            entryOrigins[entryId]?.let { return it }
            val candidate = pendingOrigin ?: return null
            pendingOrigin = null
            if (nowMs - candidate.capturedAtMs > MAX_ORIGIN_AGE_MS) {
                return null
            }
            entryOrigins[entryId] = candidate
            return candidate
        }
    }

    fun originForEntry(entryId: String): HieOneShotOrigin? = synchronized(lock) {
        entryOrigins[entryId]
    }

    fun clearForTest() = synchronized(lock) {
        pendingOrigin = null
        entryOrigins.clear()
    }
}

/**
 * Non-snapshot bounds holder so tracking card geometry during fast LazyColumn scrolling
 * allocates zero Compose state invalidations or recompositions.
 */
class HieMorphBoundsHolder {
    var rectInWindow: Rect = Rect.Zero
}

/**
 * Records a composable's window bounds into [holder] without triggering recomposition.
 */
fun Modifier.trackHieMorphBounds(holder: HieMorphBoundsHolder): Modifier =
    onGloballyPositioned { coords ->
        val pos = coords.positionInWindow()
        val size = coords.size.toSize()
        if (size.width > 0f && size.height > 0f) {
            holder.rectInWindow = Rect(pos, size)
        }
    }

/**
 * Helper to capture [holder]'s latest window bounds with [cornerRadiusDp] right before navigating.
 */
@Composable
fun rememberHieMorphCapture(
    holder: HieMorphBoundsHolder,
    cornerRadius: Dp = 18.dp,
): () -> Unit {
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    return remember(holder, radiusPx) {
        {
            if (holder.rectInWindow.width > 0f && holder.rectInWindow.height > 0f) {
                HieOneShotMorphRegistry.captureOrigin(
                    rectInWindow = holder.rectInWindow,
                    cornerRadiusPx = radiusPx,
                )
            }
        }
    }
}

/**
 * Wraps a Compose Destinations [NavGraphSpec] so every full-screen destination renders inside
 * [HieOneShotDestinationContainer] (opaque theme surface + HIE v1.5.0 Scale203 One-Shot morph).
 * Dialogs and bottom sheets pass through untouched.
 */
fun wrapNavGraphWithHieOneShot(delegate: NavGraphSpec): NavGraphSpec {
    val wrappedByRoute = LinkedHashMap<String, DestinationSpec<*>>(delegate.destinationsByRoute.size)
    for ((route, dest) in delegate.destinationsByRoute) {
        val skipWrap = dest.style is DestinationStyle.Dialog ||
            dest.style is DestinationStyleBottomSheet
        wrappedByRoute[route] = if (skipWrap) {
            dest
        } else {
            wrapDestination(dest, isStartRoute = dest.route == delegate.startRoute.route)
        }
    }
    return object : NavGraphSpec by delegate {
        override val destinationsByRoute: Map<String, DestinationSpec<*>> = wrappedByRoute
        override val nestedNavGraphs: List<NavGraphSpec> =
            delegate.nestedNavGraphs.map(::wrapNavGraphWithHieOneShot)
    }
}

private fun <T> wrapDestination(
    delegate: DestinationSpec<T>,
    isStartRoute: Boolean,
): DestinationSpec<T> = object : DestinationSpec<T> by delegate {
    @Composable
    override fun DestinationScope<T>.Content() {
        val animScope = this as? AnimatedVisibilityScope
        if (animScope != null) {
            HieOneShotDestinationContainer(
                entryId = navBackStackEntry.id,
                animatedVisibilityScope = animScope,
                isStartRoute = isStartRoute,
            ) {
                with(delegate) { Content() }
            }
        } else {
            with(delegate) { Content() }
        }
    }
}

/**
 * Pure draw-phase container geometry for a frame of the HIE Scale203 One-Shot morph.
 */
internal data class HieMorphFrame(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float,
    val contentScale: Float,
    val clipWidthPx: Float,
    val clipHeightPx: Float,
    val clipCornerRadiusPx: Float,
)

internal fun computeHieOneShotFrame(
    originRect: Rect,
    originCornerPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    screenCornerPx: Float,
    rawProgress: Float,
): HieMorphFrame {
    val w = containerWidthPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val h = containerHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val p = rawProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f

    val minW = minOf(32f, w)
    val minH = minOf(32f, h)
    val ow = originRect.width.takeIf { it.isFinite() }?.coerceIn(minW, w) ?: w
    val oh = originRect.height.takeIf { it.isFinite() }?.coerceIn(minH, h) ?: h
    val minL = -ow * 0.5f
    val maxL = maxOf(minL, w - ow * 0.5f)
    val minT = -oh * 0.5f
    val maxT = maxOf(minT, h - oh * 0.5f)
    val ol = originRect.left.takeIf { it.isFinite() }?.coerceIn(minL, maxL) ?: 0f
    val ot = originRect.top.takeIf { it.isFinite() }?.coerceIn(minT, maxT) ?: 0f

    val wP = HieScale203.widthProgress(p).coerceIn(0f, 1f)
    val hP = HieScale203.heightProgress(p).coerceIn(0f, 1f)
    val cxP = HieScale203.horizontalCenter(p).coerceIn(0f, 1f)
    val yP = p

    val curW = lerp(ow, w, wP).coerceIn(1f, w)
    val curH = lerp(oh, h, hP).coerceIn(1f, h)
    val curCx = lerp(ol + ow * 0.5f, w * 0.5f, cxP)
    val curCy = lerp(ot + oh * 0.5f, h * 0.5f, yP)
    val curL = curCx - curW * 0.5f
    val curT = curCy - curH * 0.5f
    val safeOriginCorner = originCornerPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeScreenCorner = screenCornerPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val curRadius = lerp(safeOriginCorner, safeScreenCorner, p).coerceAtLeast(0f)

    // Uniform scale keeps text/media aspect ratio undistorted while exact-clipping height/width.
    val contentScale = maxOf(curW / w, curH / h).coerceIn(0.05f, 1f)
    return HieMorphFrame(
        leftPx = curL,
        topPx = curT,
        widthPx = curW,
        heightPx = curH,
        cornerRadiusPx = curRadius,
        contentScale = contentScale,
        clipWidthPx = (curW / contentScale).coerceIn(1f, w),
        clipHeightPx = (curH / contentScale).coerceIn(1f, h),
        clipCornerRadiusPx = (curRadius / contentScale).coerceAtLeast(0f),
    )
}

private class HieMorphClipShape(
    private val widthPx: Float,
    private val heightPx: Float,
    private val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val maxW = size.width.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
        val maxH = size.height.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
        val w = widthPx.takeIf { it.isFinite() }?.coerceIn(1f, maxW) ?: maxW
        val h = heightPx.takeIf { it.isFinite() }?.coerceIn(1f, maxH) ?: maxH
        val r = cornerRadiusPx.takeIf { it.isFinite() }?.coerceIn(0f, minOf(w, h) * 0.5f) ?: 0f
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                cornerRadius = CornerRadius(r, r),
            )
        )
    }
}

/**
 * Full-screen destination wrapper providing:
 * 1. Guaranteed opaque page background (fixes transparent bleed-through during transitions when
 *    individual pages pass `backgroundColor = Color.Transparent` to `MyScaffold`/`SettingsScaffold`).
 * 2. True HIE v1.5.0 `Scale203` One-Shot ("一镜到底") container morph from the tapped card's
 *    exact window bounds to full screen (and reverse collapse on Back), running purely in the
 *    graphics/draw phase with zero overhead once settled.
 */
@Composable
fun HieOneShotDestinationContainer(
    entryId: String,
    animatedVisibilityScope: AnimatedVisibilityScope,
    isStartRoute: Boolean,
    content: @Composable () -> Unit,
) {
    val origin = remember(entryId, isStartRoute) {
        if (isStartRoute) null else HieOneShotMorphRegistry.bindEntry(entryId)
    }
    val transition = animatedVisibilityScope.transition
    val isTransitioning = transition.currentState != transition.targetState
    val translucent = isTranslucentTheme()
    val themeBg = ExtendedTheme.colors.background
    val isDark = ExtendedTheme.colors.text.luminance() > 0.5f

    val pageBackground = when {
        !translucent -> themeBg.copy(alpha = 1f)
        isTransitioning -> themeBg.copy(alpha = 0.88f)
        else -> Color.Transparent
    }

    if (origin == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground),
        ) {
            content()
        }
        return
    }

    val morphProgressState = transition.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.Visible) {
                HieSpringSpecs.OneShotExpandFloat
            } else {
                HieSpringSpecs.OneShotCollapseFloat
            }
        },
        label = "hieOneShotMorphProgress",
    ) { state ->
        if (state == EnterExitState.Visible) 1f else 0f
    }

    val view = LocalView.current
    val screenCornerPx = remember(view) {
        runCatching { HieGeometryKit.resolveScreenCornerRadiusPx(view) }.getOrDefault(0f)
    }
    val containerOriginHolder = remember { HieMorphBoundsHolder() }
    val isClosing = transition.targetState == EnterExitState.PostExit
    val isVisibleRest = !isTransitioning && transition.currentState == EnterExitState.Visible

    Box(
        modifier = Modifier
            .fillMaxSize()
            .trackHieMorphBounds(containerOriginHolder)
            .drawWithContent {
                if (!size.width.isFinite() || !size.height.isFinite() || size.width < 2f || size.height < 2f) {
                    drawContent()
                    return@drawWithContent
                }
                val rawP = morphProgressState.value
                val settled = isVisibleRest && rawP >= 0.999f
                if (!settled) {
                    val p = rawP.coerceIn(0f, 1f)
                    // Subtle atmospheric scrim during mid-flight expand/collapse.
                    val scrimAlpha = (0.16f * p * (1f - p) * 4f).coerceIn(0f, 0.2f)
                    if (scrimAlpha > 0.004f) {
                        drawRect(Color.Black.copy(alpha = scrimAlpha))
                    }
                }
                drawContent()
                if (!settled) {
                    val p = rawP.coerceIn(0f, 1f)
                    val rimWeight = (1f - p).coerceIn(0f, 1f)
                    if (rimWeight > 0.02f) {
                        val offset = containerOriginHolder.rectInWindow.topLeft
                        val localOrigin = origin.rectInWindow.translate(-offset.x, -offset.y)
                        val frame = computeHieOneShotFrame(
                            originRect = localOrigin,
                            originCornerPx = origin.cornerRadiusPx,
                            containerWidthPx = size.width,
                            containerHeightPx = size.height,
                            screenCornerPx = screenCornerPx,
                            rawProgress = p,
                        )
                        val rimColor = if (isDark) {
                            Color.White.copy(alpha = (0.24f * rimWeight).coerceIn(0f, 1f))
                        } else {
                            Color.Black.copy(alpha = (0.08f * rimWeight).coerceIn(0f, 1f))
                        }
                        drawRoundRect(
                            color = rimColor,
                            topLeft = Offset(frame.leftPx, frame.topPx),
                            size = Size(frame.widthPx, frame.heightPx),
                            cornerRadius = CornerRadius(frame.cornerRadiusPx, frame.cornerRadiusPx),
                            style = Stroke(width = 0.75.dp.toPx()),
                        )
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rawP = morphProgressState.value
                    val settled = isVisibleRest && rawP >= 0.999f
                    if (settled || !size.width.isFinite() || !size.height.isFinite() || size.width < 2f || size.height < 2f) {
                        clip = false
                        alpha = 1f
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = 0f
                        return@graphicsLayer
                    }
                    val offset = containerOriginHolder.rectInWindow.topLeft
                    val localOrigin = origin.rectInWindow.translate(-offset.x, -offset.y)
                    val frame = computeHieOneShotFrame(
                        originRect = localOrigin,
                        originCornerPx = origin.cornerRadiusPx,
                        containerWidthPx = size.width,
                        containerHeightPx = size.height,
                        screenCornerPx = screenCornerPx,
                        rawProgress = rawP,
                    )
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = frame.contentScale
                    scaleY = frame.contentScale
                    translationX = frame.leftPx
                    translationY = frame.topPx
                    clip = true
                    shape = HieMorphClipShape(
                        widthPx = frame.clipWidthPx,
                        heightPx = frame.clipHeightPx,
                        cornerRadiusPx = frame.clipCornerRadiusPx,
                    )
                    // Expanding page is ALWAYS 100% opaque (never transparent!);
                    // collapsing page melts seamlessly into the underlying card in its final 22%.
                    alpha = if (isClosing) {
                        (rawP / 0.22f).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                }
                .background(pageBackground),
        ) {
            content()
        }
    }
}
