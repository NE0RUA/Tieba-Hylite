package cn.hie.engine

import android.graphics.RectF

/**
 * Minimal host contract implemented by [HieLiquidDock] (originally declared in `HieProgressiveBlurFrame.kt`).
 */
interface HieDockHost {
    val lensProgress: Float
    val indicatorRectLocal: RectF
    val verticalMode: Boolean get() = false
    val touchLocalX: Float get() = -1f
    val touchLocalY: Float get() = -1f
    val touchBloom: Float get() = 0f
}
