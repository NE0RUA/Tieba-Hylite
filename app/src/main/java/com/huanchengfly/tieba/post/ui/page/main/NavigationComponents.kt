package com.huanchengfly.tieba.post.ui.page.main

import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.LocalContentColor
import androidx.compose.material.MaterialTheme
import androidx.compose.material.NavigationRail
import androidx.compose.material.NavigationRailItem
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedColors
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.common.theme.compose.White
import com.huanchengfly.tieba.post.ui.utils.MainNavigationContentPosition
import com.huanchengfly.tieba.post.ui.widgets.compose.AccountNavIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.Avatar
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import kotlinx.collections.immutable.ImmutableList
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import top.yukonga.miuix.kmp.blur.LayerBackdrop as MiuixLayerBackdrop
import com.huanchengfly.tieba.post.ui.widgets.compose.miuixRecipeGlass
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberGlassPerformanceMode
import com.huanchengfly.tieba.post.ui.widgets.compose.topGlassShadow
import androidx.compose.foundation.border
import com.huanchengfly.tieba.post.ui.common.glassTintColor
import com.huanchengfly.tieba.post.ui.common.advancedGlassTint
import com.huanchengfly.tieba.post.ui.common.glassContentColor
import com.huanchengfly.tieba.post.ui.common.isTranslucentTheme
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import cn.hie.engine.HieCurves
import cn.hie.engine.HieGlassShadowPreset
import com.huanchengfly.tieba.post.ui.common.G2Capsule
import com.huanchengfly.tieba.post.ui.common.LIQUID_GLASS_ENABLED
import com.huanchengfly.tieba.post.ui.common.hie.HieMorphBoundsHolder
import com.huanchengfly.tieba.post.ui.common.hie.HieSpringSpecs
import com.huanchengfly.tieba.post.ui.common.hie.rememberHieMorphCapture
import com.huanchengfly.tieba.post.ui.common.hie.trackHieMorphBounds

enum class LayoutType {
    HEADER, CONTENT
}

