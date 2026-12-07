package jp.featlis.madoiro.domain.color

import jp.featlis.madoiro.domain.model.AccentPair
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LightColorMode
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
    val orbPrimaryCoreArgb: Int,
    val orbSecondaryCoreArgb: Int,
    val lightPathCoreArgb: Int,
    val clockGlowCoreArgb: Int,
    val orbClockMaxAlpha: Float,
    val orbSeaMaxAlpha: Float,
    val glowHaloScale: Float,
    val glowCoreBoost: Float,
    val scrimArgb: Int,
    val scrimAlpha: Float,
    val textProtectionScrimAlpha: Float,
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
    val lightSpectrumArgb: List<Int>,
    val matchedRowLayer1Argb: Int,
    val matchedRowLayer2Argb: Int,
    val backgroundStyle: BackgroundStyle,
    val lightIntensity: LightIntensity,
    val lightMotion: LightMotion,
    val lightColorMode: LightColorMode,
    val wallpaperBrightness: Float,
    val wallpaperOverlayOpacity: Float,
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

    private val SCENE_SPECTRA: Map<TimeScene, List<Int>> = mapOf(
        TimeScene.DAWN to listOf(
            0xFF4B67A8.toInt(),
            0xFF8367A8.toInt(),
            0xFFD68096.toInt(),
            0xFFF0A99A.toInt(),
        ),
        TimeScene.MORNING to listOf(
            0xFF9CC6D8.toInt(),
            0xFFD68096.toInt(),
            0xFFF2C98A.toInt(),
            0xFFF6D7A6.toInt(),
        ),
        TimeScene.DAY to listOf(
            0xFF7AB6E6.toInt(),
            0xFF4B79B8.toInt(),
            0xFFF2D87A.toInt(),
            0xFFF5E5A8.toInt(),
        ),
        TimeScene.EVENING to listOf(
            0xFF7D63AE.toInt(),
            0xFFDC7A98.toInt(),
            0xFFE8945A.toInt(),
            0xFFF5A46C.toInt(),
        ),
        TimeScene.NIGHT to listOf(
            0xFF36558F.toInt(),
            0xFF4D76B8.toInt(),
            0xFF7D63AE.toInt(),
            0xFF8BA8D6.toInt(),
        ),
    )

    private val FIXED_SEA_SPECTRUM: List<Int> = listOf(
        0xFF256857.toInt(),
        0xFF3F9485.toInt(),
        0xFF6FD1B8.toInt(),
        0xFF9CC6D8.toInt(),
    )

    private data class CacheKey(
        val steadyScene: TimeScene?,
        val boundaryMinute: Int?,
        val settings: AppearanceSettings,
        val wallpaperSample: WallpaperBackdropSample?,
        val previousIsLight: Boolean?,
    )

    @Volatile
    private var lastResolvedCache: Pair<CacheKey, ResolvedScenePalette>? = null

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
            orbClockMediumAlpha = 0.11f,
            orbClockStrongAlpha = 0.16f,
            scrim = 0xFF0D1322.toInt(),
            baseScrimAlpha = 0.34f,
            clockGlow = 0xFF5A6BA0.toInt(),
            clockGlowMediumAlpha = 0.14f,
            clockGlowStrongAlpha = 0.21f,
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
            orbClockMediumAlpha = 0.18f,
            orbClockStrongAlpha = 0.25f,
            scrim = 0xFFF6F2E8.toInt(),
            baseScrimAlpha = 0.22f,
            clockGlow = 0xFFFFFDF7.toInt(),
            clockGlowMediumAlpha = 0.32f,
            clockGlowStrongAlpha = 0.44f,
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
            orbClockMediumAlpha = 0.19f,
            orbClockStrongAlpha = 0.26f,
            scrim = 0xFFF5F8FA.toInt(),
            baseScrimAlpha = 0.24f,
            clockGlow = 0xFFFFFFFF.toInt(),
            clockGlowMediumAlpha = 0.35f,
            clockGlowStrongAlpha = 0.46f,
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
            orbClockMediumAlpha = 0.10f,
            orbClockStrongAlpha = 0.14f,
            scrim = 0xFF100F1E.toInt(),
            baseScrimAlpha = 0.38f,
            clockGlow = 0xFFE8945A.toInt(),
            clockGlowMediumAlpha = 0.12f,
            clockGlowStrongAlpha = 0.17f,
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
            orbClockMediumAlpha = 0.14f,
            orbClockStrongAlpha = 0.19f,
            scrim = 0xFF090F18.toInt(),
            baseScrimAlpha = 0.22f,
            clockGlow = 0xFF4D76B8.toInt(),
            clockGlowMediumAlpha = 0.17f,
            clockGlowStrongAlpha = 0.24f,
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
            m in TimeScene.DAWN.startMinuteOfDay until TimeScene.MORNING.startMinuteOfDay -> TimeScene.DAWN
            m in TimeScene.MORNING.startMinuteOfDay until TimeScene.DAY.startMinuteOfDay -> TimeScene.MORNING
            m in TimeScene.DAY.startMinuteOfDay until TimeScene.EVENING.startMinuteOfDay -> TimeScene.DAY
            m in TimeScene.EVENING.startMinuteOfDay until TimeScene.NIGHT.startMinuteOfDay -> TimeScene.EVENING
            else -> TimeScene.NIGHT
        }
    }

    private fun Float.finiteOrDefault(default: Float, min: Float, max: Float): Float {
        return if (isFinite()) coerceIn(min, max) else default
    }

    fun resolve(
        minuteOfDay: Int,
        settings: AppearanceSettings,
        wallpaperSample: WallpaperBackdropSample? = null,
        previousIsLight: Boolean? = null,
    ): ResolvedScenePalette {
        val normalizedMinute = normalizeMinute(minuteOfDay)
        val normalizedSettings = if (settings.backgroundStyle == BackgroundStyle.BEPPU_BAY) {
            settings.copy(wallpaperBrightness = 0f, wallpaperOverlayOpacity = 1f)
        } else {
            settings.copy(
                wallpaperBrightness = settings.wallpaperBrightness.finiteOrDefault(0f, -0.50f, 0.50f),
                wallpaperOverlayOpacity = settings.wallpaperOverlayOpacity.finiteOrDefault(0.50f, 0f, 1f),
            )
        }
        val cacheKey = buildCacheKey(normalizedMinute, normalizedSettings, wallpaperSample, previousIsLight)
        lastResolvedCache?.let { (cachedKey, cachedPalette) ->
            if (cachedKey == cacheKey) {
                return cachedPalette
            }
        }

        val schedule = when (normalizedSettings.sceneMode) {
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

        val lightSpectrum = resolveLightSpectrum(
            mode = normalizedSettings.lightColorMode,
            fromScene = schedule.fromScene,
            toScene = schedule.toScene,
            blendFraction = t,
        )
        val (orbPrimary, orbSecondary, lightPath) = if (normalizedSettings.lightColorMode == LightColorMode.TIME_SCENE) {
            Triple(
                OklabColor.lerpOklab(fromSpec.orbPrimary, toSpec.orbPrimary, t),
                OklabColor.lerpOklab(fromSpec.orbSecondary, toSpec.orbSecondary, t),
                OklabColor.lerpOklab(fromSpec.lightPath, toSpec.lightPath, t),
            )
        } else {
            Triple(
                lightSpectrum[1],
                lightSpectrum[2],
                lightSpectrum.last(),
            )
        }

        val effectiveClockGlowColor = if (normalizedSettings.lightColorMode == LightColorMode.TIME_SCENE) {
            domSpec.clockGlow
        } else if (domSpec.scene.isLight) {
            OklabColor.lerpOklab(domSpec.clockGlow, lightSpectrum.first(), 0.28f)
        } else {
            OklabColor.lerpOklab(domSpec.clockGlow, lightSpectrum.first(), 0.35f)
        }

        val rawOrbClockFrom = scaledOrbAlpha(fromSpec, normalizedSettings.lightIntensity, normalizedSettings.lightMotion)
        val rawOrbClockTo = scaledOrbAlpha(toSpec, normalizedSettings.lightIntensity, normalizedSettings.lightMotion)
        var orbClockMaxAlpha = lerpFloat(rawOrbClockFrom, rawOrbClockTo, t)

        val orbSeaMaxAlpha = if (normalizedSettings.lightMotion == LightMotion.OFF) {
            0f
        } else {
            when (normalizedSettings.lightIntensity) {
                LightIntensity.WEAK -> 0.34f
                LightIntensity.MEDIUM -> 0.62f
                LightIntensity.STRONG -> 0.88f
            }
        }
        val glowHaloScale = when (normalizedSettings.lightIntensity) {
            LightIntensity.WEAK -> 0.88f
            LightIntensity.MEDIUM -> 1.20f
            LightIntensity.STRONG -> 1.56f
        }
        val glowCoreBoost = when (normalizedSettings.lightIntensity) {
            LightIntensity.WEAK -> 0.65f
            LightIntensity.MEDIUM -> 0.92f
            LightIntensity.STRONG -> 1.22f
        }

        val clockGlowFrom = scaledClockGlowAlpha(fromSpec, normalizedSettings.lightIntensity)
        val clockGlowTo = scaledClockGlowAlpha(toSpec, normalizedSettings.lightIntensity)
        var clockGlowAlpha = lerpFloat(clockGlowFrom, clockGlowTo, t)

        val orbPrimaryCore = OklabColor.liftGlowCore(orbPrimary, isLightScene = domSpec.scene.isLight)
        val orbSecondaryCore = OklabColor.liftGlowCore(orbSecondary, isLightScene = domSpec.scene.isLight)
        val lightPathCore = OklabColor.liftGlowCore(
            argb = lightPath,
            isLightScene = domSpec.scene.isLight,
            luminanceLift = if (domSpec.scene.isLight) 0.16 else 0.28,
        )
        val clockGlowCore = OklabColor.liftGlowCore(
            argb = effectiveClockGlowColor,
            isLightScene = domSpec.scene.isLight,
            luminanceLift = if (domSpec.scene.isLight) 0.12 else 0.22,
        )

        val effectiveBrightness = normalizedSettings.wallpaperBrightness
        val effectiveOverlayOpacity = normalizedSettings.wallpaperOverlayOpacity

        val wallpaperWashAlpha = when (normalizedSettings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> 0f
            BackgroundStyle.WALLPAPER_PHOTO -> (if (domSpec.scene.isLight) 0.24f else 0.28f) * effectiveOverlayOpacity
        }
        val wallpaperWashArgb = skyMid

        val candidateSkyBackgrounds = when (normalizedSettings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> listOf(skyTop, skyMid)
            BackgroundStyle.WALLPAPER_PHOTO -> {
                val unknownFallback = if (domSpec.scene.isLight) {
                    listOf(0xFFDED8CE.toInt(), 0xFFB8C2C6.toInt())
                } else {
                    listOf(0xFF28303D.toInt(), 0xFF424A56.toInt())
                }
                val raw = wallpaperSample?.sampleBackgroundsArgb?.takeIf { it.isNotEmpty() }
                    ?: unknownFallback
                raw.map { bg ->
                    val brightened = applyWallpaperBrightness(bg, effectiveBrightness)
                    if (wallpaperWashAlpha > 0f) {
                        ArgbColor.compositeOver(wallpaperWashArgb.withAlpha(wallpaperWashAlpha), brightened)
                    } else {
                        brightened
                    }
                }
            }
        }
        val expandedTextCandidates = when (normalizedSettings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> listOf(skyTop, skyMid, skyHorizon)
            BackgroundStyle.WALLPAPER_PHOTO -> candidateSkyBackgrounds
        }

        val baseScrimAlpha = when (normalizedSettings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> domSpec.baseScrimAlpha
            BackgroundStyle.WALLPAPER_PHOTO -> domSpec.baseScrimAlpha * effectiveOverlayOpacity
        }

        val safeCap = solveSafeClockGlowCap(
            candidateBaseBackgrounds = expandedTextCandidates,
            scrimArgb = domSpec.scrim,
            clockInkArgb = domSpec.clockInk,
            secondaryInkArgb = domSpec.secondaryInk,
            hintInkArgb = domSpec.hintInk,
            clockGlowArgb = effectiveClockGlowColor,
            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
            requestedClockGlowAlpha = clockGlowAlpha,
            requestedOrbClockAlpha = orbClockMaxAlpha,
        )
        clockGlowAlpha = safeCap.first
        orbClockMaxAlpha = safeCap.second

        val solvedPrimaryScrim = ContrastGuard.solveMinScrimAlpha(
            candidateBaseBackgrounds = candidateSkyBackgrounds,
            scrimArgb = domSpec.scrim,
            baseScrimAlpha = baseScrimAlpha,
            clockInkArgb = domSpec.clockInk,
            secondaryInkArgb = domSpec.secondaryInk,
            hintInkArgb = domSpec.hintInk,
            clockGlowArgb = effectiveClockGlowColor,
            clockGlowAlpha = clockGlowAlpha,
            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
            orbClockAlpha = orbClockMaxAlpha,
        )

        val scrimAlpha: Float
        val textProtectionScrimAlpha: Float
        when (normalizedSettings.backgroundStyle) {
            BackgroundStyle.BEPPU_BAY -> {
                scrimAlpha = solvedPrimaryScrim
                val afterPrimaryScrim = expandedTextCandidates.map { bg ->
                    if (scrimAlpha > 0f) ArgbColor.compositeOver(domSpec.scrim.withAlpha(scrimAlpha), bg) else bg
                }
                val extraLocal = ContrastGuard.solveMinScrimAlpha(
                    candidateBaseBackgrounds = afterPrimaryScrim,
                    scrimArgb = domSpec.scrim,
                    baseScrimAlpha = 0f,
                    clockInkArgb = domSpec.clockInk,
                    secondaryInkArgb = domSpec.secondaryInk,
                    hintInkArgb = domSpec.hintInk,
                    clockGlowArgb = effectiveClockGlowColor,
                    clockGlowAlpha = clockGlowAlpha,
                    orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
                    orbClockAlpha = orbClockMaxAlpha,
                )
                textProtectionScrimAlpha = extraLocal.coerceIn(0f, 0.85f)
            }
            BackgroundStyle.WALLPAPER_PHOTO -> {
                when {
                    effectiveOverlayOpacity <= 0.001f -> {
                        // Decision 3: Wallpaper 0% prioritizes wallpaper visibility; zero full-screen scrim/wash,
                        // keeping a gentle local text-protection gradient behind clock and next-step.
                        scrimAlpha = 0f
                        textProtectionScrimAlpha = 0.28f
                    }
                    effectiveOverlayOpacity < 0.50f -> {
                        val fullCap = (effectiveOverlayOpacity * 0.85f).coerceIn(0f, 0.425f)
                        scrimAlpha = solvedPrimaryScrim.coerceAtMost(fullCap)
                        val afterPrimaryScrim = expandedTextCandidates.map { bg ->
                            if (scrimAlpha > 0f) ArgbColor.compositeOver(domSpec.scrim.withAlpha(scrimAlpha), bg) else bg
                        }
                        val localNeeded = ContrastGuard.solveMinScrimAlpha(
                            candidateBaseBackgrounds = afterPrimaryScrim,
                            scrimArgb = domSpec.scrim,
                            baseScrimAlpha = 0.24f,
                            clockInkArgb = domSpec.clockInk,
                            secondaryInkArgb = domSpec.secondaryInk,
                            hintInkArgb = domSpec.hintInk,
                            clockGlowArgb = effectiveClockGlowColor,
                            clockGlowAlpha = clockGlowAlpha,
                            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
                            orbClockAlpha = orbClockMaxAlpha,
                        )
                        textProtectionScrimAlpha = localNeeded.coerceAtMost(0.42f)
                    }
                    else -> {
                        val isUnknownSample = wallpaperSample == null
                        val fullCap = if (isUnknownSample) {
                            minOf(0.55f, effectiveOverlayOpacity * 0.85f)
                        } else {
                            (effectiveOverlayOpacity * 0.85f).coerceIn(0.425f, 0.85f)
                        }
                        scrimAlpha = solvedPrimaryScrim.coerceAtMost(fullCap)
                        val afterPrimaryScrim = expandedTextCandidates.map { bg ->
                            if (scrimAlpha > 0f) ArgbColor.compositeOver(domSpec.scrim.withAlpha(scrimAlpha), bg) else bg
                        }
                        val localNeeded = ContrastGuard.solveMinScrimAlpha(
                            candidateBaseBackgrounds = afterPrimaryScrim,
                            scrimArgb = domSpec.scrim,
                            baseScrimAlpha = 0f,
                            clockInkArgb = domSpec.clockInk,
                            secondaryInkArgb = domSpec.secondaryInk,
                            hintInkArgb = domSpec.hintInk,
                            clockGlowArgb = effectiveClockGlowColor,
                            clockGlowAlpha = clockGlowAlpha,
                            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
                            orbClockAlpha = orbClockMaxAlpha,
                        )
                        textProtectionScrimAlpha = localNeeded.coerceIn(0f, ContrastGuard.MAX_SCRIM_ALPHA)
                    }
                }
            }
        }

        val accentPair = when (normalizedSettings.accentPreference) {
            AccentPreference.AUTO_WALLPAPER -> OklabColor.snapToAccentPair(wallpaperSample?.primaryColorArgb)
            AccentPreference.MORNING -> AccentPair.MORNING
            AccentPreference.SEA -> AccentPair.SEA
            AccentPreference.EVENING -> AccentPair.EVENING
        }
        val accentArgb = if (domSpec.scene.isLight) accentPair.lightAccentArgb else accentPair.darkAccentArgb
        val onAccentArgb = if (domSpec.scene.isLight) accentPair.lightOnAccentArgb else accentPair.darkOnAccentArgb

        val baseCardAlpha = when {
            normalizedSettings.backgroundStyle == BackgroundStyle.WALLPAPER_PHOTO &&
                domSpec.scene.isLight &&
                (wallpaperSample == null || wallpaperSample.isDarkOrUnknown) -> 0.97f
            normalizedSettings.backgroundStyle == BackgroundStyle.WALLPAPER_PHOTO -> 0.92f
            else -> 0.90f
        }
        val cardAlpha = solveMinCardAlpha(
            candidateBaseBackgrounds = expandedTextCandidates,
            scrimArgb = domSpec.scrim,
            scrimAlpha = scrimAlpha,
            orbCandidatesArgb = listOf(orbPrimary, orbSecondary),
            orbClockAlpha = orbClockMaxAlpha,
            cardSurfaceArgb = domSpec.cardSurface,
            baseCardAlpha = baseCardAlpha,
            bodyInkArgb = domSpec.bodyInk,
            secondaryInkArgb = domSpec.secondaryInk,
            hintInkArgb = domSpec.hintInk,
            accentArgb = accentArgb,
            matchedRowLayer1Argb = orbPrimary.withAlpha(0.14f),
            matchedRowLayer2Argb = accentArgb.withAlpha(0.18f),
        )

        val resolved = ResolvedScenePalette(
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
            orbPrimaryCoreArgb = orbPrimaryCore,
            orbSecondaryCoreArgb = orbSecondaryCore,
            lightPathCoreArgb = lightPathCore,
            clockGlowCoreArgb = clockGlowCore,
            orbClockMaxAlpha = orbClockMaxAlpha,
            orbSeaMaxAlpha = orbSeaMaxAlpha,
            glowHaloScale = glowHaloScale,
            glowCoreBoost = glowCoreBoost,
            scrimArgb = domSpec.scrim,
            scrimAlpha = scrimAlpha,
            textProtectionScrimAlpha = textProtectionScrimAlpha,
            wallpaperWashArgb = wallpaperWashArgb,
            wallpaperWashAlpha = wallpaperWashAlpha,
            clockGlowArgb = effectiveClockGlowColor,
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
            horizonRibbonColorsArgb = lightSpectrum,
            lightSpectrumArgb = lightSpectrum,
            matchedRowLayer1Argb = orbPrimary.withAlpha(0.14f),
            matchedRowLayer2Argb = accentArgb.withAlpha(0.18f),
            backgroundStyle = normalizedSettings.backgroundStyle,
            lightIntensity = normalizedSettings.lightIntensity,
            lightMotion = normalizedSettings.lightMotion,
            lightColorMode = normalizedSettings.lightColorMode,
            wallpaperBrightness = effectiveBrightness,
            wallpaperOverlayOpacity = effectiveOverlayOpacity,
        )
        lastResolvedCache = cacheKey to resolved
        return resolved
    }

    fun applyWallpaperBrightness(
        backgroundArgb: Int,
        brightness: Float,
    ): Int {
        val opaqueBg = backgroundArgb.opaque()
        val clamped = brightness.finiteOrDefault(0f, -0.50f, 0.50f)
        return when {
            clamped < -0.001f -> ArgbColor.compositeOver(0xFF000000.toInt().withAlpha(-clamped), opaqueBg)
            clamped > 0.001f -> ArgbColor.compositeOver(0xFFFFF8EC.toInt().withAlpha((clamped * 0.36f).coerceIn(0f, 0.18f)), opaqueBg)
            else -> opaqueBg
        }
    }

    private fun solveMinCardAlpha(
        candidateBaseBackgrounds: List<Int>,
        scrimArgb: Int,
        scrimAlpha: Float,
        orbCandidatesArgb: List<Int>,
        orbClockAlpha: Float,
        cardSurfaceArgb: Int,
        baseCardAlpha: Float,
        bodyInkArgb: Int,
        secondaryInkArgb: Int,
        hintInkArgb: Int,
        accentArgb: Int,
        matchedRowLayer1Argb: Int,
        matchedRowLayer2Argb: Int,
    ): Float {
        val start = baseCardAlpha.coerceIn(0.85f, 0.995f)
        val orbOptions = buildList {
            add(0 to 0f)
            if (orbClockAlpha > 0f) {
                orbCandidatesArgb.forEach { add(it to orbClockAlpha) }
            }
        }
        fun cardPasses(alpha: Float): Boolean {
            for (bg in candidateBaseBackgrounds) {
                for ((orb, oa) in orbOptions) {
                    val skyBg = WcagContrast.compositeStack(
                        baseBackgroundArgb = bg,
                        scrimArgb = scrimArgb,
                        scrimAlpha = scrimAlpha,
                        clockGlowArgb = 0,
                        clockGlowAlpha = 0f,
                        orbArgb = orb,
                        orbAlpha = oa,
                    )
                    val cardBg = ArgbColor.compositeOver(cardSurfaceArgb.withAlpha(alpha), skyBg).opaque()
                    if (WcagContrast.contrastRatio(bodyInkArgb, cardBg) < ContrastGuard.MIN_SECONDARY_CONTRAST ||
                        WcagContrast.contrastRatio(secondaryInkArgb, cardBg) < ContrastGuard.MIN_SECONDARY_CONTRAST ||
                        WcagContrast.contrastRatio(hintInkArgb, cardBg) < ContrastGuard.MIN_SECONDARY_CONTRAST ||
                        WcagContrast.contrastRatio(accentArgb, cardBg) < 4.55
                    ) {
                        return false
                    }
                    val row1 = ArgbColor.compositeOver(matchedRowLayer1Argb, cardBg)
                    val rowBg = ArgbColor.compositeOver(matchedRowLayer2Argb, row1).opaque()
                    if (WcagContrast.contrastRatio(bodyInkArgb, rowBg) < ContrastGuard.MIN_SECONDARY_CONTRAST) {
                        return false
                    }
                }
            }
            return true
        }
        if (cardPasses(start)) return start
        var low = start
        var high = 0.995f
        repeat(10) {
            val mid = (low + high) * 0.5f
            if (cardPasses(mid)) high = mid else low = mid
        }
        return high
    }

    private fun buildCacheKey(
        normalizedMinute: Int,
        normalizedSettings: AppearanceSettings,
        wallpaperSample: WallpaperBackdropSample?,
        previousIsLight: Boolean?,
    ): CacheKey {
        if (normalizedSettings.sceneMode != SceneMode.AUTO) {
            val fixedScene = when (normalizedSettings.sceneMode) {
                SceneMode.DAWN -> TimeScene.DAWN
                SceneMode.MORNING -> TimeScene.MORNING
                SceneMode.DAY -> TimeScene.DAY
                SceneMode.EVENING -> TimeScene.EVENING
                SceneMode.NIGHT -> TimeScene.NIGHT
                SceneMode.AUTO -> TimeScene.DAY
            }
            return CacheKey(
                steadyScene = fixedScene,
                boundaryMinute = null,
                settings = normalizedSettings,
                wallpaperSample = wallpaperSample,
                previousIsLight = null,
            )
        }
        val inBoundary = BOUNDARIES.any { boundary ->
            signedMinuteDelta(normalizedMinute, boundary.boundaryMinute) in -TRANSITION_HALF_WINDOW..TRANSITION_HALF_WINDOW
        }
        return if (inBoundary) {
            CacheKey(
                steadyScene = null,
                boundaryMinute = normalizedMinute,
                settings = normalizedSettings,
                wallpaperSample = wallpaperSample,
                previousIsLight = previousIsLight,
            )
        } else {
            CacheKey(
                steadyScene = sceneForMinute(normalizedMinute),
                boundaryMinute = null,
                settings = normalizedSettings,
                wallpaperSample = wallpaperSample,
                previousIsLight = null,
            )
        }
    }

    private fun resolveLightSpectrum(
        mode: LightColorMode,
        fromScene: TimeScene,
        toScene: TimeScene,
        blendFraction: Float,
    ): List<Int> {
        return when (mode) {
            LightColorMode.TIME_SCENE -> {
                val fromPalette = SCENE_SPECTRA.getValue(fromScene)
                val toPalette = SCENE_SPECTRA.getValue(toScene)
                if (fromScene == toScene || blendFraction <= 0.001f) {
                    fromPalette
                } else {
                    fromPalette.indices.map { idx ->
                        OklabColor.lerpOklab(fromPalette[idx], toPalette[idx], blendFraction)
                    }
                }
            }
            LightColorMode.FIXED_PRISM -> HORIZON_RIBBON_COLORS_ARGB
            LightColorMode.FIXED_MORNING -> SCENE_SPECTRA.getValue(TimeScene.MORNING)
            LightColorMode.FIXED_SEA -> FIXED_SEA_SPECTRUM
            LightColorMode.FIXED_EVENING -> SCENE_SPECTRA.getValue(TimeScene.EVENING)
            LightColorMode.FIXED_NIGHT -> SCENE_SPECTRA.getValue(TimeScene.NIGHT)
        }
    }

    private fun solveSafeClockGlowCap(
        candidateBaseBackgrounds: List<Int>,
        scrimArgb: Int,
        clockInkArgb: Int,
        secondaryInkArgb: Int,
        hintInkArgb: Int,
        clockGlowArgb: Int,
        orbCandidatesArgb: List<Int>,
        requestedClockGlowAlpha: Float,
        requestedOrbClockAlpha: Float,
    ): Pair<Float, Float> {
        fun fitsAtMaxScrim(scaleFactor: Float): Boolean {
            val cg = requestedClockGlowAlpha * scaleFactor
            val oa = requestedOrbClockAlpha * scaleFactor
            for (bg in candidateBaseBackgrounds) {
                for (orb in orbCandidatesArgb) {
                    val clockBackdrop = WcagContrast.compositeStack(
                        baseBackgroundArgb = bg,
                        scrimArgb = scrimArgb,
                        scrimAlpha = ContrastGuard.MAX_SCRIM_ALPHA,
                        clockGlowArgb = clockGlowArgb,
                        clockGlowAlpha = cg,
                        orbArgb = orb,
                        orbAlpha = oa,
                    )
                    if (WcagContrast.contrastRatio(clockInkArgb, clockBackdrop) < ContrastGuard.MIN_CLOCK_CONTRAST) {
                        return false
                    }
                    val textBackdrop = WcagContrast.compositeStack(
                        baseBackgroundArgb = bg,
                        scrimArgb = scrimArgb,
                        scrimAlpha = ContrastGuard.MAX_SCRIM_ALPHA,
                        clockGlowArgb = 0,
                        clockGlowAlpha = 0f,
                        orbArgb = orb,
                        orbAlpha = oa,
                    )
                    if (WcagContrast.contrastRatio(secondaryInkArgb, textBackdrop) < ContrastGuard.MIN_SECONDARY_CONTRAST ||
                        WcagContrast.contrastRatio(hintInkArgb, textBackdrop) < ContrastGuard.MIN_SECONDARY_CONTRAST
                    ) {
                        return false
                    }
                }
            }
            return true
        }
        if (fitsAtMaxScrim(1f)) return requestedClockGlowAlpha to requestedOrbClockAlpha
        var low = 0f
        var high = 1f
        repeat(12) {
            val mid = (low + high) * 0.5f
            if (fitsAtMaxScrim(mid)) low = mid else high = mid
        }
        return (requestedClockGlowAlpha * low) to (requestedOrbClockAlpha * low)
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
            LightIntensity.WEAK -> 0.36f * spec.orbClockStrongAlpha
            LightIntensity.MEDIUM -> spec.orbClockMediumAlpha
            LightIntensity.STRONG -> spec.orbClockStrongAlpha
        }
    }

    private fun scaledClockGlowAlpha(
        spec: SceneSpec,
        intensity: LightIntensity,
    ): Float {
        return when (intensity) {
            LightIntensity.WEAK -> 0.36f * spec.clockGlowStrongAlpha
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
