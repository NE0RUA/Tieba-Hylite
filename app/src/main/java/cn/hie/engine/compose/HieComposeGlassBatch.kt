package cn.hie.engine.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import cn.hie.engine.HieGlassRegion
import cn.hie.engine.HieGlassRegionPlanner

/**
 * Shared offscreen backdrop group (ported from `QxTeak/bdFun` `GlassGroup.kt`).
 *
 * Records a **single** `Offscreen` clipped `GraphicsLayer` region so multiple nearby glass
 * controls reuse one rasterized HWUI texture instead of re-recording the full page each.
 */
class HieComposeGlassGroup(
    val region: HieGlassRegion,
    private val context: GraphicsContext,
) {
    private var users = 1
    var layer: GraphicsLayer? = null
        private set

    fun retain() {
        users++
    }

    fun release() {
        users--
        if (users <= 0) {
            layer?.let { context.releaseGraphicsLayer(it) }
            layer = null
        }
    }

    fun ensureRecorded(sourceLayer: GraphicsLayer, drawScope: DrawScope) {
        val target = layer ?: context.createGraphicsLayer().apply {
            compositingStrategy = CompositingStrategy.Offscreen
        }.also { layer = it }
        target.record(
            density = drawScope,
            layoutDirection = drawScope.layoutDirection,
            size = IntSize(region.width, region.height),
        ) {
            translate(left = -region.left.toFloat(), top = -region.top.toFloat()) {
                drawLayer(sourceLayer)
            }
        }
    }
}

/**
 * Checks whether a layout node has negligible rotation or scale so shared region coordinates
 * remain strictly axis-aligned (bdFun `GlassSamplingRegistry.kt` basis-vector guard).
 */
fun isAxisAlignedGlassConsumer(coords: LayoutCoordinates): Boolean {
    val w = coords.size.width.toFloat()
    val h = coords.size.height.toFloat()
    if (w <= 0f || h <= 0f) return false
    val origin = coords.localToRoot(Offset.Zero)
    val right = coords.localToRoot(Offset(w, 0f)) - origin
    val bottom = coords.localToRoot(Offset(0f, h)) - origin
    val rx = right.x - w
    val ry = right.y
    val bx = bottom.x
    val by = bottom.y - h
    return (rx * rx + ry * ry) <= 0.25f && (bx * bx + by * by) <= 0.25f
}

/**
 * Reactive registry mapping nearby axis-aligned glass consumers onto shared
 * [HieComposeGlassGroup] regions using [HieGlassRegionPlanner].
 */
class HieComposeGlassRegistry(
    private val graphicsContext: GraphicsContext,
) {
    private val entries = LinkedHashMap<Any, HieGlassRegion>()
    private val groups = LinkedHashMap<Any, HieComposeGlassGroup>()

    fun register(id: Any, region: HieGlassRegion, marginPx: Int) {
        entries[id] = region
        replan(marginPx)
    }

    fun unregister(id: Any, marginPx: Int) {
        entries.remove(id)
        groups.remove(id)?.release()
        replan(marginPx)
    }

    fun groupFor(id: Any): HieComposeGlassGroup? = groups[id]

    private fun replan(marginPx: Int) {
        if (entries.size < 2) {
            groups.values.toSet().forEach { it.release() }
            groups.clear()
            return
        }
        val keys = entries.keys.toList()
        val regions = entries.values.toList()
        val clusters = HieGlassRegionPlanner.plan(regions, marginPx = marginPx)
        val prevByRegion = groups.values.toSet().associateBy { it.region }
        val nextGroups = LinkedHashMap<Any, HieComposeGlassGroup>()
        val retained = mutableSetOf<HieComposeGlassGroup>()

        for (cluster in clusters) {
            val reused = prevByRegion[cluster.region]
            val group = if (reused != null) {
                reused.retain()
                reused
            } else {
                HieComposeGlassGroup(cluster.region, graphicsContext)
            }
            retained.add(group)
            for (idx in cluster.indices) {
                nextGroups[keys[idx]] = group
            }
        }
        groups.values.toSet().forEach { old -> old.release() }
        groups.clear()
        groups.putAll(nextGroups)
    }

    fun clear() {
        groups.values.toSet().forEach { it.release() }
        groups.clear()
        entries.clear()
    }
}

val LocalHieGlassRegistry = staticCompositionLocalOf<HieComposeGlassRegistry?> { null }

@Composable
fun rememberHieGlassRegistry(graphicsContext: GraphicsContext): HieComposeGlassRegistry {
    val registry = remember(graphicsContext) { HieComposeGlassRegistry(graphicsContext) }
    DisposableEffect(registry) {
        onDispose { registry.clear() }
    }
    return registry
}
