package jp.featlis.madoiro.ui.light

import androidx.compose.ui.test.junit4.createComposeRule
import jp.featlis.madoiro.domain.model.LightMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeLightPhaseControllerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `shouldRunHomeLightAnimation is true only when animated non-ambient no-overlay and DRIFT`() {
        assertTrue(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = true,
                isAmbient = false,
                hasActiveOverlay = false,
                lightMotion = LightMotion.DRIFT,
            ),
        )
        assertFalse(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = false,
                isAmbient = false,
                hasActiveOverlay = false,
                lightMotion = LightMotion.DRIFT,
            ),
        )
        assertFalse(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = true,
                isAmbient = true,
                hasActiveOverlay = false,
                lightMotion = LightMotion.DRIFT,
            ),
        )
        assertFalse(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = true,
                isAmbient = false,
                hasActiveOverlay = true,
                lightMotion = LightMotion.DRIFT,
            ),
        )
        assertFalse(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = true,
                isAmbient = false,
                hasActiveOverlay = false,
                lightMotion = LightMotion.STATIC,
            ),
        )
        assertFalse(
            shouldRunHomeLightAnimation(
                allowInfiniteAnimations = true,
                isAmbient = false,
                hasActiveOverlay = false,
                lightMotion = LightMotion.OFF,
            ),
        )
    }

    @Test
    fun `quantizePhase wraps to unit range and increases monotonically per cycle`() {
        var previous = -1f
        for (i in 0 until 30) {
            val raw = i.toFloat() / 30f + 0.001f
            val q = quantizePhase(raw, steps = 30)
            assertTrue("Expected $q in 0..1", q in 0f..1f)
            assertTrue("Expected $q >= $previous", q >= previous)
            previous = q
        }
        assertEquals(0.95f, quantizePhase(-0.01f, steps = 20), 0.0001f)
    }

    @Test
    fun `rememberHomeLightPhases returns static finite phases when inactive`() {
        var captured: HomeLightPhases? = null
        composeRule.setContent {
            captured = rememberHomeLightPhases(isActive = false)
        }
        composeRule.waitForIdle()
        val phases = captured!!
        assertFalse(phases.isAnimated)
        assertEquals(0.14f, phases.orbPhase(), 0.0001f)
        assertEquals(0.25f, phases.seaPathPhase(), 0.0001f)
        assertEquals(0.5f, phases.clockGlowBreath(), 0.0001f)
        assertEquals(0.35f, phases.horizonShimmerPhase(), 0.0001f)
        assertEquals(0.2f, phases.searchBorderPhase(), 0.0001f)
    }
}
