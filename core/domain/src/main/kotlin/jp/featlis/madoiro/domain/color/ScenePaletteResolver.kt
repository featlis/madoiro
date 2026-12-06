package jp.featlis.madoiro.domain.color

import jp.featlis.madoiro.domain.model.AccentPair
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.TimeScene
import kotlin.math.abs

data class WallpaperBackdropSample(
    val sampleBackgroundsArgb: List<Int>,
    val isDarkOrUnknown: Boolean,
    val primaryColorArgb: Int?,
)

data class ResolvedScenePalette(
    val activeScene: TimeScene,
    val isLight: Boolean,
    val blendFromScene: TimeScene,
    val blendToScene: TimeScene,
    val blendFraction: Float,
    val skyTopArgb: Int,
    val skyMidArgb: Int,
    val skyHorizonArgb: Int,
    val seaTopArgb: Int,
    val seaBottomArgb: Int,
    val mountainFarArgb: Int,
    val mountainNearArgb: Int,
    val celestialArgb: Int,
    val lightPathArgb: Int,
    val orbPrimaryArgb: Int,
    val orbSecondaryArgb: Int,
    val orbClockMaxAlpha: Float,
    val orbSeaMaxAlpha: Float,
    val scrimArgb: Int,
    val scrimAlpha: Float,
    val wallpaperWashArgb: Int,
    val wallpaperWashAlpha: Float,
    val clockGlowArgb: Int,
    val clockGlowAlpha: Float,
    val clockInkArgb: Int,
    val cardSurfaceArgb: Int,
    val cardAlpha: Float,
    val bodyInkArgb: Int,
    val secondaryInkArgb: Int,
    val hintInkArgb: Int,
    val accentPair: AccentPair,
    val accentArgb: Int,
    val onAccentArgb: Int,
    val horizonRibbonColorsArgb: List<Int>,
    val matchedRowLayer1Argb: Int,
    val matchedRowLayer2Argb: Int,
    val backgroundStyle: BackgroundStyle,
    val lightIntensity: LightIntensity,
    val lightMotion: LightMotion,
)

object ScenePaletteResolver {

    private const val MINUTES_PER_DAY = 1440
    private const val HALF_DAY_MINUTES = 720
    private const val TRANSITION_HALF_WINDOW = 15
    private const val HYSTERESIS_MINUTES = 2

    val HORIZON_RIBBON_COLORS_ARGB: List<Int> = listOf(
        0xFF4B79B8.toInt(),
        0xFF8367A8.toInt(),
        0xFFCF7A91.toInt(),
        0xFFE9B872.toInt(),
    )

    private data class SceneSpec(
        val scene: TimeScene,
        val skyTop: Int,
        val skyMid: Int,
        val skyHorizon: Int,
        val seaTop: Int,
        val seaBottom: Int,
        val orbPrimary: Int,
        val orbSecondary: Int,
        val orbClockMediumAlpha: Float,
        val orbClockStrongAlpha: Float,
        val scrim: Int,
        val baseScrimAlpha: Float,
        val clockGlow: Int,
        val clockGlowMediumAlpha: Float,
        val clockGlowStrongAlpha: Float,
        val clockInk: Int,
        val cardSurface: Int,
        val bodyInk: Int,
        val secondaryInk: Int,
        val hintInk: Int,
        val mountainFar: Int,
        val mountainNear: Int,
        val celestial: Int,
        val lightPath: Int,
    )

