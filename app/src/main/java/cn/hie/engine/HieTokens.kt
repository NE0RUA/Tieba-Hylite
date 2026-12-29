package cn.hie.engine

/**
 * Unified Xiaomi HyperOS 4 Soft-Glass x Apple iOS 26 Liquid Glass design tokens.
 * Enforces airy light-mode translucency (never harsh black slabs on light themes),
 * crisp luminous specular rims, and consistent geometry across Android & PC.
 */
data class HiePalette(
    val dark: Boolean,
    val bgTop: Int,
    val bgBottom: Int,
    val surface: Int,
    val surfaceSubtle: Int,
    val surfaceBorder: Int,
    val glassFillTop: Int,
    val glassFillMid: Int,
    val glassFillBot: Int,
    val specularRimTop: Int,
    val specularRimBot: Int,
    val mistTopColors: IntArray,
    val mistBotColors: IntArray,
    val morphRimColor: Int,
    val morphScrimColor: Int,
    val prismTint: Int,
    val accent: Int,
    val ink: Int,
    val sub: Int,
    val scrim: Int,
) {
    companion object {
        const val CARD_RADIUS_DP = 22f
        const val PILL_RADIUS_DP = 99f
        const val SHEET_RADIUS_DP = 28f
        const val SOFT_GLASS_BLUR_SOFT_DP = 10f
        const val SOFT_GLASS_BLUR_DEEP_DP = 22f
        const val DOCK_BLUR_DP = 16f
        const val LENS_BLUR_DP = 5.5f
        const val BACKDROP_DOWNSCALE = 0.40f
        const val RECEDE_SCALE = 0.935f

        val LIGHT = HiePalette(
            dark = false,
            bgTop = 0xFFE6F0FB.toInt(),
            bgBottom = 0xFFF5F8FD.toInt(),
            surface = 0xF8FFFFFF.toInt(),
            surfaceSubtle = 0xCCF2F7FF.toInt(),
            surfaceBorder = 0x1F183B66,
            glassFillTop = 0x9EFFFFFF.toInt(),
            glassFillMid = 0x70F4F9FF,
            glassFillBot = 0x86EDF4FC.toInt(),
            specularRimTop = 0xEEFFFFFF.toInt(),
            specularRimBot = 0x8EB8D8FF.toInt(),
            mistTopColors = intArrayOf(0xE8E4F0FF.toInt(), 0xB8EAF3FF.toInt(), 0x38EEF6FF, 0x00EEF6FF),
            mistBotColors = intArrayOf(0x00F3F8FF, 0x42F0F6FF, 0xC2EEF5FF.toInt(), 0xEEF1F7FF.toInt()),
            morphRimColor = 0xDDFFFFFF.toInt(),
            morphScrimColor = 0x260E2038,
            prismTint = 0x3064D2FF,
            accent = 0xFF1E67E6.toInt(),
            ink = 0xFF11233B.toInt(),
            sub = 0xFF566B86.toInt(),
            scrim = 0x550C1B33,
        )

        val DARK = HiePalette(
            dark = true,
            bgTop = 0xFF0A1220.toInt(),
            bgBottom = 0xFF0F1B30.toInt(),
            surface = 0xEE17243A.toInt(),
            surfaceSubtle = 0xB8101C30.toInt(),
            surfaceBorder = 0x24FFFFFF,
            glassFillTop = 0x621A2B45,
            glassFillMid = 0x46111F35,
            glassFillBot = 0x580E192D,
            specularRimTop = 0x6AFFFFFF,
            specularRimBot = 0x38FFFFFF,
            mistTopColors = intArrayOf(0xEB0B1526.toInt(), 0xB50D182C.toInt(), 0x380F1C32, 0x000F1C32),
            mistBotColors = intArrayOf(0x000A1322, 0x400B1424, 0xC00A1322.toInt(), 0xEE09111F.toInt()),
            morphRimColor = 0x55FFFFFF,
            morphScrimColor = 0x6602060F,
            prismTint = 0x3864D2FF,
            accent = 0xFF3E8AFF.toInt(),
            ink = 0xFFEBF3FF.toInt(),
            sub = 0xFF91A7C4.toInt(),
            scrim = 0x8A030712.toInt(),
        )

        fun of(dark: Boolean): HiePalette = if (dark) DARK else LIGHT
    }
}

