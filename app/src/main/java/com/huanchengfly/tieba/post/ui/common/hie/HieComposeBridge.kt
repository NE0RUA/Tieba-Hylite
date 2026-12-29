package com.huanchengfly.tieba.post.ui.common.hie

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cn.hie.engine.HieHyperMixTint
import cn.hie.engine.HieRenderTier
import cn.hie.engine.HieScale203
import cn.hie.engine.HieSpring
import cn.hie.engine.compose.HieTextFoldEasing
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Converts an HIE physics spring token directly into a Compose [SpringSpec]
 * using the exact analytical damping ratio and stiffness (omega0^2).
 */
fun <T> HieSpring.toComposeSpringSpec(
    visibilityThreshold: T? = null,
): SpringSpec<T> = spring(
    dampingRatio = dampingRatio,
    stiffness = stiffness,
    visibilityThreshold = visibilityThreshold,
)

/**
 * Pre-allocated [SpringSpec] singletons derived from HIE v1.5.0 presets so
 * composables reuse cached specs without allocating per recomposition.
 */
object HieSpringSpecs {
    val OneShotExpandFloat: SpringSpec<Float> =
        HieSpring.ONE_SHOT_EXPAND.toComposeSpringSpec()
    val OneShotCollapseFloat: SpringSpec<Float> =
        HieSpring.ONE_SHOT_COLLAPSE.toComposeSpringSpec()
    val OneShotFastSettleFloat: SpringSpec<Float> =
        HieSpring.ONE_SHOT_FAST_SETTLE.toComposeSpringSpec()
    val OneShotExpandOffset: SpringSpec<IntOffset> =
        HieSpring.ONE_SHOT_EXPAND.toComposeSpringSpec(IntOffset.VisibilityThreshold)
    val OneShotCollapseOffset: SpringSpec<IntOffset> =
        HieSpring.ONE_SHOT_COLLAPSE.toComposeSpringSpec(IntOffset.VisibilityThreshold)
    val SmoothFloat: SpringSpec<Float> =
        HieSpring.SMOOTH.toComposeSpringSpec()
    val SmoothOffset: SpringSpec<IntOffset> =
        HieSpring.SMOOTH.toComposeSpringSpec(IntOffset.VisibilityThreshold)
    val SnappyFloat: SpringSpec<Float> =
        HieSpring.SNAPPY.toComposeSpringSpec()
    val LiquidLensFloat: SpringSpec<Float> =
        HieSpring.LIQUID_LENS.toComposeSpringSpec()
    val InteractiveTrackFloat: SpringSpec<Float> =
        HieSpring.INTERACTIVE_TRACK.toComposeSpringSpec()
    val BouncyFloat: SpringSpec<Float> =
        HieSpring.BOUNCY.toComposeSpringSpec()
    val RotationFloat: SpringSpec<Float> =
        HieSpring.ROTATION.toComposeSpringSpec()
    val RotationAlphaFloat: SpringSpec<Float> =
        HieSpring.ROTATION_ALPHA.toComposeSpringSpec()
    val DockStackFloat: SpringSpec<Float> =
        HieSpring.DOCK_STACK.toComposeSpringSpec()
    val SearchContentFloat: SpringSpec<Float> =
        HieSpring.SEARCH_CONTENT.toComposeSpringSpec()
    val SearchContentOffset: SpringSpec<IntOffset> =
        HieSpring.SEARCH_CONTENT.toComposeSpringSpec(IntOffset.VisibilityThreshold)
    val SearchTabBarFloat: SpringSpec<Float> =
        HieSpring.SEARCH_TAB_BAR.toComposeSpringSpec()
    val SearchTabBarOffset: SpringSpec<IntOffset> =
        HieSpring.SEARCH_TAB_BAR.toComposeSpringSpec(IntOffset.VisibilityThreshold)
}

/**
 * Compose [Easing] curves matching HIE v1.5.0 `HieCurves` & `HieScale203`.
 */
object HieComposeCurves {
    val EaseIos = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val EaseSoftGlass = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val EaseHyperExit = CubicBezierEasing(0.40f, 0f, 1f, 1f)
    val EaseSpringCurve = CubicBezierEasing(0.22f, 1.18f, 0.36f, 1.0f)
    val EaseTextFold: Easing = HieTextFoldEasing

    val Scale203Open = Easing { fraction ->
        HieScale203.windowOpenProgress(fraction * (HieScale203.WINDOW_OPEN_MS / 1000f))
    }