    private val SPECS: Map<TimeScene, SceneSpec> = mapOf(
        TimeScene.DAWN to SceneSpec(
            scene = TimeScene.DAWN,
            skyTop = 0xFF182034.toInt(),
            skyMid = 0xFF29324B.toInt(),
            skyHorizon = 0xFFC97F8C.toInt(),
            seaTop = 0xFF222D46.toInt(),
            seaBottom = 0xFF131A2B.toInt(),
            orbPrimary = 0xFF4B67A8.toInt(),
            orbSecondary = 0xFFD68096.toInt(),
            orbClockMediumAlpha = 0.08f,
            orbClockStrongAlpha = 0.11f,
            scrim = 0xFF0D1322.toInt(),
            baseScrimAlpha = 0.34f,
            clockGlow = 0xFF5A6BA0.toInt(),
            clockGlowMediumAlpha = 0.10f,
            clockGlowStrongAlpha = 0.14f,
            clockInk = 0xFFF7F3EA.toInt(),
            cardSurface = 0xFF161E30.toInt(),
            bodyInk = 0xFFF2EFE9.toInt(),
            secondaryInk = 0xFFC0C8D8.toInt(),
            hintInk = 0xFFAEBAD0.toInt(),
            mountainFar = 0xFF252D46.toInt(),
            mountainNear = 0xFF192238.toInt(),
            celestial = 0xFFF0A99A.toInt(),
            lightPath = 0xFFD68096.toInt(),
        ),
        TimeScene.MORNING to SceneSpec(
            scene = TimeScene.MORNING,
            skyTop = 0xFFDCE7EC.toInt(),
            skyMid = 0xFFEFECE4.toInt(),
            skyHorizon = 0xFFF7E3C6.toInt(),
            seaTop = 0xFFC7DBE0.toInt(),
            seaBottom = 0xFFB0CAD4.toInt(),
            orbPrimary = 0xFFF2C98A.toInt(),
            orbSecondary = 0xFF9CC6D8.toInt(),
            orbClockMediumAlpha = 0.12f,
            orbClockStrongAlpha = 0.16f,
            scrim = 0xFFF6F2E8.toInt(),
            baseScrimAlpha = 0.22f,
            clockGlow = 0xFFFFFDF7.toInt(),
            clockGlowMediumAlpha = 0.24f,
            clockGlowStrongAlpha = 0.32f,
            clockInk = 0xFF182420.toInt(),
            cardSurface = 0xFFF6F2E8.toInt(),
            bodyInk = 0xFF22302A.toInt(),
            secondaryInk = 0xFF44534D.toInt(),
            hintInk = 0xFF4A5953.toInt(),
            mountainFar = 0xFFB7C6CC.toInt(),
            mountainNear = 0xFF9EB2BA.toInt(),
            celestial = 0xFFFFF2D0.toInt(),
            lightPath = 0xFFF6D7A6.toInt(),
        ),
        TimeScene.DAY to SceneSpec(
            scene = TimeScene.DAY,
            skyTop = 0xFFCAE1F2.toInt(),
            skyMid = 0xFFE5EFF7.toInt(),
            skyHorizon = 0xFFF2F6F8.toInt(),
            seaTop = 0xFFB4D3E4.toInt(),
            seaBottom = 0xFF98BDD4.toInt(),
            orbPrimary = 0xFF7AB6E6.toInt(),
            orbSecondary = 0xFFF2D87A.toInt(),
            orbClockMediumAlpha = 0.12f,
            orbClockStrongAlpha = 0.16f,
            scrim = 0xFFF5F8FA.toInt(),
            baseScrimAlpha = 0.24f,
            clockGlow = 0xFFFFFFFF.toInt(),
            clockGlowMediumAlpha = 0.26f,
            clockGlowStrongAlpha = 0.35f,
            clockInk = 0xFF121E24.toInt(),
            cardSurface = 0xFFF5F8FA.toInt(),
            bodyInk = 0xFF1D2B30.toInt(),
            secondaryInk = 0xFF3E4F56.toInt(),
            hintInk = 0xFF45575E.toInt(),
            mountainFar = 0xFF9AB8CC.toInt(),
            mountainNear = 0xFF7FA4BD.toInt(),
            celestial = 0xFFFFF8DC.toInt(),
            lightPath = 0xFFF5E5A8.toInt(),
        ),
        TimeScene.EVENING to SceneSpec(
            scene = TimeScene.EVENING,
            skyTop = 0xFF1C1B30.toInt(),
            skyMid = 0xFF2B233B.toInt(),
            skyHorizon = 0xFFD87E56.toInt(),
            seaTop = 0xFF262339.toInt(),
            seaBottom = 0xFF161626.toInt(),
            orbPrimary = 0xFFE8945A.toInt(),
            orbSecondary = 0xFFDC7A98.toInt(),
            orbClockMediumAlpha = 0.08f,
            orbClockStrongAlpha = 0.11f,
            scrim = 0xFF100F1E.toInt(),
            baseScrimAlpha = 0.38f,
            clockGlow = 0xFFE8945A.toInt(),
            clockGlowMediumAlpha = 0.09f,
            clockGlowStrongAlpha = 0.12f,
            clockInk = 0xFFFAF4EC.toInt(),
            cardSurface = 0xFF1B192A.toInt(),
            bodyInk = 0xFFF7F1E8.toInt(),
            secondaryInk = 0xFFCCC2D0.toInt(),
            hintInk = 0xFFBCB0C2.toInt(),
            mountainFar = 0xFF332542.toInt(),
            mountainNear = 0xFF221932.toInt(),
            celestial = 0xFFF5A46C.toInt(),
            lightPath = 0xFFE8945A.toInt(),
        ),
        TimeScene.NIGHT to SceneSpec(
            scene = TimeScene.NIGHT,
            skyTop = 0xFF0C131F.toInt(),
            skyMid = 0xFF141E2E.toInt(),
            skyHorizon = 0xFF1E2E42.toInt(),
            seaTop = 0xFF111C28.toInt(),
            seaBottom = 0xFF0A1019.toInt(),
            orbPrimary = 0xFF4D76B8.toInt(),
            orbSecondary = 0xFF7D63AE.toInt(),
            orbClockMediumAlpha = 0.10f,
            orbClockStrongAlpha = 0.14f,
            scrim = 0xFF090F18.toInt(),
            baseScrimAlpha = 0.22f,
            clockGlow = 0xFF4D76B8.toInt(),
            clockGlowMediumAlpha = 0.12f,
            clockGlowStrongAlpha = 0.16f,
            clockInk = 0xFFF2F4F1.toInt(),
            cardSurface = 0xFF141E28.toInt(),
            bodyInk = 0xFFEEF2EE.toInt(),
            secondaryInk = 0xFFB5C3BD.toInt(),
            hintInk = 0xFFA4B5AE.toInt(),
            mountainFar = 0xFF152030.toInt(),
            mountainNear = 0xFF0E1724.toInt(),
            celestial = 0xFFE8EEF5.toInt(),
            lightPath = 0xFF8BA8D6.toInt(),
        ),
    )