/**
 * Named optical glass material presets unified across Android & Web.
 * Enforces the `refractionRatio >= 2.0` visibility rule so Liquid Glass refraction stays legible.
 */
enum class HieGlassMaterial(
    val blurDp: Float,
    val saturation: Float,
    val refractionRatio: Float,
    val tintAlphaLight: Float,
    val tintAlphaDark: Float,
) {
    ULTRA_THIN(blurDp = 8.0f, saturation = 1.25f, refractionRatio = 2.5f, tintAlphaLight = 0.36f, tintAlphaDark = 0.28f),
    REGULAR(blurDp = 16.0f, saturation = 1.44f, refractionRatio = 2.5f, tintAlphaLight = 0.58f, tintAlphaDark = 0.42f),
    CLEAR_LIQUID(blurDp = 5.5f, saturation = 1.56f, refractionRatio = 2.8f, tintAlphaLight = 0.22f, tintAlphaDark = 0.18f),
    THICK(blurDp = 24.0f, saturation = 1.32f, refractionRatio = 2.0f, tintAlphaLight = 0.78f, tintAlphaDark = 0.62f),
}

/** Single layer of an ambient diffuse Soft-Glass shadow (bdFun / Deadliner SoftGlassShadow). */
data class HieShadowLayer(
    val blurDp: Float,
    val spreadDp: Float,
    val alpha: Float,
)

/**
 * Opt-in 3-layer ambient diffuse shadow presets (`NONE` preserves HyperOS 4 shadow-free default;
 * `BALANCED_DIFFUSE` and `TOP_BAR_DIFFUSE` replicate Deadliner/bdFun optical floating lift).
 */
enum class HieGlassShadowPreset(
    val ambient: HieShadowLayer,
    val outer: HieShadowLayer,
    val edge: HieShadowLayer,
) {
    NONE(
        ambient = HieShadowLayer(0f, 0f, 0f),
        outer = HieShadowLayer(0f, 0f, 0f),
        edge = HieShadowLayer(0f, 0f, 0f),
    ),
    BALANCED_DIFFUSE(
        ambient = HieShadowLayer(blurDp = 26f, spreadDp = -2f, alpha = 0.03459375f),
        outer = HieShadowLayer(blurDp = 10f, spreadDp = -1f, alpha = 0.06490625f),
        edge = HieShadowLayer(blurDp = 2f, spreadDp = -0.5f, alpha = 0.0094375f),
    ),
    TOP_BAR_DIFFUSE(
        ambient = HieShadowLayer(blurDp = 34f, spreadDp = -2f, alpha = 0.043453125f),
        outer = HieShadowLayer(blurDp = 10f, spreadDp = -1f, alpha = 0.06490625f),
        edge = HieShadowLayer(blurDp = 2f, spreadDp = -0.5f, alpha = 0.0094375f),
    );

    val hasVisibleShadow: Boolean
        get() = ambient.alpha > 0f || outer.alpha > 0f || edge.alpha > 0f

    companion object {
        const val VIDEO_DETAIL_ALPHA_MULTIPLIER = 1.10f
    }
}

/**
 * Single-pass HyperMix surface tinting helper (bdFun SystemMaterialPalette).
 * Applies `primary @ 1%` on window background and `primary @ 0.5%` on containers once
 * to prevent muddy double-tinting.
 */
object HieHyperMixTint {
    const val WINDOW_TINT_ALPHA = 0.01f
    const val CONTAINER_TINT_ALPHA = 0.005f

