package com.huanchengfly.tieba.post.ui.widgets.compose

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.util.Log
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import cn.hie.engine.HieScale203
import cn.hie.engine.HieSpring
import com.github.panpf.sketch.compose.AsyncImage
import com.github.panpf.sketch.compose.rememberAsyncImageState
import com.github.panpf.sketch.request.Depth
import com.github.panpf.sketch.request.DisplayRequest
import com.github.panpf.sketch.request.DisplayResult
import com.github.panpf.sketch.stateimage.ThumbnailMemoryCacheStateImage
import com.github.panpf.sketch.transform.MaskTransformation
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.goToActivity
import com.huanchengfly.tieba.post.models.PhotoViewData
import com.huanchengfly.tieba.post.ui.common.hie.toComposeSpringSpec
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.page.photoview.PhotoViewActivity
import com.huanchengfly.tieba.post.ui.page.photoview.PhotoViewActivity.Companion.EXTRA_PHOTO_VIEW_DATA
import com.huanchengfly.tieba.post.utils.ImageUtil
import com.huanchengfly.tieba.post.utils.NetworkUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import kotlin.math.roundToInt

private const val PREVIEW_MAX_BLUR_RADIUS_PX = 64

private val PreviewExpandSpring = HieSpring.ONE_SHOT_EXPAND.toComposeSpringSpec(
    visibilityThreshold = 0.0005f,
)

private val PreviewCollapseSpring = HieSpring.ONE_SHOT_COLLAPSE.toComposeSpringSpec(
    visibilityThreshold = 0.0005f,
)

internal data class PhotoPreviewFrame(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusDp: Float,
)

internal fun computePhotoPreviewFrame(
    originLeftPx: Float,
    originTopPx: Float,
    originWidthPx: Float,
    originHeightPx: Float,
    overlayWidthPx: Float,
    overlayHeightPx: Float,
    widthFraction: Float,
    imageAspectRatio: Float,
    rawProgress: Float,
): PhotoPreviewFrame {
    val ow = originWidthPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val oh = originHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    val ol = originLeftPx.takeIf { it.isFinite() } ?: 0f
    val ot = originTopPx.takeIf { it.isFinite() } ?: 0f
    val vw = overlayWidthPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: ow
    val vh = overlayHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: oh
    val p = rawProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1.05f) ?: 0f
    val clampedP = p.coerceIn(0f, 1f)

    val aspect = if (imageAspectRatio.isFinite() && imageAspectRatio > 0.05f) {
        imageAspectRatio
    } else {
        (oh / ow).coerceIn(0.2f, 5f)
    }
    val maxW = (vw * widthFraction.coerceIn(0.2f, 0.95f)).coerceAtLeast(1f)
    val maxH = (vh * 0.82f).coerceAtLeast(1f)
    val targetW: Float
    val targetH: Float
    if (maxW * aspect <= maxH) {
        targetW = maxW
        targetH = (maxW * aspect).coerceAtLeast(1f)
    } else {
        targetH = maxH
        targetW = (maxH / aspect).coerceAtLeast(1f)
    }

    val wP = if (p <= 1f) HieScale203.widthProgress(clampedP) else p
    val hP = if (p <= 1f) HieScale203.heightProgress(clampedP) else p
    val cxP = if (p <= 1f) HieScale203.horizontalCenter(clampedP) else p

    val curW = lerp(ow, targetW, wP).coerceAtLeast(1f)
    val curH = lerp(oh, targetH, hP).coerceAtLeast(1f)
    val curCx = lerp(ol + ow * 0.5f, vw * 0.5f, cxP)
    val curCy = lerp(ot + oh * 0.5f, vh * 0.5f, p)

    return PhotoPreviewFrame(
        leftPx = curCx - curW * 0.5f,
        topPx = curCy - curH * 0.5f,
        widthPx = curW,
        heightPx = curH,
        cornerRadiusDp = lerp(8f, 14f, clampedP),
    )
}

fun shouldLoadImage(context: Context, skipNetworkCheck: Boolean): Boolean {
    val imageLoadSettings =
        context.appPreferences.imageLoadType?.toIntOrNull() ?: ImageUtil.SETTINGS_SMART_ORIGIN
    return skipNetworkCheck
            || imageLoadSettings == ImageUtil.SETTINGS_SMART_ORIGIN
            || imageLoadSettings == ImageUtil.SETTINGS_ALL_ORIGIN
            || (imageLoadSettings == ImageUtil.SETTINGS_SMART_LOAD && NetworkUtil.isWifiConnected(
        context
    ))
}