    private data class BoundaryTransition(
        val boundaryMinute: Int,
        val fromScene: TimeScene,
        val toScene: TimeScene,
    )

    private val BOUNDARIES = listOf(
        BoundaryTransition(TimeScene.DAWN.startMinuteOfDay, TimeScene.NIGHT, TimeScene.DAWN),
        BoundaryTransition(TimeScene.MORNING.startMinuteOfDay, TimeScene.DAWN, TimeScene.MORNING),
        BoundaryTransition(TimeScene.DAY.startMinuteOfDay, TimeScene.MORNING, TimeScene.DAY),
        BoundaryTransition(TimeScene.EVENING.startMinuteOfDay, TimeScene.DAY, TimeScene.EVENING),
        BoundaryTransition(TimeScene.NIGHT.startMinuteOfDay, TimeScene.EVENING, TimeScene.NIGHT),
    )

    private data class ScheduleSample(
        val fromScene: TimeScene,
        val toScene: TimeScene,
        val blendFraction: Float,
        val dominantScene: TimeScene,
    )

    fun sceneForMinute(minuteOfDay: Int): TimeScene {
        val m = normalizeMinute(minuteOfDay)
        return when {
            m in 300 until 390 -> TimeScene.DAWN
            m in 390 until 600 -> TimeScene.MORNING
            m in 600 until 960 -> TimeScene.DAY
            m in 960 until 1110 -> TimeScene.EVENING
            else -> TimeScene.NIGHT
        }
    }

