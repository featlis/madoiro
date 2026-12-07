package jp.featlis.madoiro.ui.light

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.SceneMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class FluentSurfaceApi26Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `fluentSurface and behindSheetBlur render safely on API 26 fallback without crash`() {
        val palette = ScenePaletteResolver.resolve(
            minuteOfDay = 1320,
            settings = AppearanceSettings(sceneMode = SceneMode.NIGHT),
        )
        composeRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .fluentBehindSheetBlur(
                        blurProgress = { 1f },
                        animationsEnabled = true,
                        lightMotion = LightMotion.DRIFT,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .coloredGlowShadow(
                            glowColor = androidx.compose.ui.graphics.Color(palette.orbPrimaryArgb),
                            cornerRadius = 18.dp,
                            elevation = 8.dp,
                        )
                        .fluentSurface(
                            palette = palette,
                            shape = RoundedCornerShape(18.dp),
                            variant = FluentSurfaceVariant.ACRYLIC_SHEET,
                        ),
                ) {
                    Text("API26 Fluent OK")
                }
            }
        }

        composeRule.onNodeWithText("API26 Fluent OK").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FluentSurfaceApi34Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `fluentBehindSheetBlur with RenderEffect and jank guard fallback render safely on API 34`() {
        val palette = ScenePaletteResolver.resolve(
            minuteOfDay = 480,
            settings = AppearanceSettings(sceneMode = SceneMode.MORNING),
        )
        val jankGuard = FluentBlurJankGuard()

        composeRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .fluentBehindSheetBlur(
                        blurProgress = { 1f },
                        animationsEnabled = true,
                        lightMotion = LightMotion.DRIFT,
                        jankGuard = jankGuard,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .fluentSurface(
                            palette = palette,
                            shape = RoundedCornerShape(18.dp),
                            variant = FluentSurfaceVariant.MICA_SHEET,
                        ),
                ) {
                    Text("API34 Fluent OK")
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("API34 Fluent OK").assertIsDisplayed()
        assertFalse(jankGuard.isJankFallbackActive)

        repeat(FluentBlurJankGuard.CONSECUTIVE_SLOW_FRAMES_TO_FALLBACK - 1) {
            jankGuard.recordFrameDeltaMs(40f)
        }
        assertFalse(jankGuard.isJankFallbackActive)

        jankGuard.recordFrameDeltaMs(40f)
        assertTrue(jankGuard.isJankFallbackActive)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("API34 Fluent OK").assertIsDisplayed()
    }
}