    fun applyTint(baseArgb: Int, primaryArgb: Int, alpha: Float): Int {
        val a = alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        val bA = (baseArgb ushr 24) and 0xFF
        val bR = (baseArgb ushr 16) and 0xFF
        val bG = (baseArgb ushr 8) and 0xFF
        val bB = baseArgb and 0xFF
        val pR = (primaryArgb ushr 16) and 0xFF
        val pG = (primaryArgb ushr 8) and 0xFF
        val pB = primaryArgb and 0xFF
        val r = (pR * a + bR * inv).toInt().coerceIn(0, 255)
        val g = (pG * a + bG * inv).toInt().coerceIn(0, 255)
        val b = (pB * a + bB * inv).toInt().coerceIn(0, 255)
        return (bA shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * Integer screen-space region aligned to a 32px grid for shared glass backdrop batching
 * (ported from bdFun `GlassRegions.kt`).
 */
data class HieGlassRegion(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val area: Long get() = width.toLong() * height.toLong()

    fun union(other: HieGlassRegion): HieGlassRegion = HieGlassRegion(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom),
    )

    fun padded(padX: Int, padY: Int, sourceW: Int, sourceH: Int, gridSnapPx: Int = 32): HieGlassRegion {
        val g = gridSnapPx.coerceAtLeast(1)
        val rawL = (left - padX).coerceAtLeast(0)
        val rawT = (top - padY).coerceAtLeast(0)
        val rawR = (right + padX).coerceAtMost(sourceW)
        val rawB = (bottom + padY).coerceAtMost(sourceH)
        return HieGlassRegion(
            left = (rawL / g) * g,
            top = (rawT / g) * g,
            right = minOf(sourceW, ((rawR + g - 1) / g) * g),
            bottom = minOf(sourceH, ((rawB + g - 1) / g) * g),
        )
    }

    fun covers(x: Float, y: Float, w: Float, h: Float, pad: Float, sourceW: Int, sourceH: Int): Boolean {
        if (x.isNaN() || y.isNaN() || w.isNaN() || h.isNaN()) return false
        val l = (x - pad).coerceAtLeast(0f)
        val t = (y - pad).coerceAtLeast(0f)
        val r = (x + w + pad).coerceAtMost(sourceW.toFloat())
        val b = (y + h + pad).coerceAtMost(sourceH.toFloat())
        return l >= left && t >= top && r <= right && b <= bottom
    }
}

data class HieGlassCluster(
    val region: HieGlassRegion,
    val indices: List<Int>,
)

/**
 * Pure-Kotlin greedy agglomerative glass region clustering planner (bdFun `GlassRegions.kt`).
 * Merges nearby consumers when `costArea(merged) / (costArea(a) + costArea(b)) <= 1.8`
 * and `merged.area <= 1_500_000 px` (active for 2..24 consumers; singletons are omitted).
 */
object HieGlassRegionPlanner {
    const val GRID_SNAP_PX = 32
    const val MAX_COST_RATIO = 1.8
    const val MAX_REGION_PIXELS = 1_500_000L
    const val MAX_CONSUMERS = 24

    fun plan(
        input: List<HieGlassRegion>,
        marginPx: Int = 0,
        maxCostRatio: Double = MAX_COST_RATIO,
        maxRegionPixels: Long = MAX_REGION_PIXELS,
    ): List<HieGlassCluster> {
        if (input.size !in 2..MAX_CONSUMERS) return emptyList()
        val m = marginPx.coerceAtLeast(0).toLong()
        fun costArea(r: HieGlassRegion): Long = (r.width + 2L * m) * (r.height + 2L * m)

        val clusters = input.mapIndexed { idx, reg ->
            HieGlassCluster(reg, listOf(idx))
        }.toMutableList()

        while (clusters.size > 1) {
            var bestI = -1
            var bestJ = -1
            var bestCost = Double.MAX_VALUE
            var bestMerged: HieGlassRegion? = null
            for (i in 0 until clusters.size) {
                for (j in i + 1 until clusters.size) {
                    val a = clusters[i].region
                    val b = clusters[j].region
                    val merged = a.union(b)
                    if (merged.area > maxRegionPixels) continue
                    val denom = (costArea(a) + costArea(b)).coerceAtLeast(1L).toDouble()
                    val cost = costArea(merged).toDouble() / denom
                    if (cost <= maxCostRatio && cost < bestCost) {
                        bestCost = cost
                        bestI = i
                        bestJ = j
                        bestMerged = merged
                    }
                }
            }
            if (bestI < 0 || bestMerged == null) break
            val mergedCluster = HieGlassCluster(
                region = bestMerged,
                indices = clusters[bestI].indices + clusters[bestJ].indices,
            )
            clusters.removeAt(bestJ)
            clusters[bestI] = mergedCluster
        }
        return clusters.filter { it.indices.size > 1 }
    }
}