    fun resolve(
        minuteOfDay: Int,
        settings: AppearanceSettings,
        wallpaperSample: WallpaperBackdropSample? = null,
        previousIsLight: Boolean? = null,
    ): ResolvedScenePalette {
        val normalizedMinute = normalizeMinute(minuteOfDay)
        val schedule = when (settings.sceneMode) {
            SceneMode.AUTO -> resolveSchedule(normalizedMinute, previousIsLight)
            SceneMode.DAWN -> ScheduleSample(TimeScene.DAWN, TimeScene.DAWN, 0f, TimeScene.DAWN)
            SceneMode.MORNING -> ScheduleSample(TimeScene.MORNING, TimeScene.MORNING, 0f, TimeScene.MORNING)
            SceneMode.DAY -> ScheduleSample(TimeScene.DAY, TimeScene.DAY, 0f, TimeScene.DAY)
            SceneMode.EVENING -> ScheduleSample(TimeScene.EVENING, TimeScene.EVENING, 0f, TimeScene.EVENING)
            SceneMode.NIGHT -> ScheduleSample(TimeScene.NIGHT, TimeScene.NIGHT, 0f, TimeScene.NIGHT)
        }

        val fromSpec = SPECS.getValue(schedule.fromScene)
        val toSpec = SPECS.getValue(schedule.toScene)
        val domSpec = SPECS.getValue(schedule.dominantScene)
        val t = schedule.blendFraction

        val skyTop = OklabColor.lerpOklab(fromSpec.skyTop, toSpec.skyTop, t)
        val skyMid = OklabColor.lerpOklab(fromSpec.skyMid, toSpec.skyMid, t)
        val skyHorizon = OklabColor.lerpOklab(fromSpec.skyHorizon, toSpec.skyHorizon, t)
        val seaTop = OklabColor.lerpOklab(fromSpec.seaTop, toSpec.seaTop, t)
        val seaBottom = OklabColor.lerpOklab(fromSpec.seaBottom, toSpec.seaBottom, t)
        val mountainFar = OklabColor.lerpOklab(fromSpec.mountainFar, toSpec.mountainFar, t)
        val mountainNear = OklabColor.lerpOklab(fromSpec.mountainNear, toSpec.mountainNear, t)
        val celestial = OklabColor.lerpOklab(fromSpec.celestial, toSpec.celestial, t)
        val lightPath = OklabColor.lerpOklab(fromSpec.lightPath, toSpec.lightPath, t)
        val orbPrimary = OklabColor.lerpOklab(fromSpec.orbPrimary, toSpec.orbPrimary, t)
        val orbSecondary = OklabColor.lerpOklab(fromSpec.orbSecondary, toSpec.orbSecondary, t)

        val orbClockFrom = scaledOrbAlpha(fromSpec, settings.lightIntensity, settings.lightMotion)
        val orbClockTo = scaledOrbAlpha(toSpec, settings.lightIntensity, settings.lightMotion)
        val orbClockDom = scaledOrbAlpha(domSpec, settings.lightIntensity, settings.lightMotion)
        val orbClockMaxAlpha = minOf(lerpFloat(orbClockFrom, orbClockTo, t), orbClockDom)

        val orbSeaMaxAlpha = if (settings.lightMotion == LightMotion.OFF) {
            0f
        } else {
            0.20f * settings.lightIntensity.scale
        }

        val clockGlowFrom = scaledClockGlowAlpha(fromSpec, settings.lightIntensity)
        val clockGlowTo = scaledClockGlowAlpha(toSpec, settings.lightIntensity)
        val clockGlowDom = scaledClockGlowAlpha(domSpec, settings.lightIntensity)
        val clockGlowAlpha = minOf(lerpFloat(clockGlowFrom, clockGlowTo, t), clockGlowDom)

        val wallpaperWashAlpha = when (settings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> 0f
            BackgroundStyle.WALLPAPER_PHOTO -> if (domSpec.scene.isLight) 0.22f else 0.26f
        }
        val wallpaperWashArgb = skyMid

        val candidateBackgrounds = when (settings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> listOf(skyTop, skyMid)
            BackgroundStyle.WALLPAPER_PHOTO -> {
                val raw = wallpaperSample?.sampleBackgroundsArgb?.takeIf { it.isNotEmpty() }
                    ?: listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt())
                raw.map { bg ->
                    ArgbColor.compositeOver(wallpaperWashArgb.withAlpha(wallpaperWashAlpha), bg.opaque())
                }
            }
        }

        val scrimAlpha = ContrastGuard.solveMinScrimAlpha(
            candidateBaseBackgrounds = candidateBackgrounds,
            scrimArgb = domSpec.scrim,
            baseScrimAlpha = domSpec.baseScrimAlpha,
            clockInkArgb = domSpec.clockInk,
            secondaryInkArgb = domSpec.secondaryInk,
            hintInkArgb = domSpec.hintInk,
            clockGlowArgb = domSpec.clockGlow,
            clockGlowAlpha = clockGlowAlpha,
            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
            orbClockAlpha = orbClockMaxAlpha,
        )

        val cardAlpha = when {
            settings.backgroundStyle == BackgroundStyle.WALLPAPER_PHOTO &&
                domSpec.scene.isLight &&
                (wallpaperSample == null || wallpaperSample.isDarkOrUnknown) -> 0.97f
            else -> 0.90f
        }

        val accentPair = when (settings.accentPreference) {
            AccentPreference.AUTO_WALLPAPER -> OklabColor.snapToAccentPair(wallpaperSample?.primaryColorArgb)
            AccentPreference.MORNING -> AccentPair.MORNING
            AccentPreference.SEA -> AccentPair.SEA
            AccentPreference.EVENING -> AccentPair.EVENING
        }
        val accentArgb = if (domSpec.scene.isLight) accentPair.lightAccentArgb else accentPair.darkAccentArgb
        val onAccentArgb = if (domSpec.scene.isLight) accentPair.lightOnAccentArgb else accentPair.darkOnAccentArgb

