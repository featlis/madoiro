package jp.featlis.madoiro.domain.color

import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.TimeScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneScheduleTest {

    @Test
    fun `steady ranges map to exact 5 time scenes including midnight wrap`() {
        assertEquals(TimeScene.NIGHT, ScenePaletteResolver.sceneForMinute(0))
        assertEquals(TimeScene.NIGHT, ScenePaletteResolver.sceneForMinute(299))
        assertEquals(TimeScene.DAWN, ScenePaletteResolver.sceneForMinute(300))
        assertEquals(TimeScene.DAWN, ScenePaletteResolver.sceneForMinute(389))
        assertEquals(TimeScene.MORNING, ScenePaletteResolver.sceneForMinute(390))
        assertEquals(TimeScene.MORNING, ScenePaletteResolver.sceneForMinute(599))
        assertEquals(TimeScene.DAY, ScenePaletteResolver.sceneForMinute(600))
        assertEquals(TimeScene.DAY, ScenePaletteResolver.sceneForMinute(959))
        assertEquals(TimeScene.EVENING, ScenePaletteResolver.sceneForMinute(960))
        assertEquals(TimeScene.EVENING, ScenePaletteResolver.sceneForMinute(1109))
        assertEquals(TimeScene.NIGHT, ScenePaletteResolver.sceneForMinute(1110))
        assertEquals(TimeScene.NIGHT, ScenePaletteResolver.sceneForMinute(1439))
        assertEquals(TimeScene.NIGHT, ScenePaletteResolver.sceneForMinute(-1))
        assertEquals(TimeScene.DAWN, ScenePaletteResolver.sceneForMinute(1440 + 300))
    }

    @Test
    fun `30-minute boundary window interpolates from 0 to 1`() {
        val auto = AppearanceSettings(sceneMode = SceneMode.AUTO)

        val start = ScenePaletteResolver.resolve(minuteOfDay = 390 - 15, settings = auto)
        assertEquals(0f, start.blendFraction, 0.0001f)
        assertEquals(TimeScene.DAWN, start.blendFromScene)
        assertEquals(TimeScene.MORNING, start.blendToScene)
        assertFalse(start.isLight)

        val mid = ScenePaletteResolver.resolve(minuteOfDay = 390, settings = auto)
        assertEquals(0.5f, mid.blendFraction, 0.0001f)
        assertTrue(mid.isLight)

        val end = ScenePaletteResolver.resolve(minuteOfDay = 390 + 15, settings = auto)
        assertEquals(1f, end.blendFraction, 0.0001f)
        assertTrue(end.isLight)

        val outside = ScenePaletteResolver.resolve(minuteOfDay = 390 + 16, settings = auto)
        assertEquals(0f, outside.blendFraction, 0.0001f)
        assertEquals(TimeScene.MORNING, outside.activeScene)
    }

    @Test
    fun `polarity hysteresis preserves previous polarity within 2 minutes of polarity boundary`() {
        val auto = AppearanceSettings(sceneMode = SceneMode.AUTO)

        // At 06:30 (390): previous dark -> stays dark at 390 and 391, switches at 392
        val atBoundaryKeepDark = ScenePaletteResolver.resolve(
            minuteOfDay = 390,
            settings = auto,
            previousIsLight = false,
        )
        assertFalse(atBoundaryKeepDark.isLight)
        assertEquals(TimeScene.DAWN, atBoundaryKeepDark.activeScene)

        val plusOneKeepDark = ScenePaletteResolver.resolve(
            minuteOfDay = 391,
            settings = auto,
            previousIsLight = false,
        )
        assertFalse(plusOneKeepDark.isLight)

        val plusTwoSwitchLight = ScenePaletteResolver.resolve(
            minuteOfDay = 392,
            settings = auto,
            previousIsLight = false,
        )
        assertTrue(plusTwoSwitchLight.isLight)
        assertEquals(TimeScene.MORNING, plusTwoSwitchLight.activeScene)

        // At 16:00 (960): previous light -> stays light at 960 and 961, switches at 962
        val eveningKeepLight = ScenePaletteResolver.resolve(
            minuteOfDay = 961,
            settings = auto,
            previousIsLight = true,
        )
        assertTrue(eveningKeepLight.isLight)
        assertEquals(TimeScene.DAY, eveningKeepLight.activeScene)

        val eveningSwitchDark = ScenePaletteResolver.resolve(
            minuteOfDay = 962,
            settings = auto,
            previousIsLight = true,
        )
        assertFalse(eveningSwitchDark.isLight)
        assertEquals(TimeScene.EVENING, eveningSwitchDark.activeScene)
    }

    @Test
    fun `manual scene mode overrides schedule and clears blend`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.EVENING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 780, settings = settings)
        assertEquals(TimeScene.EVENING, palette.activeScene)
        assertEquals(0f, palette.blendFraction, 0.0001f)
        assertFalse(palette.isLight)
    }
}