@Composable
private fun PreviewImage(
    imageUri: String,
    show: Boolean,
    layoutSizeProvider: () -> IntSize,
    layoutScreenOffsetProvider: () -> Offset,
    imageAspectRatioProvider: () -> Float,
    originImageUri: String? = null,
    onOverlayReadyChanged: (Boolean) -> Unit = {},
    onDismissComplete: () -> Unit = {},
) {
    val context = LocalContext.current
    val isNightMode = ExtendedTheme.colors.isNightMode

    var showFullScreenLayout by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show) {
            showFullScreenLayout = true
            showPreview = true
        } else {
            showPreview = false
        }
    }

    val windowWidthSizeClass = LocalWindowSizeClass.current.widthSizeClass
    val widthFraction = remember(windowWidthSizeClass) {
        when (windowWidthSizeClass) {
            WindowWidthSizeClass.Compact -> 0.84f
            WindowWidthSizeClass.Medium -> 0.62f
            else -> 0.44f
        }
    }
    val crossWindowBlurEnabled = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.isCrossWindowBlurEnabled
            }.getOrDefault(true)
        } else {
            false
        }
    }

    if (showFullScreenLayout) {
        val animProgress = remember { Animatable(0f) }
        var loadOrigin by remember { mutableStateOf(false) }

        androidx.compose.runtime.DisposableEffect(Unit) {
            onDispose { onOverlayReadyChanged(false) }
        }

        LaunchedEffect(showPreview) {
            if (showPreview) {
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = PreviewExpandSpring,
                )
                loadOrigin = true
            } else {
                animProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = PreviewCollapseSpring,
                )
                onOverlayReadyChanged(false)
                showFullScreenLayout = false
                onDismissComplete()
            }
        }

        val rawP = animProgress.value
        val blurT = rawP.coerceIn(0f, 1f)
        val blurBehindRadiusPx = (blurT * PREVIEW_MAX_BLUR_RADIUS_PX)
            .roundToInt()
            .coerceIn(0, PREVIEW_MAX_BLUR_RADIUS_PX)
        val maxScrimAlpha = when {
            !crossWindowBlurEnabled -> 0.72f
            isNightMode -> 0.34f
            else -> 0.22f
        }
        val scrimAlpha = blurT * maxScrimAlpha

        FullScreen(
            blurBehindRadiusPx = blurBehindRadiusPx,
            touchable = false,
        ) {
            val overlayView = LocalView.current
            val overlayLocBuffer = remember { IntArray(2) }
            var overlaySize by remember { mutableStateOf(IntSize.Zero) }
            var overlayScreenOrigin by remember { mutableStateOf(Offset.Zero) }

            val request = remember(imageUri) {
                DisplayRequest(context, imageUri)
            }

            val originRequest = remember(imageUri, originImageUri) {
                DisplayRequest(context, originImageUri ?: imageUri) {
                    placeholder(ThumbnailMemoryCacheStateImage(imageUri))
                    crossfade(fadeStart = false)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = scrimAlpha))
                    .onGloballyPositioned { coords ->
                        overlayView.getLocationOnScreen(overlayLocBuffer)
                        val posInRoot = coords.positionInRoot()
                        val newOrigin = Offset(
                            overlayLocBuffer[0] + posInRoot.x,
                            overlayLocBuffer[1] + posInRoot.y,
                        )
                        if (overlaySize != coords.size) {
                            overlaySize = coords.size
                            if (coords.size.width > 0 && coords.size.height > 0) {
                                onOverlayReadyChanged(true)
                            }
                        }
                        if (overlayScreenOrigin != newOrigin) {
                            overlayScreenOrigin = newOrigin
                        }
                    },
            ) {
                val (layoutWidthPx, layoutHeightPx) = layoutSizeProvider()
                if (overlaySize.width > 0 && overlaySize.height > 0 && layoutWidthPx > 0 && layoutHeightPx > 0) {
                    val thumbScreenOffset = layoutScreenOffsetProvider()
                    val frame = computePhotoPreviewFrame(
                        originLeftPx = thumbScreenOffset.x - overlayScreenOrigin.x,
                        originTopPx = thumbScreenOffset.y - overlayScreenOrigin.y,
                        originWidthPx = layoutWidthPx.toFloat(),
                        originHeightPx = layoutHeightPx.toFloat(),
                        overlayWidthPx = overlaySize.width.toFloat(),
                        overlayHeightPx = overlaySize.height.toFloat(),
                        widthFraction = widthFraction,
                        imageAspectRatio = imageAspectRatioProvider(),
                        rawProgress = rawP,
                    )
                    val shape = RoundedCornerShape(frame.cornerRadiusDp.dp)
                    Box(
                        modifier = Modifier
                            .layout { measurable, _ ->
                                val w = frame.widthPx.roundToInt().coerceAtLeast(1)
                                val h = frame.heightPx.roundToInt().coerceAtLeast(1)
                                val placeable = measurable.measure(Constraints.fixed(w, h))
                                layout(w, h) {
                                    placeable.place(
                                        x = frame.leftPx.roundToInt(),
                                        y = frame.topPx.roundToInt(),
                                    )
                                }
                            }
                            .clip(shape)
                            .border(
                                width = 0.5.dp,
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.20f * blurT),
                                shape = shape,
                            )
                    ) {
                        AsyncImage(
                            request = request,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        if (originImageUri != null && loadOrigin) {
                            AsyncImage(
                                request = originRequest,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}

private class ImageLayoutBounds(
    var size: IntSize = IntSize.Zero,
    var screenOffset: Offset = Offset.Zero,
    val locationBuffer: IntArray = IntArray(2),
)

@Composable
fun NetworkImage(
    imageUri: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    photoViewData: PhotoViewData? = null,
    contentScale: ContentScale = ContentScale.Fit,
    skipNetworkCheck: Boolean = false,
    enablePreview: Boolean = false,
) {
    val context = LocalContext.current
    val hostView = LocalView.current

    var shouldLoad by remember(skipNetworkCheck) { mutableStateOf(shouldLoadImage(context, skipNetworkCheck)) }
    val enableClick = remember(photoViewData, shouldLoad) { photoViewData != null || !shouldLoad }

    val isNightMode = ExtendedTheme.colors.isNightMode
    val colorMask = remember(isNightMode, context) {
        if (isNightMode && context.appPreferences.imageDarkenWhenNightMode) {
            MaskTransformation(Color.parseColor("#99000000"))
        } else null
    }

    // Plain mutable holder avoids Compose snapshot state writes during scroll.
    val layoutBounds = remember { ImageLayoutBounds() }

    val request = remember(imageUri, shouldLoad, colorMask) {
        DisplayRequest(context, imageUri) {
            placeholder(ThumbnailMemoryCacheStateImage())
            crossfade(fadeStart = false)
            if (!shouldLoad) {
                depth(Depth.LOCAL)
            }
            if (colorMask != null) {
                transformations(colorMask)
            }
        }
    }

    val state = rememberAsyncImageState()
    val imageAspectRatio by remember {
        derivedStateOf {
            with(state.result) {
                if (this is DisplayResult.Success) imageInfo.height.toFloat() / imageInfo.width
                else 0f
            }
        }
    }

    var isLongPressing by remember { mutableStateOf(false) }
    var showPreviewHost by remember { mutableStateOf(false) }
    var hideSourceThumbnail by remember { mutableStateOf(false) }
    LaunchedEffect(isLongPressing) {
        if (isLongPressing) showPreviewHost = true
    }

    if (enablePreview && showPreviewHost) {
        PreviewImage(
            imageUri = imageUri,
            show = isLongPressing,
            layoutSizeProvider = { layoutBounds.size },
            layoutScreenOffsetProvider = { layoutBounds.screenOffset },
            imageAspectRatioProvider = { imageAspectRatio },
            originImageUri = photoViewData?.data?.originUrl,
            onOverlayReadyChanged = { ready -> hideSourceThumbnail = ready },
            onDismissComplete = {
                hideSourceThumbnail = false
                showPreviewHost = false
            },
        )
    }

    Box(
        modifier = Modifier
            .pointerInput(enableClick) {
                if (enableClick) {
                    detectTapGestures(
                        onLongPress = {
                            isLongPressing = true
                        },
                        onPress = {
                            tryAwaitRelease()
                            isLongPressing = false
                        },
                        onTap = {
                            if (!shouldLoad) {
                                shouldLoad = true
                            } else if (photoViewData != null) {
                                context.goToActivity<PhotoViewActivity> {
                                    putExtra(
                                        EXTRA_PHOTO_VIEW_DATA,
                                        photoViewData
                                    )
                                }
                            }
                        }
                    )
                }
            }
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress { change, dragAmount ->
                    Log.i("NetworkImage", "dragAmount: $dragAmount")
                }
            }
            .then(modifier)
    ) {
        val imageModifier = if (enablePreview) {
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    hostView.getLocationOnScreen(layoutBounds.locationBuffer)
                    val posInRoot = coords.positionInRoot()
                    layoutBounds.size = coords.size
                    layoutBounds.screenOffset = Offset(
                        layoutBounds.locationBuffer[0] + posInRoot.x,
                        layoutBounds.locationBuffer[1] + posInRoot.y,
                    )
                }
                .graphicsLayer {
                    alpha = if (hideSourceThumbnail) 0f else 1f
                }
        } else {
            Modifier.fillMaxSize()
        }
        AsyncImage(
            request = request,
            modifier = imageModifier,
            contentDescription = contentDescription,
            contentScale = contentScale,
            state = state,
        )
    }
}

@Composable
fun NetworkImage(
    imageUriProvider: () -> String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    photoViewDataProvider: (() -> PhotoViewData)? = null,
    contentScale: ContentScale = ContentScale.Fit,
    skipNetworkCheck: Boolean = false,
    enablePreview: Boolean = false,
) {
    val imageUri by rememberUpdatedState(newValue = imageUriProvider())
    val photoViewData by rememberUpdatedState(newValue = photoViewDataProvider?.invoke())

    NetworkImage(
        imageUri = imageUri,
        contentDescription = contentDescription,
        modifier = modifier,
        photoViewData = photoViewData,
        contentScale = contentScale,
        skipNetworkCheck = skipNetworkCheck,
        enablePreview = enablePreview
    )
}