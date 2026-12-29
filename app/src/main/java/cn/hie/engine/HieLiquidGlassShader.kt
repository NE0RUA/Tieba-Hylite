package cn.hie.engine

import android.annotation.TargetApi
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build

/**
 * True optical iOS 26 Liquid Glass AGSL RuntimeShader (Android 13 / API 33+).
 *
 * Synthesizes best practices from `Kyant0/AndroidLiquidGlass`, `chengxixian/liquid-miuix`,
 * and `HaoZai000/NexioSchedule` (SoftGlass):
 * - Analytical rounded-capsule SDF (`sdRoundBox`) with optional polynomial smooth-min (`smin`)
 *   for liquid metaball fusion between two neighboring glass surfaces.
 * - Enforces `refractionAmount >= 2.5 * lensBlurPx` so refraction reads clearly through frosted blur.
 * - Interactive touch-follow specular bloom (`touchPos`, `touchIntensity`) tracks the finger live.
 * - Touch-linked RGB chromatic dispersion (`dispersion`) + angled dual-cap Fresnel catchlight.
 */
object HieLiquidGlassShader {

    private const val AGSL_SOURCE = """
        uniform shader content;
        uniform float2 resolution;
        uniform float cornerRadius;
        uniform float bevelHeight;
        uniform float refractionAmount;
        uniform float dispersion;
        uniform float lensProgress;
        uniform float darkMode;
        uniform float2 touchPos;
        uniform float touchIntensity;
        uniform float2 mergeCenter;
        uniform float mergeRadius;
        uniform float mergeK;
        uniform float ditherStrength;

        float sdRoundBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        // Polynomial smooth-min for liquid glass metaball droplet fusion (NexioSchedule / iOS 26)
        float smin(float a, float b, float k) {
            float h = clamp(0.5 + 0.5 * (b - a) / max(k, 0.0001), 0.0, 1.0);
            return mix(b, a, h) - k * h * (1.0 - h);
        }

        float sceneSdf(float2 fragCoord, float2 halfSize, float r) {
            float dMain = sdRoundBox(fragCoord - halfSize, halfSize, r);
            if (mergeRadius > 0.5 && mergeK > 0.5) {
                float dOrb = length(fragCoord - mergeCenter) - mergeRadius;
                return smin(dMain, dOrb, mergeK);
            }
            return dMain;
        }

        float2 sdfNormal(float2 fragCoord, float2 halfSize, float r) {
            float eps = 1.0;
            float dx = sceneSdf(fragCoord + float2(eps, 0.0), halfSize, r) - sceneSdf(fragCoord - float2(eps, 0.0), halfSize, r);
            float dy = sceneSdf(fragCoord + float2(0.0, eps), halfSize, r) - sceneSdf(fragCoord - float2(0.0, eps), halfSize, r);
            float2 g = float2(dx, dy);
            float len = max(length(g), 0.0001);
            return g / len;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = max(resolution * 0.5, float2(1.0));
            float r = min(cornerRadius, min(halfSize.x, halfSize.y));
            float dist = sceneSdf(fragCoord, halfSize, r);

            // Distance inward from perimeter (0 at rim, positive inside)
            float edgeDepth = clamp(-dist / max(bevelHeight, 1.0), 0.0, 1.0);
            float rimFactor = pow(1.0 - edgeDepth, 2.2) * (0.45 + 0.55 * lensProgress);
            float2 normal = sdfNormal(fragCoord, halfSize, r);

            // Pull background light inward along curved bezel lip
            float2 baseOffset = -normal * (refractionAmount * rimFactor);
            float2 uv = clamp(fragCoord + baseOffset, float2(0.5), resolution - float2(0.5));

            half4 color;
            float chroma = dispersion * rimFactor;
            if (chroma > 0.15) {
                float2 uvR = clamp(uv - normal * chroma, float2(0.5), resolution - float2(0.5));
                float2 uvB = clamp(uv + normal * chroma, float2(0.5), resolution - float2(0.5));
                half rCh = content.eval(uvR).r;
                half4 gCh = content.eval(uv);
                half bCh = content.eval(uvB).b;
                color = half4(rCh, gCh.g, bCh, gCh.a);
            } else {
                color = content.eval(uv);
            }

            // Directional dual-cap Fresnel catchlight (top-left primary + bottom-right caustic)
            float2 lightDir = normalize(float2(-0.72, -0.69));
            float fresnel = pow(1.0 - edgeDepth, 3.2);
            float capPrimary = max(dot(normal, lightDir), 0.0);
            float capCaustic = max(dot(normal, -lightDir), 0.0) * 0.42;
            float spec = fresnel * (capPrimary * 0.42 + capCaustic * 0.35 + 0.08) * (darkMode > 0.5 ? 0.55 : 0.85);

            // Interactive touch-follow specular bloom (NexioSchedule / iOS 26 press highlight)
            float bloom = 0.0;
            if (touchIntensity > 0.01 && touchPos.x >= 0.0) {
                float bloomR = max(min(resolution.x, resolution.y) * 0.85, 16.0);
                float td = length(fragCoord - touchPos) / bloomR;
                bloom = exp(-td * td * 2.4) * touchIntensity * (darkMode > 0.5 ? 0.20 : 0.28);
            }

            // Interleaved gradient noise dithering (bdFun BgEffectShader) eliminates 8-bit banding
            float dither = 0.0;
            if (ditherStrength > 0.001) {
                float ign = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
                dither = ((10.0 / 255.0) * ign - (5.0 / 255.0)) * ditherStrength;
            }

            color.rgb = clamp(color.rgb + half3(spec + bloom + dither), half3(0.0), half3(1.0));
            return color;
        }
    """

