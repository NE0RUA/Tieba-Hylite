package com.huanchengfly.tieba.post

import cn.hie.engine.HieCommentWaveHelper
import cn.hie.engine.HieDockScrollCollapseAccumulator
import cn.hie.engine.HieGlassRegion
import cn.hie.engine.HieGlassRegionPlanner
import cn.hie.engine.HieGlassShadowPreset
import cn.hie.engine.HieHyperMixTint
import cn.hie.engine.HieRotationSpec
import cn.hie.engine.HieScale203
import cn.hie.engine.HieSpring
import cn.hie.engine.Spring1D
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HieAndMviUnitTest {

    @Test
    fun hieSpringPresetsHaveValidPhysicsParameters() {
        val presets = listOf(
            HieSpring.ONE_SHOT_EXPAND,
            HieSpring.ONE_SHOT_COLLAPSE,
            HieSpring.ONE_SHOT_FAST_SETTLE,
            HieSpring.SMOOTH,
            HieSpring.SNAPPY,
            HieSpring.BOUNCY,
            HieSpring.LIQUID_LENS,
            HieSpring.INTERACTIVE_TRACK,
            HieSpring.ROTATION,
            HieSpring.ROTATION_ALPHA,
            HieSpring.DOCK_STACK,
            HieSpring.SEARCH_CONTENT,
            HieSpring.SEARCH_TAB_BAR,
        )
        for (preset in presets) {
            assertTrue("omega0 must be finite and positive for $preset", preset.omega0.isFinite() && preset.omega0 > 0f)
            assertTrue("dampingRatio must be finite and positive for $preset", preset.dampingRatio.isFinite() && preset.dampingRatio > 0f)
            assertTrue("stiffness must be finite and positive for $preset", preset.stiffness.isFinite() && preset.stiffness > 0f)
            assertTrue("damping must be finite and positive for $preset", preset.damping.isFinite() && preset.damping > 0f)
        }
    }

    @Test
    fun spring1DConvergesSmoothlyWithoutNaN() {
        val presets = listOf(
            HieSpring.ONE_SHOT_EXPAND,
            HieSpring.ONE_SHOT_COLLAPSE,
            HieSpring.SMOOTH,
            HieSpring.SNAPPY,
            HieSpring.LIQUID_LENS,
            HieSpring.DOCK_STACK,
            HieSpring.SEARCH_CONTENT,
            HieSpring.SEARCH_TAB_BAR,
        )
        val dt = 1f / 60f
        for (preset in presets) {
            val spring = Spring1D(initial = 0f, spring = preset)
            spring.retarget(newTarget = 100f, preserveVelocity = false)
            var moving = true
            repeat(90) { // 1.5s at 60Hz
                moving = spring.step(dt)
                assertTrue("value NaN/Inf for $preset", spring.value.isFinite())
                assertTrue("velocity NaN/Inf for $preset", spring.velocity.isFinite())
            }
            assertFalse("Spring $preset should settle within 1.5s (value=${spring.value}, v=${spring.velocity})", moving)
            assertEquals(100f, spring.value, 0.3f)
        }
    }

    @Test
    fun scale203AnisotropicCurvesAndFadeBehaveCorrectly() {
        assertEquals(0f, HieScale203.horizontalCenter(0f), 1e-5f)
        assertEquals(1f, HieScale203.horizontalCenter(1f), 1e-5f)
        assertEquals(0f, HieScale203.widthProgress(0f), 1e-5f)
        assertEquals(1f, HieScale203.widthProgress(1f), 1e-5f)
        assertEquals(0f, HieScale203.heightProgress(0f), 1e-5f)
        assertEquals(1f, HieScale203.heightProgress(1f), 1e-5f)
        assertTrue(HieScale203.widthProgress(0.5f) > 0.5f)
        assertTrue(HieScale203.heightProgress(0.5f) < 0.5f)
        assertEquals(1f, HieScale203.windowOpenProgress(HieScale203.WINDOW_OPEN_MS / 1000f), 1e-4f)
        assertEquals(0f, HieScale203.criticallyDampedFade(0f), 1e-5f)
        assertTrue(HieScale203.criticallyDampedFade(0.2f) > 0.99f)
        assertTrue(HieScale203.textFoldDurationMs(200f, expanded = true) > HieScale203.textFoldDurationMs(200f, expanded = false))
    }

    @Test
    fun rotationSpecMatchesHyperOs408Timings() {
        assertEquals(485, HieRotationSpec.solveDurationMs(HieRotationSpec.ROTATION_DAMPING, HieRotationSpec.ROTATION_RESPONSE))
        assertEquals(237, HieRotationSpec.solveDurationMs(HieRotationSpec.ALPHA_DAMPING, HieRotationSpec.ALPHA_RESPONSE))
        assertEquals(0.94f, HieRotationSpec.flip180Scale(1f / 3f), 1e-4f)
        assertEquals(1f, HieRotationSpec.flip180Scale(0f), 1e-4f)
        assertEquals(1f, HieRotationSpec.flip180Scale(1f), 1e-4f)
    }

    @Test
    fun glassRegionPlannerAndShadowsAndHyperMixAreValid() {
        assertFalse(HieGlassShadowPreset.NONE.hasVisibleShadow)
        assertTrue(HieGlassShadowPreset.BALANCED_DIFFUSE.hasVisibleShadow)
        assertTrue(HieGlassShadowPreset.TOP_BAR_DIFFUSE.hasVisibleShadow)

        val clusters = HieGlassRegionPlanner.plan(
            listOf(
                HieGlassRegion(0, 0, 120, 64),
                HieGlassRegion(128, 0, 240, 64),
                HieGlassRegion(0, 1800, 300, 1880),
            ),
            marginPx = 32,
        )
        assertEquals(1, clusters.size)
        assertEquals(listOf(0, 1), clusters[0].indices)

        val tinted = HieHyperMixTint.applyTint(0xFFFFFFFF.toInt(), 0xFF0000FF.toInt(), 0.5f)
        assertEquals(0xFF, (tinted ushr 24) and 0xFF)
        assertEquals(0xFF, tinted and 0xFF)
        assertTrue(((tinted ushr 16) and 0xFF) in 126..128)
    }

    @Test
    fun dockScrollAccumulatorEnforcesUserInputAndHysteresis() {
        val acc = HieDockScrollCollapseAccumulator(thresholdPx = 18f)
        assertFalse(acc.onConsumedScroll(30f, fromUserInput = false))
        assertFalse(acc.collapsed)
        assertFalse(acc.onConsumedScroll(10f, fromUserInput = true))
        assertFalse(acc.collapsed)
        assertTrue(acc.onConsumedScroll(10f, fromUserInput = true))
        assertTrue(acc.collapsed)
        // Reversal resets immediately
        assertFalse(acc.onConsumedScroll(-10f, fromUserInput = true))
        assertTrue(acc.collapsed)
        assertTrue(acc.onConsumedScroll(-12f, fromUserInput = true))
        assertFalse(acc.collapsed)
    }

    @Test
    fun commentWaveHelperBoundsAndResets() {
        val wave = HieCommentWaveHelper(maxOffsetPx = 12f)
        assertEquals(0f, wave.sampleOffsetPx(distance = 0, progress = 0.5f), 1e-5f)
        assertEquals(0f, wave.sampleOffsetPx(distance = 9, progress = 0.5f), 1e-5f)
        val peak = wave.sampleOffsetPx(distance = 1, progress = 0.325f)
        assertTrue("Expected positive peak near 12px, got $peak", peak > 11f && peak <= 12f)
        wave.reset()
        assertFalse(wave.active)
    }

    @Test
    fun spring1DRetargetPreservesLiveVelocity() {
        val spring = Spring1D(initial = 0f, spring = HieSpring.SNAPPY)
        spring.retarget(100f)
        repeat(4) { spring.step(1f / 60f) }
        val midVelocity = spring.velocity
        assertTrue("Expected positive mid-flight velocity", midVelocity > 0f)
        spring.retarget(200f, preserveVelocity = true)
        assertEquals(midVelocity, spring.velocity, 1e-4f)
    }

    @Test
    fun rubberBandFormulaIsBoundedMonotonicAndAntisymmetric() {
        fun rubberBand(offset: Float, dimension: Float, coefficient: Float = 0.55f): Float {
            if (offset == 0f || dimension <= 0f) return 0f
            val absOff = abs(offset)
            val sign = if (offset >= 0f) 1f else -1f
            return sign * (1f - (1f / ((absOff * coefficient / dimension) + 1f))) * dimension
        }

        val dim = 360f
        var prev = 0f
        for (x in listOf(10f, 50f, 150f, 400f, 2000f, 10000f)) {
            val pos = rubberBand(x, dim)
            val neg = rubberBand(-x, dim)
            assertTrue("Expected monotonic increase at $x", pos > prev)
            assertTrue("Expected bounded below $dim at $x, got $pos", pos < dim)
            assertEquals("Expected antisymmetry at $x", -pos, neg, 1e-4f)
            prev = pos
        }
    }

    private sealed interface TestIntent {
        data object Init : TestIntent
        data object Load : TestIntent
    }

    private data class TestState(
        val initSeen: Boolean = false,
        val loadSeen: Boolean = false,
    )

    @Test
    fun bufferedChannelAndReplaySharedFlowNeverDropEarlyIntents() = runBlocking {
        repeat(50) { iteration ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val intentChannel = Channel<TestIntent>(Channel.UNLIMITED)
                val intentFlow = MutableSharedFlow<TestIntent>(
                    replay = 16,
                    extraBufferCapacity = 64,
                )

                val stateFlow = merge(
                    intentFlow.filterIsInstance<TestIntent.Init>(),
                    intentFlow.filterIsInstance<TestIntent.Load>(),
                )
                    .scan(TestState()) { state, intent ->
                        when (intent) {
                            TestIntent.Init -> state.copy(initSeen = true)
                            TestIntent.Load -> state.copy(loadSeen = true)
                        }
                    }
                    .flowOn(Dispatchers.IO)
                    .stateIn(scope, SharingStarted.Eagerly, TestState())

                scope.launch(Dispatchers.IO) {
                    for (intent in intentChannel) {
                        intentFlow.emit(intent)
                    }
                }

                // Immediately send back-to-back Init + Load before IO merge branches finish subscribing.
                intentChannel.trySend(TestIntent.Init)
                intentChannel.trySend(TestIntent.Load)

                val finalState = withTimeout(2_000L) {
                    stateFlow.first { it.initSeen && it.loadSeen }
                }
                assertTrue("Iteration $iteration dropped Init", finalState.initSeen)
                assertTrue("Iteration $iteration dropped Load", finalState.loadSeen)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun oneShotMorphRegistryBindsOnceAndPersistsForPop() {
        com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.clearForTest()
        val rect = androidx.compose.ui.geometry.Rect(24f, 300f, 1056f, 680f)
        com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.captureOrigin(
            rectInWindow = rect,
            cornerRadiusPx = 54f,
            nowMs = 1000L,
        )
        val bound = com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.bindEntry("entry-1", nowMs = 1050L)
        assertEquals(rect, bound?.rectInWindow)
        // Pending origin is consumed so another unrelated entry won't steal it.
        assertEquals(null, com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.bindEntry("entry-2", nowMs = 1060L))
        // Pop/recompose lookup still finds the original card for entry-1.
        assertEquals(rect, com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.originForEntry("entry-1")?.rectInWindow)
        com.huanchengfly.tieba.post.ui.common.hie.HieOneShotMorphRegistry.clearForTest()
    }

    @Test
    fun oneShotMorphFrameMatchesExactOriginAndFullScreenWithoutDistortion() {
        val origin = androidx.compose.ui.geometry.Rect(36f, 400f, 1044f, 760f)
        val start = com.huanchengfly.tieba.post.ui.common.hie.computeHieOneShotFrame(
            originRect = origin,
            originCornerPx = 54f,
            containerWidthPx = 1080f,
            containerHeightPx = 2400f,
            screenCornerPx = 96f,
            rawProgress = 0f,
        )
        assertEquals(origin.left, start.leftPx, 0.5f)
        assertEquals(origin.top, start.topPx, 0.5f)
        assertEquals(origin.width, start.widthPx, 0.5f)
        assertEquals(origin.height, start.heightPx, 0.5f)
        assertEquals(origin.width, start.clipWidthPx * start.contentScale, 0.5f)
        assertEquals(origin.height, start.clipHeightPx * start.contentScale, 0.5f)

        val end = com.huanchengfly.tieba.post.ui.common.hie.computeHieOneShotFrame(
            originRect = origin,
            originCornerPx = 54f,
            containerWidthPx = 1080f,
            containerHeightPx = 2400f,
            screenCornerPx = 96f,
            rawProgress = 1f,
        )
        assertEquals(0f, end.leftPx, 0.5f)
        assertEquals(0f, end.topPx, 0.5f)
        assertEquals(1080f, end.widthPx, 0.5f)
        assertEquals(2400f, end.heightPx, 0.5f)
        assertEquals(1f, end.contentScale, 1e-4f)
        assertEquals(96f, end.cornerRadiusPx, 0.5f)
    }

    @Test
    fun oneShotMorphFrameHandlesZeroTinyAndOvershootInputsWithoutCrashing() {
        val cases = listOf(
            // Exact crash reproduction from v1.2.0-fix: graphicsLayer evaluated before layout (0x0)
            Triple(androidx.compose.ui.geometry.Rect(36f, 400f, 1044f, 760f), 0f to 0f, 0f),
            Triple(androidx.compose.ui.geometry.Rect(36f, 400f, 1044f, 760f), 12f to 18f, 0.4f),
            Triple(androidx.compose.ui.geometry.Rect(-500f, -500f, -400f, -400f), 1080f to 2400f, -0.05f),
            Triple(androidx.compose.ui.geometry.Rect(36f, 400f, 1044f, 760f), 1080f to 2400f, 1.08f),
            Triple(androidx.compose.ui.geometry.Rect(Float.NaN, Float.NaN, Float.NaN, Float.NaN), Float.NaN to Float.NaN, Float.NaN),
        )
        for ((rect, size, progress) in cases) {
            val frame = com.huanchengfly.tieba.post.ui.common.hie.computeHieOneShotFrame(
                originRect = rect,
                originCornerPx = 54f,
                containerWidthPx = size.first,
                containerHeightPx = size.second,
                screenCornerPx = 96f,
                rawProgress = progress,
            )
            assertTrue("Expected finite widthPx, got ${frame.widthPx}", frame.widthPx.isFinite() && frame.widthPx >= 1f)
            assertTrue("Expected finite heightPx, got ${frame.heightPx}", frame.heightPx.isFinite() && frame.heightPx >= 1f)
            assertTrue("Expected valid contentScale, got ${frame.contentScale}", frame.contentScale in 0.05f..1f)
            assertTrue("Expected finite clipWidthPx, got ${frame.clipWidthPx}", frame.clipWidthPx.isFinite() && frame.clipWidthPx >= 1f)
            assertTrue("Expected finite clipHeightPx, got ${frame.clipHeightPx}", frame.clipHeightPx.isFinite() && frame.clipHeightPx >= 1f)
        }
    }

    @Test
    fun photoPreviewFrameMatchesExactOriginAndCentersTallImagesWithoutOverflow() {
        val origin = com.huanchengfly.tieba.post.ui.widgets.compose.computePhotoPreviewFrame(
            originLeftPx = 42f,
            originTopPx = 618f,
            originWidthPx = 310f,
            originHeightPx = 310f,
            overlayWidthPx = 1080f,
            overlayHeightPx = 2400f,
            widthFraction = 0.84f,
            imageAspectRatio = 1.5f,
            rawProgress = 0f,
        )
        assertEquals(42f, origin.leftPx, 1e-3f)
        assertEquals(618f, origin.topPx, 1e-3f)
        assertEquals(310f, origin.widthPx, 1e-3f)
        assertEquals(310f, origin.heightPx, 1e-3f)
        assertEquals(8f, origin.cornerRadiusDp, 1e-3f)

        // Very tall portrait photo (3:1 height:width) must stay within 82% viewport height and stay centered
        val tallSettled = com.huanchengfly.tieba.post.ui.widgets.compose.computePhotoPreviewFrame(
            originLeftPx = 42f,
            originTopPx = 618f,
            originWidthPx = 310f,
            originHeightPx = 310f,
            overlayWidthPx = 1080f,
            overlayHeightPx = 2400f,
            widthFraction = 0.84f,
            imageAspectRatio = 3.0f,
            rawProgress = 1f,
        )
        assertEquals(2400f * 0.82f, tallSettled.heightPx, 0.5f)
        assertEquals(tallSettled.heightPx / 3.0f, tallSettled.widthPx, 0.5f)
        assertEquals(540f, tallSettled.leftPx + tallSettled.widthPx * 0.5f, 0.5f)
        assertEquals(1200f, tallSettled.topPx + tallSettled.heightPx * 0.5f, 0.5f)
        assertEquals(14f, tallSettled.cornerRadiusDp, 1e-3f)
    }
}