    val Scale203Close = Easing { fraction ->
        1f - HieScale203.windowCloseCenterRemaining(
            fraction * (HieScale203.WINDOW_CLOSE_MS / 1000f)
        ).coerceIn(0f, 1f)
    }

    val Scale203Fade = Easing { fraction ->
        HieScale203.criticallyDampedFade(fraction * (HieScale203.OPEN_MS / 1000f))
    }
}

/**
 * Single-pass HyperMix surface tinting helper wrapping `cn.hie.engine.HieHyperMixTint`.
 */
fun Color.applyHieHyperMixTint(primary: Color, alpha: Float): Color =
    Color(HieHyperMixTint.applyTint(toArgb(), primary.toArgb(), alpha))

@Composable
fun rememberHieRenderTier(performanceMode: Boolean): HieRenderTier =
    remember(performanceMode) {
        HieRenderTier.detect(effectsEnabled = !performanceMode)
    }

/**
 * Tactile draw-phase press spring derived from HIE's snappy preset.
 * Only mutates [graphicsLayer] scale so pressing never triggers relayout.
 */
fun Modifier.hiePressSpring(
    pressed: Boolean,
    pressedScale: Float = 0.972f,
    springSpec: SpringSpec<Float> = HieSpringSpecs.SnappyFloat,
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = springSpec,
        label = "hiePressSpringScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

private const val RIPPLE_PARTICLE_COUNT = 12
private val RippleAngles = FloatArray(RIPPLE_PARTICLE_COUNT) { i ->
    (i * (2.0 * PI / RIPPLE_PARTICLE_COUNT)).toFloat() + (if (i % 2 == 0) 0.08f else -0.06f)
}
private val RippleSpeeds = FloatArray(RIPPLE_PARTICLE_COUNT) { i ->
    if (i % 2 == 0) 1.0f else 0.72f
}
private val RippleRadiiDp = FloatArray(RIPPLE_PARTICLE_COUNT) { i ->
    if (i % 3 == 0) 2.2f else 1.55f
}

/**
 * Lightweight Compose celebration burst inspired by HIE v1.5.0 `HieLikeRippleView`.
 * Fires an expanding translucent halo + radial particle burst + bouncy icon pop
 * strictly when [active] transitions from `false` to `true`; zero work at rest.
 */
@Composable
fun HieLikeBurstIcon(
    active: Boolean,
    burstColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val popScale = remember { Animatable(1f) }
    val ripple = remember { Animatable(0f) }
    var wasActive by remember { mutableStateOf(active) }

    LaunchedEffect(active) {
        if (active && !wasActive) {
            wasActive = true
            ripple.snapTo(0f)
            popScale.snapTo(0.76f)
            kotlinx.coroutines.coroutineScope {
                launch {
                    popScale.animateTo(1.24f, animationSpec = HieSpringSpecs.InteractiveTrackFloat)
                    popScale.animateTo(1f, animationSpec = HieSpringSpecs.BouncyFloat)
                }
                launch {
                    ripple.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = HieComposeCurves.EaseSoftGlass,
                        ),
                    )
                }
            }
        } else if (!active && wasActive) {
            wasActive = false
            ripple.snapTo(0f)
            popScale.animateTo(1f, animationSpec = HieSpringSpecs.SnappyFloat)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.drawBehind {
            val p = ripple.value
            if (p <= 0f || p >= 1f) return@drawBehind
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxR = 22.dp.toPx()
            val fade = (1f - p) * (1f - p)
            drawCircle(
                color = burstColor.copy(alpha = 0.55f * fade),
                radius = maxR * (0.28f + 0.72f * p),
                center = center,
                style = Stroke(width = (1.6f * (1f - p) + 0.4f).dp.toPx(), cap = StrokeCap.Round),
            )
            val reach = maxR * (0.35f + 0.85f * p)
            for (i in 0 until RIPPLE_PARTICLE_COUNT) {
                val angle = RippleAngles[i]
                val dist = reach * RippleSpeeds[i]
                val px = center.x + cos(angle) * dist
                val py = center.y + sin(angle) * dist
                val dotAlpha = if (i % 2 == 0) 0.90f * fade else 0.55f * fade
                drawCircle(
                    color = burstColor.copy(alpha = dotAlpha),
                    radius = (RippleRadiiDp[i] * (1f - 0.55f * p)).dp.toPx(),
                    center = Offset(px, py),
                )
            }
        },
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = popScale.value
                scaleX = s
                scaleY = s
            },
        ) {
            content()
        }
    }
}