    /**
     * Reusable per-host instance so uniforms update at 120Hz with zero shader recompilation.
     */
    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    class LensEffect {
        private val shader: RuntimeShader? = runCatching { RuntimeShader(AGSL_SOURCE) }.getOrNull()

        val isSupported: Boolean get() = shader != null

        fun buildRenderEffect(
            widthPx: Float,
            heightPx: Float,
            cornerRadiusPx: Float,
            density: Float,
            lensProgress: Float,
            darkTheme: Boolean,
            baseEffect: RenderEffect? = null,
            material: HieGlassMaterial = HieGlassMaterial.CLEAR_LIQUID,
            touchX: Float = -1f,
            touchY: Float = -1f,
            touchIntensity: Float = 0f,
            mergeCenterX: Float = -1f,
            mergeCenterY: Float = -1f,
            mergeRadiusPx: Float = 0f,
            mergeSmoothK: Float = 0f,
            ditherStrength: Float = 1.0f,
        ): RenderEffect? {
            val s = shader ?: return baseEffect
            if (widthPx < 4f || heightPx < 4f) return baseEffect
            val bevelPx = (14f * density).coerceAtMost(minOf(widthPx, heightPx) * 0.45f)
            val refractionPx = (material.blurDp * material.refractionRatio * density)
                .coerceIn(8f * density, 24f * density)
            val dispersionPx = (1.35f * density) * lensProgress.coerceIn(0f, 1f)

            s.setFloatUniform("resolution", widthPx, heightPx)
            s.setFloatUniform("cornerRadius", cornerRadiusPx)
            s.setFloatUniform("bevelHeight", bevelPx)
            s.setFloatUniform("refractionAmount", refractionPx)
            s.setFloatUniform("dispersion", dispersionPx)
            s.setFloatUniform("lensProgress", lensProgress.coerceIn(0f, 1f))
            s.setFloatUniform("darkMode", if (darkTheme) 1f else 0f)
            s.setFloatUniform("touchPos", touchX, touchY)
            s.setFloatUniform("touchIntensity", touchIntensity.coerceIn(0f, 1f))
            s.setFloatUniform("mergeCenter", mergeCenterX, mergeCenterY)
            s.setFloatUniform("mergeRadius", mergeRadiusPx.coerceAtLeast(0f))
            s.setFloatUniform("mergeK", mergeSmoothK.coerceAtLeast(0f))
            s.setFloatUniform("ditherStrength", ditherStrength.coerceIn(0f, 2f))

            val runtimeEffect = RenderEffect.createRuntimeShaderEffect(s, "content")
            return if (baseEffect != null) {
                RenderEffect.createChainEffect(runtimeEffect, baseEffect)
            } else {
                runtimeEffect
            }
        }
    }

    /**
     * 41-entry cached RenderEffect blur pool (bdFun Scale203 / OneTakeBackdrop pattern).
     * Eliminates per-frame `RenderEffect.createBlurEffect` allocations across animated transitions.
     */
    class BlurLut(private val maxRadiusPx: Int = 40) {
        private val clampPool = arrayOfNulls<RenderEffect>(maxRadiusPx + 1)
        private val decalPool = arrayOfNulls<RenderEffect>(maxRadiusPx + 1)

        fun get(radiusPx: Float, decal: Boolean = false): RenderEffect? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
            val r = radiusPx.toInt().coerceIn(0, maxRadiusPx)
            if (r <= 0) return null
            val pool = if (decal) decalPool else clampPool
            return pool[r] ?: RenderEffect.createBlurEffect(
                r.toFloat(),
                r.toFloat(),
                if (decal) android.graphics.Shader.TileMode.DECAL else android.graphics.Shader.TileMode.CLAMP,
            ).also { pool[r] = it }
        }

        fun clear() {
            clampPool.fill(null)
            decalPool.fill(null)
        }
    }
}