@Composable
fun PermanentNavigationDrawer(
    drawerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(modifier.fillMaxSize()) {
        drawerContent()
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

private val ActiveIndicatorHeight = 56.dp
private val ActiveIndicatorWidth = 240.dp

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun NavigationDrawerItem(
    label: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.medium,
    backgroundColor: Color = Color.Transparent,
    selectedBackgroundColor: Color = MaterialTheme.colors.primary.copy(0.25f),
    itemColor: Color = MaterialTheme.colors.onSurface,
    selectedItemColor: Color = MaterialTheme.colors.primary,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .height(ActiveIndicatorHeight)
            .fillMaxWidth(),
        shape = shape,
        color = if (selected) selectedBackgroundColor else backgroundColor,
        interactionSource = interactionSource,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                val iconColor = if (selected) selectedItemColor else itemColor
                CompositionLocalProvider(LocalContentColor provides iconColor, content = icon)
                Spacer(Modifier.width(12.dp))
            }
            Box(Modifier.weight(1f)) {
                val labelColor = if (selected) selectedItemColor else itemColor
                CompositionLocalProvider(LocalContentColor provides labelColor, content = label)
            }
            if (badge != null) {
                Spacer(Modifier.width(12.dp))
                val badgeColor = if (selected) selectedItemColor else itemColor
                CompositionLocalProvider(LocalContentColor provides badgeColor, content = badge)
            }
        }
    }
}

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
fun NavigationDrawerContent(
    currentPosition: Int,
    onChangePosition: (position: Int) -> Unit,
    onReselected: (position: Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    navigationContentPosition: MainNavigationContentPosition
) {
    PositionLayout(
        modifier = Modifier
            .width(ActiveIndicatorWidth)
            .background(ExtendedTheme.colors.bottomBar)
            .padding(16.dp),
        content = {
            Column(
                modifier = Modifier
                    .layoutId(LayoutType.HEADER)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp) // NavigationRailVerticalPadding
            ) {
                val account = LocalAccount.current
                if (account != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        AccountNavIcon(spacer = false, size = Sizes.Large)
                        Text(
                            text = account.nameShow ?: account.name,
                            style = MaterialTheme.typography.subtitle1,
                            color = ExtendedTheme.colors.text
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(
                            data = R.drawable.ic_launcher_new_round,
                            size = Sizes.Small,
                            contentDescription = stringResource(id = R.string.app_name)
                        )
                        Text(
                            text = stringResource(id = R.string.app_name).uppercase(),
                            style = MaterialTheme.typography.h6,
                            color = ExtendedTheme.colors.primary
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .layoutId(LayoutType.CONTENT)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                navigationItems.fastForEachIndexed { index, navigationItem ->
                    NavigationDrawerItem(
                        selected = index == currentPosition,
                        onClick = {
                            if (index == currentPosition) {
                                onReselected(index)
                            } else {
                                onChangePosition(index)
                            }
                        },
                        label = { Text(text = navigationItem.title(index == currentPosition)) },
                        icon = {
                            Box {
                                Icon(
                                    imageVector = navigationItem.icon(),
                                    contentDescription = navigationItem.title(index == currentPosition),
                                    modifier = Modifier.size(24.dp),
                                )
                                if (navigationItem.badge) {
                                    if (navigationItem.badgeText.isNullOrEmpty()) {
                                        // Phase 204: dot in the theme primary,
                                        // which follows dynamic color.
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .align(Alignment.TopEnd)
                                                .background(
                                                    color = MaterialTheme.colors.primary,
                                                    shape = CircleShape
                                                ),
                                    )
                                    } else {
                                        Text(
                                            textAlign = TextAlign.Center,
                                            fontSize = 10.sp,
                                            color = White,
                                            text = navigationItem.badgeText ?: "",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .align(Alignment.TopEnd)
                                                .background(
                                                    color = MaterialTheme.colors.primary,
                                                    shape = CircleShape
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        },
        navigationContentPosition = navigationContentPosition
    )
}

@Composable
private fun PositionLayout(
    navigationContentPosition: MainNavigationContentPosition,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = content,
        measurePolicy = { measurables, constraints ->
            lateinit var headerMeasurable: Measurable
            lateinit var contentMeasurable: Measurable
            measurables.forEach {
                when (it.layoutId) {
                    LayoutType.HEADER -> headerMeasurable = it
                    LayoutType.CONTENT -> contentMeasurable = it
                    else -> error("Unknown layoutId encountered!")
                }
            }

            val headerPlaceable = headerMeasurable.measure(constraints)
            val contentPlaceable = contentMeasurable.measure(
                constraints.offset(vertical = -headerPlaceable.height)
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                // Place the header, this goes at the top
                headerPlaceable.placeRelative(0, 0)

                // Determine how much space is not taken up by the content
                val nonContentVerticalSpace = constraints.maxHeight - contentPlaceable.height

                val contentPlaceableY = when (navigationContentPosition) {
                    // Figure out the place we want to place the content, with respect to the
                    // parent (ignoring the header for now)
                    MainNavigationContentPosition.TOP -> 0
                    MainNavigationContentPosition.CENTER -> nonContentVerticalSpace / 2
                }
                    // And finally, make sure we don't overlap with the header.
                    .coerceAtLeast(headerPlaceable.height)

                contentPlaceable.placeRelative(0, contentPlaceableY)
            }
        }
    )
}

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
fun NavigationRail(
    currentPosition: Int,
    onChangePosition: (position: Int) -> Unit,
    onReselected: (position: Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    navigationContentPosition: MainNavigationContentPosition
) {
    NavigationRail(
        backgroundColor = ExtendedTheme.colors.bottomBar,
        contentColor = ExtendedTheme.colors.unselected,
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding(),
        elevation = 0.dp,
        header = {
            AccountNavIcon(spacer = false)
        }
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = if (navigationContentPosition == MainNavigationContentPosition.TOP) Arrangement.Top else Arrangement.Center
        ) {
            navigationItems.forEachIndexed { index, navigationItem ->
                NavigationRailItem(
                    selected = index == currentPosition,
                    onClick = {
                        if (index == currentPosition) {
                            onReselected(index)
                        } else {
                            onChangePosition(index)
                        }
                    },
                    icon = {
                        Box {
                            Icon(
                                imageVector = navigationItem.icon(),
                                contentDescription = navigationItem.title(index == currentPosition),
                                modifier = Modifier.size(16.dp),
                            )
                            if (navigationItem.badge) {
                                if (navigationItem.badgeText.isNullOrEmpty()) {
                                    // Phase 204: dot in the theme primary,
                                    // which follows dynamic color.
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .align(Alignment.TopEnd)
                                            .background(
                                                color = MaterialTheme.colors.primary,
                                                shape = CircleShape
                                            ),
                                )
                                } else {
                                    Text(
                                        textAlign = TextAlign.Center,
                                        fontSize = 10.sp,
                                        color = White,
                                        text = navigationItem.badgeText ?: "",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .align(Alignment.TopEnd)
                                            .background(
                                                color = MaterialTheme.colors.primary,
                                                shape = CircleShape
                                            ),
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun BottomNavigationDivider(
    themeColors: ExtendedColors = ExtendedTheme.colors
) {
    if (!themeColors.isNightMode) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(themeColors.divider)
        )
    }
}

/**
 * Bottom clearance for scrollable content under the floating capsule bars
 * (HyperOS 4 shell, phase 3): the bars are overlays, so lists extend to the
 * real screen bottom and use this as bottom content padding to let their
 * last item scroll clear of the capsule.
 */
val FloatingBarClearance: Dp = 104.dp

/** Shared height for the floating bottom capsule and adjacent search circle so both stay flush. */
internal val FloatingDockHeight: Dp = 56.dp

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
fun BottomNavigation(
    currentPosition: Int,
    onChangePosition: (position: Int) -> Unit,
    onReselected: (position: Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    themeColors: ExtendedColors = ExtendedTheme.colors,
    backdrop: MiuixLayerBackdrop? = null
) {
    // Phase 54: rebuilt after QxTeak/bdFun's TeakFloatingTabBar (TeakUI,
    // GPL-3.0; the motion system lives in FloatingTabMotion.kt). Two
    // layers: an outer glass base (Capsule shape, backdrop blur + the
    // custom AGSL liquid lens in GlassMaterial.kt, shadow drawn outside
    // the glass clip) and an inner translucent slider driven by ONE
    // continuous Animatable position, moved only in the layout phase.
    // Classic fallback (backdrop == null or liquid glass switched
    // off): flat surface color + underline indicator, same motion and
    // gestures, no glass at all.
    val classic = backdrop == null || !LIQUID_GLASS_ENABLED
    val isDark = themeColors.text.luminance() > 0.5f
    val glassTint = advancedGlassTint(0.4f)
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = if (isTranslucentTheme()) {
        glassContentColor().copy(alpha = 0.84f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.88f)
    } else {
        MiuixTheme.colorScheme.onSurfaceSecondary
    }
    val density = LocalDensity.current
    val blurRadiusPx = with(density) { 20.dp.toPx() }
    val lensHeightPx = with(density) { 16.dp.toPx() }
    val lensAmountPx = with(density) { 26.dp.toPx() }
    val lensCornerPx = with(density) { 32.dp.toPx() }
    val lensChromaPx = with(density) { 1.dp.toPx() }
    val lensHighlightWidthPx = with(density) { 1.5.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val barShape = G2Capsule

    val motion = remember { FloatingTabMotionState(currentPosition) }
    val motionScope = rememberCoroutineScope()
    val panelReturnOffset = remember { Animatable(0f) }
    var directPanelDragOffset by remember { mutableStateOf<Float?>(null) }

    val latestDispatch by rememberUpdatedState { index: Int ->
        if (index == currentPosition) {
            onReselected(index)
        } else {
            onChangePosition(index)
            navigationItems[index].onClick?.invoke()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val curPositionState = rememberUpdatedState(currentPosition)

    LaunchedEffect(currentPosition) {
        motion.syncExternalSelection(currentPosition)
    }

    val indicatorPressScale by animateFloatAsState(
        targetValue = if (motion.isPressed) FloatingTabMotionDefaults.PressedScale else 1f,
        animationSpec = HieSpringSpecs.LiquidLensFloat,
        label = "teakBarIndicatorPressScale",
    )

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(FloatingDockHeight)
        ) {
            val panelWidthPx = constraints.maxWidth.toFloat()
            val barWidth = maxWidth
            val performanceMode = rememberGlassPerformanceMode()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        val rawOffsetPx = directPanelDragOffset ?: panelReturnOffset.value
                        val maxOffsetPx = FloatingTabMotionDefaults.MaximumPanelOffsetDp.dp.toPx()
                        val rubberFraction = if (panelWidthPx > 0f) {
                            HieCurves.rubberBand(
                                offset = rawOffsetPx,
                                dimension = panelWidthPx,
                                coefficient = 0.55f,
                            ) / panelWidthPx
                        } else {
                            0f
                        }
                        val offsetPx = maxOffsetPx * rubberFraction.coerceIn(-1f, 1f)
                        IntOffset(offsetPx.roundToInt(), 0)
                    }
                    .topGlassShadow(isDark, barShape, enabled = !performanceMode)
                    .then(
                        if (!classic) {
                            Modifier.miuixRecipeGlass(
                                backdrop = backdrop,
                                shape = barShape,
                            )
                        } else {
                            Modifier.background(MiuixTheme.colorScheme.surfaceContainer, barShape)
                        }
                    )
                    .clip(barShape)
                    .drawWithContent {
                        drawContent()
                        if (!classic && (motion.isPressed || motion.isDragging)) {
                            val itemW = (size.width - 8.dp.toPx()) / navigationItems.size.coerceAtLeast(1)
                            val cx = 4.dp.toPx() + (motion.visualPosition + 0.5f) * itemW
                            val cy = size.height * 0.5f
                            val radius = size.height * 1.45f
                            val sheenAlpha = if (isDark) 0.16f else 0.28f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to Color.White.copy(alpha = sheenAlpha),
                                    0.55f to Color.White.copy(alpha = sheenAlpha * 0.30f),
                                    1f to Color.Transparent,
                                    center = Offset(cx, cy),
                                    radius = radius,
                                ),
                                radius = radius,
                                center = Offset(cx, cy),
                            )
                        }
                    }
            ) {
                val innerHorizontalPadding = 4.dp
                val innerVerticalPadding = 3.dp
                val itemWidth = (barWidth - innerHorizontalPadding * 2) / navigationItems.size
                val itemWidthPx = with(density) { itemWidth.toPx() }
                val stretch by animateFloatAsState(
                    targetValue = floatingTabStretch(motion.velocityPxPerSecond, itemWidthPx),
                    animationSpec = HieSpringSpecs.InteractiveTrackFloat,
                    label = "teakBarIndicatorStretch",
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = innerHorizontalPadding,
                            vertical = innerVerticalPadding,
                        )
                ) {
                if (!classic) {
                    // Inner slider aligned with Miuix GlassNavigationIndicator and p2 contrast:
                    // subtle raised pill over smoked dark glass, crisp soft tint on light frost.
                    val indicatorColor = if (isDark) {
                        Color.White.copy(alpha = 0.14f)
                    } else {
                        Color.Black.copy(alpha = 0.065f)
                    }
                    val indicatorBorder = if (isDark) {
                        Color.White.copy(alpha = 0.07f)
                    } else {
                        Color.Black.copy(alpha = 0.03f)
                    }
                    Box(
                        modifier = Modifier
                            .offset {
                                val x = itemWidth * motion.visualPosition
                                IntOffset(x.roundToPx(), 0)
                            }
                            .width(itemWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = indicatorPressScale * (1f + stretch)
                                scaleY = indicatorPressScale
                                transformOrigin = TransformOrigin(
                                    floatingTabTransformOriginX(motion.velocityPxPerSecond, stretch),
                                    0.5f,
                                )
                            }
                            .clip(G2Capsule)
                            .background(indicatorColor)
                            .border(0.5.dp, indicatorBorder, G2Capsule)
                    )
                } else {
                    // Classic fallback indicator: a simple underline.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset {
                                val x = itemWidth * motion.visualPosition +
                                    (itemWidth - 20.dp) / 2
                                IntOffset(x.roundToPx(), (-4).dp.roundToPx())
                            }
                            .width(20.dp)
                            .height(3.dp)
                            .clip(G2Capsule)
                            .background(selectedColor)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(navigationItems, itemWidthPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val indicatorStartPx = motion.visualPosition * itemWidthPx
                                if (down.position.x !in indicatorStartPx..(indicatorStartPx + itemWidthPx)) {
                                    return@awaitEachGesture
                                }
                                motion.press()
                                val downX = down.position.x
                                val startPosition = motion.visualPosition
                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                var dragging = false
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        cancelled = true
                                        break
                                    }
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val totalDragPx = change.position.x - downX
                                    if (!dragging && abs(totalDragPx) > viewConfiguration.touchSlop) {
                                        dragging = true
                                        motion.startDrag()
                                    }
                                    if (dragging) {
                                        change.consume()
                                        directPanelDragOffset = totalDragPx
                                        motion.dragTo(
                                            positionInTabs = startPosition + totalDragPx / itemWidthPx,
                                            tabCount = navigationItems.size,
                                            velocityPxPerSecond = velocityTracker.calculateVelocity().x,
                                        )
                                    }
                                    if (!change.pressed) break
                                }
                                if (dragging && !cancelled) {
                                    val targetIndex = resolveFloatingTabTarget(
                                        position = motion.visualPosition,
                                        tabCount = navigationItems.size,
                                        enabledIndices = navigationItems.indices.toList(),
                                    )
                                    motion.finishGesture(targetIndex)
                                    motionScope.launch { motion.settleTo(targetIndex) }
                                    latestDispatch(targetIndex)
                                } else {
                                    motion.cancelGesture()
                                    if (cancelled) {
                                        motionScope.launch { motion.settleTo(curPositionState.value) }
                                    }
                                }
                                val releasedPanelOffset = directPanelDragOffset ?: 0f
                                motionScope.launch {
                                    panelReturnOffset.snapTo(releasedPanelOffset)
                                    directPanelDragOffset = null
                                    panelReturnOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = HieSpringSpecs.SmoothFloat,
                                    )
                                }
                            }
                        }
                        .selectableGroup(),
                ) {
                    navigationItems.fastForEachIndexed { index, navigationItem ->
                        val selected = index == currentPosition
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.82f else 1f,
                            animationSpec = HieSpringSpecs.SnappyFloat,
                            label = "bottomBarItemPressScale",
                        )
                        val contentColor = if (selected) selectedColor else unselectedColor
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = selected,
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { latestDispatch(index) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box {
                                    Icon(
                                        imageVector = navigationItem.icon(),
                                        contentDescription = navigationItem.title(selected),
                                        tint = contentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    if (navigationItem.badge) {
                                        if (navigationItem.badgeText.isNullOrEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 5.dp, y = (-2).dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(MiuixTheme.colorScheme.primary),
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 9.dp, y = (-3).dp)
                                                    .height(15.dp)
                                                    .widthIn(min = 15.dp)
                                                    .clip(CircleShape)
                                                    .background(MiuixTheme.colorScheme.primary)
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = navigationItem.badgeText ?: "",
                                                    color = MiuixTheme.colorScheme.onPrimary,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    lineHeight = 10.sp,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = navigationItem.title(selected),
                                    color = contentColor,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Immutable
data class NavigationItem @OptIn(ExperimentalAnimationGraphicsApi::class) constructor(
    val id: String,
    // Phase 11: plain ImageVector now (Miuix icon set); the old animated
    // drawables were only ever rendered as their static end frame here.
    val icon: @Composable () -> ImageVector,
    val title: @Composable (selected: Boolean) -> String,
    val badge: Boolean = false,
    val badgeText: String? = null,
    val onClick: (() -> Unit)? = null,
    val content: @Composable () -> Unit = {},
)

@Composable
fun FloatingSearchButton(
    onClick: () -> Unit,
    backdrop: MiuixLayerBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = ExtendedTheme.colors.text.luminance() > 0.5f
    val performanceMode = rememberGlassPerformanceMode()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = HieSpringSpecs.DockStackFloat,
        label = "floatingSearchButtonScale",
    )
    val iconTint = if (isTranslucentTheme()) {
        glassContentColor().copy(alpha = 0.90f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.92f)
    } else {
        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.86f)
    }
    val boundsHolder = remember { HieMorphBoundsHolder() }
    val captureMorphOrigin = rememberHieMorphCapture(
        holder = boundsHolder,
        cornerRadius = FloatingDockHeight / 2,
    )
    Box(
        modifier = modifier
            .size(FloatingDockHeight)
            .trackHieMorphBounds(boundsHolder)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .topGlassShadow(
                isDark = isDark,
                shape = G2Capsule,
                enabled = !performanceMode,
                preset = HieGlassShadowPreset.BALANCED_DIFFUSE,
            )
            .then(
                if (backdrop != null) {
                    Modifier.miuixRecipeGlass(
                        backdrop = backdrop,
                        shape = G2Capsule,
                    )
                } else {
                    Modifier.background(MiuixTheme.colorScheme.surfaceContainer, G2Capsule)
                }
            )
            .clip(G2Capsule)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                captureMorphOrigin()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(id = R.string.title_search),
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
    }
}