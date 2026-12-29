package cn.hie.engine.compose

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import cn.hie.engine.HieGlassShadowPreset
import cn.hie.engine.HieShadowLayer

/**
 * Draws the 3-layer `BalancedDiffuse` / `TopBarDiffuse` ambient shadow strictly **outside**
 * a glass surface's clip modifier so rounded/squircle clipping never eats the halo
 * (ported from `QxTeak/bdFun` / Deadliner `SoftGlassShadow.kt`).
 *
 * Place BEFORE `.clip(shape)` on the outer wrapper `Box`.
 */
fun Modifier.hieBalancedDiffuseShadow(
    shape: Shape,
    preset: HieGlassShadowPreset = HieGlassShadowPreset.BALANCED_DIFFUSE,
    darkTheme: Boolean = false,
    alphaMultiplier: Float = 1f,
    shadowColor: Color = Color.Black,
): Modifier = if (!preset.hasVisibleShadow) this else composed {
    val density = LocalDensity.current
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    }
    val rect = remember { RectF() }
    val path = remember { Path() }
    val masks = remember { arrayOfNulls<BlurMaskFilter>(3) }
    val maskKeys = remember { FloatArray(3) { -1f } }
    val themeScale = if (darkTheme) 1.85f else 1f
    val rgb = (shadowColor.value shr 32).toInt() and 0x00FFFFFF

    drawBehind {
        val outline = shape.createOutline(size, layoutDirection, density)
        val mult = alphaMultiplier.coerceAtLeast(0f) * themeScale
        fun drawLayer(layer: HieShadowLayer, slot: Int) {
            val alphaInt = (layer.alpha * mult * 255f).toInt().coerceIn(0, 255)
            if (alphaInt <= 0 || layer.blurDp <= 0f) return
            val blurPx = (layer.blurDp * density.density * 0.5f).coerceAtLeast(0.5f)
            if (blurPx != maskKeys[slot]) {
                maskKeys[slot] = blurPx
                masks[slot] = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            val spreadPx = layer.spreadDp * density.density
            paint.maskFilter = masks[slot]
            paint.color = (alphaInt shl 24) or rgb
            drawIntoCanvas { c ->
                val nc = c.nativeCanvas
                when (outline) {
                    is Outline.Rectangle -> {
                        val r = outline.rect
                        rect.set(r.left - spreadPx, r.top - spreadPx, r.right + spreadPx, r.bottom + spreadPx)
                        nc.drawRect(rect, paint)
                    }
                    is Outline.Rounded -> {
                        val rr = outline.roundRect
                        rect.set(rr.left - spreadPx, rr.top - spreadPx, rr.right + spreadPx, rr.bottom + spreadPx)
                        val rx = (rr.topLeftCornerRadius.x + spreadPx).coerceAtLeast(0f)
                        val ry = (rr.topLeftCornerRadius.y + spreadPx).coerceAtLeast(0f)
                        nc.drawRoundRect(rect, rx, ry, paint)
                    }
                    is Outline.Generic -> {
                        path.set(outline.path.asAndroidPath())
                        nc.drawPath(path, paint)
                    }
                }
                paint.maskFilter = null
            }
        }
        drawLayer(preset.ambient, 0)
        drawLayer(preset.outer, 1)
        drawLayer(preset.edge, 2)
    }
}
