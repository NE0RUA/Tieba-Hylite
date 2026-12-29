package cn.hie.engine.compose

import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cn.hie.engine.HieDockScrollCollapseAccumulator
import cn.hie.engine.HieScale203
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlin.math.max

/** Distance-scaled TextFold easing matching `bdFun` `TextFoldMotion.kt`. */
val HieTextFoldEasing = CubicBezierEasing(0.25f, 0.08f, 0.23f, 1f)

@Composable
fun rememberHieTextFoldProgress(
    expanded: Boolean,
    travelDp: Float = 160f,
    motionEnabled: Boolean = true,
): State<Float> {
    val dur = if (motionEnabled) HieScale203.textFoldDurationMs(travelDp, expanded) else 0
    return animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = dur, easing = HieTextFoldEasing),
        label = "hie_text_fold",
    )
}

/**
 * Trailing-edge 240dp progressive reveal blur modifier (ported from `bdFun` `RevealBlur.kt`).
 * Zero offscreen allocation at rest (`progress <= 0f` or `progress >= 1f`).
 */
fun Modifier.hieRevealBlur(
    revealTopPx: Float,
    progress: Float,
): Modifier = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || progress <= 0f || progress >= 1f) {
    this
} else composed {
    val layer = rememberGraphicsLayer()
    val trailPx = with(LocalDensity.current) { 240.dp.toPx() }
    val maxBlurPx = with(LocalDensity.current) { 6.dp.toPx() }
    drawWithContent {
        val blurStart = max(revealTopPx.coerceIn(0f, size.height), size.height - trailPx)
        val visibleTrail = (size.height - blurStart).coerceAtLeast(1f)
        if (blurStart > 0f) {
            clipRect(bottom = blurStart) {
                this@drawWithContent.drawContent()
            }
        }
        val radiusPx = maxBlurPx * (1f - progress)
        val pad = ceil(radiusPx * 3f).toInt().coerceAtLeast(0)
        layer.renderEffect = if (radiusPx > 0.25f) BlurEffect(radiusPx, radiusPx, TileMode.Decal) else null
        layer.record(
            size = IntSize(
                width = size.width.toInt().coerceAtLeast(1) + pad * 2,
                height = visibleTrail.toInt().coerceAtLeast(1) + pad * 2,
            ),
        ) {
            translate(left = pad.toFloat(), top = pad.toFloat() - blurStart) {
                clipRect(top = blurStart, bottom = blurStart + visibleTrail) {
                    this@drawWithContent.drawContent()
                }
            }
        }
        translate(left = -pad.toFloat(), top = blurStart - pad.toFloat()) {
            drawLayer(layer)
        }
    }
}

/**
 * Draw-phase single-translate tab strip modifier (ported from `bdFun` `MainTabMotion.kt`).
 * Shifts the entire tab strip ONCE in draw phase rather than modifying per-page `translationX`,
 * preventing per-frame invalidation of global glass sampling coordinates.
 */
fun Modifier.hieTabStripTranslate(
    settledPage: Int,
    position: Float,
    isRtl: Boolean = false,
): Modifier = drawWithContent {
    val dir = if (isRtl) -1f else 1f
    val dx = (settledPage - position) * size.width * dir
    translate(left = dx) {
        this@drawWithContent.drawContent()
    }
}

/**
 * Nested scroll connection feeding [HieDockScrollCollapseAccumulator] strictly from
 * `NestedScrollSource.UserInput` consumed vertical deltas (`6dp` hysteresis threshold).
 */
@Composable
fun rememberHieDockScrollConnection(
    thresholdDp: Float = 6f,
    onCollapsedChange: (Boolean) -> Unit,
): NestedScrollConnection {
    val thresholdPx = with(LocalDensity.current) { thresholdDp.dp.toPx() }
    val acc = remember(thresholdPx) { HieDockScrollCollapseAccumulator(thresholdPx) }
    return remember(acc, onCollapsedChange) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val fromUser = source == NestedScrollSource.UserInput
                if (acc.onConsumedScroll(-consumed.y, fromUserInput = fromUser)) {
                    onCollapsedChange(acc.collapsed)
                }
                return Offset.Zero
            }
        }
    }
}

/**
 * Thin `PredictiveBackHandler` bridge matching `bdFun` `OneTakeBackHandler.kt` (`0.80` preview scale).
 */
@Composable
fun HiePredictiveBackHandler(
    enabled: Boolean,
    onPreviewProgress: (Float) -> Unit,
    onCancelPreview: () -> Unit,
    onCommitBack: () -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { flow ->
        var committed = false
        try {
            flow.collect { event ->
                onPreviewProgress(event.progress.coerceIn(0f, 1f))
            }
            committed = true
            onCommitBack()
        } catch (_: CancellationException) {
            onCancelPreview()
        } finally {
            if (!committed) onCancelPreview()
        }
    }
}