        return ResolvedScenePalette(
            activeScene = domSpec.scene,
            isLight = domSpec.scene.isLight,
            blendFromScene = schedule.fromScene,
            blendToScene = schedule.toScene,
            blendFraction = t,
            skyTopArgb = skyTop,
            skyMidArgb = skyMid,
            skyHorizonArgb = skyHorizon,
            seaTopArgb = seaTop,
            seaBottomArgb = seaBottom,
            mountainFarArgb = mountainFar,
            mountainNearArgb = mountainNear,
            celestialArgb = celestial,
            lightPathArgb = lightPath,
            orbPrimaryArgb = orbPrimary,
            orbSecondaryArgb = orbSecondary,
            orbClockMaxAlpha = orbClockMaxAlpha,
            orbSeaMaxAlpha = orbSeaMaxAlpha,
            scrimArgb = domSpec.scrim,
            scrimAlpha = scrimAlpha,
            wallpaperWashArgb = wallpaperWashArgb,
            wallpaperWashAlpha = wallpaperWashAlpha,
            clockGlowArgb = domSpec.clockGlow,
            clockGlowAlpha = clockGlowAlpha,
            clockInkArgb = domSpec.clockInk,
            cardSurfaceArgb = domSpec.cardSurface,
            cardAlpha = cardAlpha,
            bodyInkArgb = domSpec.bodyInk,
            secondaryInkArgb = domSpec.secondaryInk,
            hintInkArgb = domSpec.hintInk,
            accentPair = accentPair,
            accentArgb = accentArgb,
            onAccentArgb = onAccentArgb,
            horizonRibbonColorsArgb = HORIZON_RIBBON_COLORS_ARGB,
            matchedRowLayer1Argb = orbPrimary.withAlpha(0.14f),
            matchedRowLayer2Argb = accentArgb.withAlpha(0.18f),
            backgroundStyle = settings.backgroundStyle,
            lightIntensity = settings.lightIntensity,
            lightMotion = settings.lightMotion,
        )
    }

    private fun resolveSchedule(
        minuteOfDay: Int,
        previousIsLight: Boolean?,
    ): ScheduleSample {
        for (boundary in BOUNDARIES) {
            val delta = signedMinuteDelta(minuteOfDay, boundary.boundaryMinute)
            if (delta in -TRANSITION_HALF_WINDOW..TRANSITION_HALF_WINDOW) {
                val t = (delta + TRANSITION_HALF_WINDOW).toFloat() / (TRANSITION_HALF_WINDOW * 2f)
                val isLight = if (boundary.fromScene.isLight == boundary.toScene.isLight) {
                    boundary.toScene.isLight
                } else if (previousIsLight != null && abs(delta) < HYSTERESIS_MINUTES) {
                    previousIsLight
                } else if (t >= 0.50f) {
                    boundary.toScene.isLight
                } else {
                    boundary.fromScene.isLight
                }
                val dominant = if (isLight == boundary.toScene.isLight) {
                    if (t >= 0.50f || boundary.fromScene.isLight != boundary.toScene.isLight) {
                        boundary.toScene
                    } else {
                        boundary.fromScene
                    }
                } else {
                    boundary.fromScene
                }
                return ScheduleSample(
                    fromScene = boundary.fromScene,
                    toScene = boundary.toScene,
                    blendFraction = t,
                    dominantScene = dominant,
                )
            }
        }
        val steady = sceneForMinute(minuteOfDay)
        return ScheduleSample(
            fromScene = steady,
            toScene = steady,
            blendFraction = 0f,
            dominantScene = steady,
        )
    }

    private fun scaledOrbAlpha(
        spec: SceneSpec,
        intensity: LightIntensity,
        motion: LightMotion,
    ): Float {
        if (motion == LightMotion.OFF) return 0f
        return when (intensity) {
            LightIntensity.WEAK -> 0.65f * spec.orbClockMediumAlpha
            LightIntensity.MEDIUM -> spec.orbClockMediumAlpha
            LightIntensity.STRONG -> spec.orbClockStrongAlpha
        }
    }

    private fun scaledClockGlowAlpha(
        spec: SceneSpec,
        intensity: LightIntensity,
    ): Float {
        return when (intensity) {
            LightIntensity.WEAK -> 0.65f * spec.clockGlowMediumAlpha
            LightIntensity.MEDIUM -> spec.clockGlowMediumAlpha
            LightIntensity.STRONG -> spec.clockGlowStrongAlpha
        }
    }

    private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun normalizeMinute(minuteOfDay: Int): Int {
        val mod = minuteOfDay % MINUTES_PER_DAY
        return if (mod < 0) mod + MINUTES_PER_DAY else mod
    }

    private fun signedMinuteDelta(minute: Int, boundary: Int): Int {
        val diff = (minute - boundary + HALF_DAY_MINUTES + MINUTES_PER_DAY) % MINUTES_PER_DAY - HALF_DAY_MINUTES
        return diff
    }
}
