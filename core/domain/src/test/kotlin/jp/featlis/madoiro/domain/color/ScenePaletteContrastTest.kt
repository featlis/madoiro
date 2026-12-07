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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.abs

class ScenePaletteContrastTest {

    private val steadyMinutes = mapOf(
        TimeScene.DAWN to 345,
        TimeScene.MORNING to 480,
        TimeScene.DAY to 780,
        TimeScene.EVENING to 1035,
        TimeScene.NIGHT to 1320,
    )

    private val boundaries = listOf(300, 390, 600, 960, 1110)

    private val wallpaperPresets = listOf(
        "white" to WallpaperBackdropSample(
            sampleBackgroundsArgb = listOf(0xFFFFFFFF.toInt()),
            isDarkOrUnknown = false,
            primaryColorArgb = 0xFFEFECE4.toInt(),
        ),
        "black" to WallpaperBackdropSample(
            sampleBackgroundsArgb = listOf(0xFF000000.toInt()),
            isDarkOrUnknown = true,
            primaryColorArgb = 0xFF101010.toInt(),
        ),
        "unknownDual" to WallpaperBackdropSample(
            sampleBackgroundsArgb = listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()),
            isDarkOrUnknown = true,
            primaryColorArgb = null,
        ),
    )

    private val accentPreferences = listOf(
        AccentPreference.MORNING,
        AccentPreference.SEA,
        AccentPreference.EVENING,
    )

    @Test
    fun `oklab round trip preserves srgb channels within 1 LSB`() {
        val samples = listOf(
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF9A5A28.toInt(),
            0xFF256857.toInt(),
            0xFF9C4257.toInt(),
            0xFF4B79B8.toInt(),
            0xFFC97F8C.toInt(),
            0xFFF6F2E8.toInt(),
            0xFF182034.toInt(),
        )
        for (argb in samples) {
            val lab = OklabColor.argbToOklab(argb)
            val back = OklabColor.oklabToArgb(lab)
            assertTrue(
                "Red mismatch for 0x${argb.toUInt().toString(16)}",
                abs(ArgbColor.red(argb) - ArgbColor.red(back)) <= 1,
            )
            assertTrue(
                "Green mismatch for 0x${argb.toUInt().toString(16)}",
                abs(ArgbColor.green(argb) - ArgbColor.green(back)) <= 1,
            )
            assertTrue(
                "Blue mismatch for 0x${argb.toUInt().toString(16)}",
                abs(ArgbColor.blue(argb) - ArgbColor.blue(back)) <= 1,
            )
        }
    }

    @Test
    fun `snapToAccentPair snaps to expected anchor pairs`() {
        assertEquals(AccentPair.MORNING, OklabColor.snapToAccentPair(null))
        assertEquals(AccentPair.MORNING, OklabColor.snapToAccentPair(0xFFD89A55.toInt()))
        assertEquals(AccentPair.SEA, OklabColor.snapToAccentPair(0xFF339988.toInt()))
        assertEquals(AccentPair.EVENING, OklabColor.snapToAccentPair(0xFFD0607B.toInt()))
    }

    @Test
    fun `exhaustive contrast verification across scenes boundaries intensities accents and wallpapers`() {
        val sceneMinClock = mutableMapOf<TimeScene, Double>().withDefault { Double.POSITIVE_INFINITY }
        val sceneMinText = mutableMapOf<TimeScene, Double>().withDefault { Double.POSITIVE_INFINITY }
        val sceneMinAccent = mutableMapOf<TimeScene, Double>().withDefault { Double.POSITIVE_INFINITY }

        var worstSteadyClock = Double.POSITIVE_INFINITY
        var worstSteadyText = Double.POSITIVE_INFINITY
        var worstBoundaryClock = Double.POSITIVE_INFINITY
        var worstBoundaryText = Double.POSITIVE_INFINITY
        var worstWallpaperClock = Double.POSITIVE_INFINITY
        var worstWallpaperText = Double.POSITIVE_INFINITY
        var worstWallpaperBoundaryClock = Double.POSITIVE_INFINITY
        var worstWallpaperBoundaryText = Double.POSITIVE_INFINITY
        var worstAccentOnCard = Double.POSITIVE_INFINITY

        fun checkPalette(
            palette: ResolvedScenePalette,
            candidateBaseBgs: List<Int>,
            category: String,
            checkSkyTextStrict: Boolean = true,
        ) {
            val orbOptions = listOf(0 to 0f, palette.orbPrimaryArgb to palette.orbClockMaxAlpha, palette.orbSecondaryArgb to palette.orbClockMaxAlpha)
            for (rawBg in candidateBaseBgs) {
                val brightenedBg = ScenePaletteResolver.applyWallpaperBrightness(rawBg, palette.wallpaperBrightness)
                val washedBg = if (palette.wallpaperWashAlpha > 0f) {
                    ArgbColor.compositeOver(
                        palette.wallpaperWashArgb.withAlpha(palette.wallpaperWashAlpha),
                        brightenedBg,
                    )
                } else {
                    brightenedBg
                }

                for ((orbArgb, orbAlpha) in orbOptions) {
                    val afterFullScrim = if (palette.scrimAlpha > 0f) {
                        ArgbColor.compositeOver(palette.scrimArgb.withAlpha(palette.scrimAlpha), washedBg)
                    } else {
                        washedBg
                    }
                    val clockBg = WcagContrast.compositeStack(
                        baseBackgroundArgb = afterFullScrim,
                        scrimArgb = palette.scrimArgb,
                        scrimAlpha = palette.textProtectionScrimAlpha,
                        clockGlowArgb = palette.clockGlowArgb,
                        clockGlowAlpha = palette.clockGlowAlpha,
                        orbArgb = orbArgb,
                        orbAlpha = orbAlpha,
                    )
                    val clockCr = WcagContrast.contrastRatio(palette.clockInkArgb, clockBg)

                    val skyTextBg = WcagContrast.compositeStack(
                        baseBackgroundArgb = washedBg,
                        scrimArgb = palette.scrimArgb,
                        scrimAlpha = palette.scrimAlpha,
                        clockGlowArgb = 0,
                        clockGlowAlpha = 0f,
                        orbArgb = orbArgb,
                        orbAlpha = orbAlpha,
                    )
                    val protectedSkyTextBg = WcagContrast.compositeStack(
                        baseBackgroundArgb = afterFullScrim,
                        scrimArgb = palette.scrimArgb,
                        scrimAlpha = palette.textProtectionScrimAlpha,
                        clockGlowArgb = 0,
                        clockGlowAlpha = 0f,
                        orbArgb = orbArgb,
                        orbAlpha = orbAlpha,
                    )
                    val secondaryOnSkyCr = WcagContrast.contrastRatio(palette.secondaryInkArgb, protectedSkyTextBg)
                    val hintOnSkyCr = WcagContrast.contrastRatio(palette.hintInkArgb, protectedSkyTextBg)

                    if (checkSkyTextStrict) {
                        assertTrue(
                            "[$category ${palette.activeScene}] Clock CR=${format(clockCr)} < 9.51",
                            clockCr >= 9.51,
                        )
                        assertTrue(
                            "[$category ${palette.activeScene}] Secondary on sky CR=${format(secondaryOnSkyCr)} < 5.20",
                            secondaryOnSkyCr >= 5.20,
                        )
                        assertTrue(
                            "[$category ${palette.activeScene}] Hint on sky CR=${format(hintOnSkyCr)} < 5.20",
                            hintOnSkyCr >= 5.20,
                        )
                    }

                    val cardBg = ArgbColor.compositeOver(
                        palette.cardSurfaceArgb.withAlpha(palette.cardAlpha),
                        skyTextBg,
                    ).opaque()
                    val bodyOnCardCr = WcagContrast.contrastRatio(palette.bodyInkArgb, cardBg)
                    val secondaryOnCardCr = WcagContrast.contrastRatio(palette.secondaryInkArgb, cardBg)
                    val hintOnCardCr = WcagContrast.contrastRatio(palette.hintInkArgb, cardBg)

                    assertTrue(
                        "[$category ${palette.activeScene}] Body on card CR=${format(bodyOnCardCr)} < 5.20",
                        bodyOnCardCr >= 5.20,
                    )
                    assertTrue(
                        "[$category ${palette.activeScene}] Secondary on card CR=${format(secondaryOnCardCr)} < 5.20",
                        secondaryOnCardCr >= 5.20,
                    )
                    assertTrue(
                        "[$category ${palette.activeScene}] Hint on card CR=${format(hintOnCardCr)} < 5.20",
                        hintOnCardCr >= 5.20,
                    )

                    val rowStep1 = ArgbColor.compositeOver(palette.matchedRowLayer1Argb, cardBg)
                    val matchedRowBg = ArgbColor.compositeOver(palette.matchedRowLayer2Argb, rowStep1).opaque()
                    val matchedRowBodyCr = WcagContrast.contrastRatio(palette.bodyInkArgb, matchedRowBg)
                    assertTrue(
                        "[$category ${palette.activeScene}] Matched row body CR=${format(matchedRowBodyCr)} < 5.20",
                        matchedRowBodyCr >= 5.20,
                    )

                    val primaryBtnCr = WcagContrast.contrastRatio(palette.onAccentArgb, palette.accentArgb)
                    assertTrue(
                        "[$category ${palette.activeScene}] Button text CR=${format(primaryBtnCr)} < 5.20",
                        primaryBtnCr >= 5.20,
                    )

                    val accentOnCardCr = WcagContrast.contrastRatio(palette.accentArgb, cardBg)
                    assertTrue(
                        "[$category ${palette.activeScene}] Accent on card CR=${format(accentOnCardCr)} < 4.50",
                        accentOnCardCr >= 4.50,
                    )

                    val minTextThis = minOf(
                        secondaryOnSkyCr,
                        hintOnSkyCr,
                        bodyOnCardCr,
                        secondaryOnCardCr,
                        hintOnCardCr,
                        matchedRowBodyCr,
                        primaryBtnCr,
                    )

                    val scene = palette.activeScene
                    sceneMinClock[scene] = minOf(sceneMinClock.getValue(scene), clockCr)
                    sceneMinText[scene] = minOf(sceneMinText.getValue(scene), minTextThis)
                    sceneMinAccent[scene] = minOf(sceneMinAccent.getValue(scene), accentOnCardCr)
                    worstAccentOnCard = minOf(worstAccentOnCard, accentOnCardCr)

                    when (category) {
                        "steady" -> {
                            worstSteadyClock = minOf(worstSteadyClock, clockCr)
                            worstSteadyText = minOf(worstSteadyText, minTextThis)
                        }
                        "boundary" -> {
                            worstBoundaryClock = minOf(worstBoundaryClock, clockCr)
                            worstBoundaryText = minOf(worstBoundaryText, minTextThis)
                        }
                        "wallpaper" -> {
                            worstWallpaperClock = minOf(worstWallpaperClock, clockCr)
                            worstWallpaperText = minOf(worstWallpaperText, minTextThis)
                        }
                        "wallpaperBoundary" -> {
                            worstWallpaperBoundaryClock = minOf(worstWallpaperBoundaryClock, clockCr)
                            worstWallpaperBoundaryText = minOf(worstWallpaperBoundaryText, minTextThis)
                        }
                    }
                }
            }
        }

        // 1. Steady 5 scenes x 3 intensities x 3 accents
        for ((scene, minute) in steadyMinutes) {
            for (intensity in LightIntensity.entries) {
                for (accentPref in accentPreferences) {
                    val palette = ScenePaletteResolver.resolve(
                        minuteOfDay = minute,
                        settings = AppearanceSettings(
                            sceneMode = SceneMode.AUTO,
                            lightIntensity = intensity,
                            lightMotion = LightMotion.DRIFT,
                            backgroundStyle = BackgroundStyle.BEPPU_BAY,
                            accentPreference = accentPref,
                        ),
                    )
                    assertEquals(scene, palette.activeScene)
                    checkPalette(palette, listOf(palette.skyTopArgb, palette.skyMidArgb, palette.skyHorizonArgb), "steady")
                }
            }
        }

        // 2. All 5 boundary transitions (31 steps each, plus hysteresis +/-2m) x 3 intensities x 3 accents
        for (boundary in boundaries) {
            for (offset in -15..15) {
                val minute = boundary + offset
                val prevOptions: List<Boolean?> = if (abs(offset) <= 2) {
                    listOf(null, true, false)
                } else {
                    listOf(null)
                }
                for (prevLight in prevOptions) {
                    for (intensity in LightIntensity.entries) {
                        for (accentPref in accentPreferences) {
                            val palette = ScenePaletteResolver.resolve(
                                minuteOfDay = minute,
                                settings = AppearanceSettings(
                                    sceneMode = SceneMode.AUTO,
                                    lightIntensity = intensity,
                                    lightMotion = LightMotion.DRIFT,
                                    backgroundStyle = BackgroundStyle.BEPPU_BAY,
                                    accentPreference = accentPref,
                                ),
                                previousIsLight = prevLight,
                            )
                            checkPalette(palette, listOf(palette.skyTopArgb, palette.skyMidArgb, palette.skyHorizonArgb), "boundary")
                        }
                    }
                }
            }
        }

        // 3. Wallpaper photo mode across all 5 scenes x 3 intensities x 3 accents x 3 wallpaper presets
        for ((_, minute) in steadyMinutes) {
            for (intensity in LightIntensity.entries) {
                for (accentPref in accentPreferences) {
                    for ((_, sample) in wallpaperPresets) {
                        val palette = ScenePaletteResolver.resolve(
                            minuteOfDay = minute,
                            settings = AppearanceSettings(
                                sceneMode = SceneMode.AUTO,
                                lightIntensity = intensity,
                                lightMotion = LightMotion.DRIFT,
                                backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                                accentPreference = accentPref,
                            ),
                            wallpaperSample = sample,
                        )
                        checkPalette(palette, sample.sampleBackgroundsArgb, "wallpaper")
                    }
                }
            }
        }

        // 4. Wallpaper photo mode across all 5 boundary transitions (31 steps + hysteresis)
        for (boundary in boundaries) {
            for (offset in -15..15) {
                val minute = boundary + offset
                val prevOptions: List<Boolean?> = if (abs(offset) <= 2) {
                    listOf(null, true, false)
                } else {
                    listOf(null)
                }
                for (prevLight in prevOptions) {
                    for (intensity in LightIntensity.entries) {
                        for (accentPref in accentPreferences) {
                            for ((_, sample) in wallpaperPresets) {
                                val palette = ScenePaletteResolver.resolve(
                                    minuteOfDay = minute,
                                    settings = AppearanceSettings(
                                        sceneMode = SceneMode.AUTO,
                                        lightIntensity = intensity,
                                        lightMotion = LightMotion.DRIFT,
                                        backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                                        accentPreference = accentPref,
                                    ),
                                    wallpaperSample = sample,
                                    previousIsLight = prevLight,
                                )
                                checkPalette(palette, sample.sampleBackgroundsArgb, "wallpaperBoundary")
                            }
                        }
                    }
                }
            }
        }

        println("=== ScenePaletteContrastTest Summary ===")
        for (scene in TimeScene.entries) {
            println(
                "Scene=$scene | minClockCR=${format(sceneMinClock.getValue(scene))} | " +
                    "minTextCR=${format(sceneMinText.getValue(scene))} | " +
                    "minAccentOnCardCR=${format(sceneMinAccent.getValue(scene))}",
            )
        }
        println(
            "Global Worst | steady(clock=${format(worstSteadyClock)}, text=${format(worstSteadyText)}) | " +
                "boundary(clock=${format(worstBoundaryClock)}, text=${format(worstBoundaryText)}) | " +
                "wallpaper(clock=${format(worstWallpaperClock)}, text=${format(worstWallpaperText)}) | " +
                "wallpaperBoundary(clock=${format(worstWallpaperBoundaryClock)}, text=${format(worstWallpaperBoundaryText)}) | " +
                "accentOnCard=${format(worstAccentOnCard)}",
        )

        // 5. All 6 LightColorModes x 5 steady scenes x 3 intensities x both styles + wallpaper sliders
        val opacities = listOf(0.0f, 0.50f, 1.0f)
        val brightnesses = listOf(-0.50f, 0.0f, 0.50f)
        for ((_, minute) in steadyMinutes) {
            for (colorMode in LightColorMode.entries) {
                for (intensity in LightIntensity.entries) {
                    val beppu = ScenePaletteResolver.resolve(
                        minuteOfDay = minute,
                        settings = AppearanceSettings(
                            sceneMode = SceneMode.AUTO,
                            lightIntensity = intensity,
                            lightMotion = LightMotion.DRIFT,
                            lightColorMode = colorMode,
                            backgroundStyle = BackgroundStyle.BEPPU_BAY,
                        ),
                    )
                    checkPalette(beppu, listOf(beppu.skyTopArgb, beppu.skyMidArgb, beppu.skyHorizonArgb), "colorMode_$colorMode")

                    for ((_, sample) in wallpaperPresets) {
                        for (opacity in opacities) {
                            for (brightness in brightnesses) {
                                val wp = ScenePaletteResolver.resolve(
                                    minuteOfDay = minute,
                                    settings = AppearanceSettings(
                                        sceneMode = SceneMode.AUTO,
                                        lightIntensity = intensity,
                                        lightMotion = LightMotion.DRIFT,
                                        lightColorMode = colorMode,
                                        backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                                        wallpaperBrightness = brightness,
                                        wallpaperOverlayOpacity = opacity,
                                    ),
                                    wallpaperSample = sample,
                                )
                                checkPalette(
                                    palette = wp,
                                    candidateBaseBgs = sample.sampleBackgroundsArgb,
                                    category = "wp_${colorMode}_${opacity}_$brightness",
                                    checkSkyTextStrict = opacity >= 0.50f,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `intensity differentiation and steady period caching and beppu invariance hold`() {
        for (scene in TimeScene.entries) {
            val minute = steadyMinutes.getValue(scene)
            val weak = ScenePaletteResolver.resolve(
                minute,
                AppearanceSettings(lightIntensity = LightIntensity.WEAK),
            )
            val medium = ScenePaletteResolver.resolve(
                minute,
                AppearanceSettings(lightIntensity = LightIntensity.MEDIUM),
            )
            val strong = ScenePaletteResolver.resolve(
                minute,
                AppearanceSettings(lightIntensity = LightIntensity.STRONG),
            )
            assertTrue(
                "orbSeaMaxAlpha STRONG(${strong.orbSeaMaxAlpha}) >= 2.5x WEAK(${weak.orbSeaMaxAlpha}) for $scene",
                strong.orbSeaMaxAlpha >= weak.orbSeaMaxAlpha * 2.5f,
            )
            assertTrue(
                "clockGlowAlpha STRONG(${strong.clockGlowAlpha}) >= 2.5x WEAK(${weak.clockGlowAlpha}) for $scene",
                strong.clockGlowAlpha >= weak.clockGlowAlpha * 2.5f,
            )
            assertTrue(
                "glowHaloScale WEAK < MEDIUM < STRONG for $scene",
                weak.glowHaloScale < medium.glowHaloScale && medium.glowHaloScale < strong.glowHaloScale,
            )
            assertTrue(
                "glowCoreBoost WEAK < MEDIUM < STRONG for $scene",
                weak.glowCoreBoost < medium.glowCoreBoost && medium.glowCoreBoost < strong.glowCoreBoost,
            )
            val coreLab = OklabColor.argbToOklab(medium.lightPathCoreArgb)
            val baseLab = OklabColor.argbToOklab(medium.lightPathArgb)
            assertTrue("Expected bright core luminance >= base for $scene", coreLab.l >= baseLab.l - 0.001)
        }

        // BEPPU_BAY is completely unaffected by wallpaperBrightness and wallpaperOverlayOpacity
        val beppuBaseline = ScenePaletteResolver.resolve(
            minuteOfDay = 480,
            settings = AppearanceSettings(
                backgroundStyle = BackgroundStyle.BEPPU_BAY,
                wallpaperBrightness = 0f,
                wallpaperOverlayOpacity = 0.50f,
            ),
        )
        val beppuAltered = ScenePaletteResolver.resolve(
            minuteOfDay = 480,
            settings = AppearanceSettings(
                backgroundStyle = BackgroundStyle.BEPPU_BAY,
                wallpaperBrightness = -0.50f,
                wallpaperOverlayOpacity = 0.0f,
            ),
        )
        assertEquals(beppuBaseline, beppuAltered)

        // Steady period cache returns identical instance across consecutive steady minutes
        val settings = AppearanceSettings(sceneMode = SceneMode.AUTO, lightColorMode = LightColorMode.TIME_SCENE)
        val p1200 = ScenePaletteResolver.resolve(720, settings)
        val p1201 = ScenePaletteResolver.resolve(721, settings)
        assertSame(p1200, p1201)
    }

    @Test
    fun `empty favorites guide CTA button achieves at least 4_5 and 5_20 contrast across all scenes and accents`() {
        var minMeasuredCr = Double.MAX_VALUE
        println("=== EmptyFavorites CTA Button Contrast (5 scenes x 3 accents) ===")
        for (scene in TimeScene.entries) {
            val minute = steadyMinutes.getValue(scene)
            for (pref in accentPreferences) {
                val palette = ScenePaletteResolver.resolve(
                    minuteOfDay = minute,
                    settings = AppearanceSettings(
                        sceneMode = SceneMode.AUTO,
                        accentPreference = pref,
                    ),
                )
                val cr = WcagContrast.contrastRatio(palette.onAccentArgb, palette.accentArgb)
                if (cr < minMeasuredCr) minMeasuredCr = cr
                println(
                    "Scene=$scene Accent=$pref | bg=0x${palette.accentArgb.toUInt().toString(16)} " +
                        "fg=0x${palette.onAccentArgb.toUInt().toString(16)} CR=${format(cr)}",
                )
                assertTrue(
                    "CTA button contrast $cr < 4.5 for $scene / $pref",
                    cr >= 4.5,
                )
                assertTrue(
                    "CTA button contrast $cr < 5.20 for $scene / $pref",
                    cr >= 5.20,
                )
            }
        }
        println("EmptyFavorites CTA Button Min Measured CR = ${format(minMeasuredCr)}")
    }

    @Test
    fun `wallpaper 0 percent relaxes full scrim and wash while 50 percent and saturated samples pass strict contrast`() {
        val vividSample = WallpaperBackdropSample(
            sampleBackgroundsArgb = listOf(0xFFFF0066.toInt(), 0xFF00FF44.toInt(), 0xFF0055FF.toInt()),
            isDarkOrUnknown = false,
            primaryColorArgb = 0xFFFF0066.toInt(),
        )
        for ((_, minute) in steadyMinutes) {
            val zeroOpacity = ScenePaletteResolver.resolve(
                minuteOfDay = minute,
                settings = AppearanceSettings(
                    backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                    wallpaperOverlayOpacity = 0f,
                    wallpaperBrightness = 0.50f,
                ),
                wallpaperSample = vividSample,
            )
            assertEquals("Expected zero full-screen scrim at 0% overlay", 0f, zeroOpacity.scrimAlpha, 0.0001f)
            assertEquals("Expected zero wallpaper wash at 0% overlay", 0f, zeroOpacity.wallpaperWashAlpha, 0.0001f)
            assertTrue("Expected positive local text-protection scrim at 0%", zeroOpacity.textProtectionScrimAlpha > 0.1f)

            val halfOpacity = ScenePaletteResolver.resolve(
                minuteOfDay = minute,
                settings = AppearanceSettings(
                    backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                    wallpaperOverlayOpacity = 0.50f,
                    wallpaperBrightness = 0f,
                ),
                wallpaperSample = vividSample,
            )
            for (bg in vividSample.sampleBackgroundsArgb) {
                val washed = ArgbColor.compositeOver(
                    halfOpacity.wallpaperWashArgb.withAlpha(halfOpacity.wallpaperWashAlpha),
                    bg,
                )
                val full = ArgbColor.compositeOver(halfOpacity.scrimArgb.withAlpha(halfOpacity.scrimAlpha), washed)
                val protectedClockBg = WcagContrast.compositeStack(
                    baseBackgroundArgb = full,
                    scrimArgb = halfOpacity.scrimArgb,
                    scrimAlpha = halfOpacity.textProtectionScrimAlpha,
                    clockGlowArgb = halfOpacity.clockGlowArgb,
                    clockGlowAlpha = halfOpacity.clockGlowAlpha,
                    orbArgb = halfOpacity.orbPrimaryArgb,
                    orbAlpha = halfOpacity.orbClockMaxAlpha,
                )
                val protectedTextBg = WcagContrast.compositeStack(
                    baseBackgroundArgb = full,
                    scrimArgb = halfOpacity.scrimArgb,
                    scrimAlpha = halfOpacity.textProtectionScrimAlpha,
                    clockGlowArgb = 0,
                    clockGlowAlpha = 0f,
                    orbArgb = halfOpacity.orbPrimaryArgb,
                    orbAlpha = halfOpacity.orbClockMaxAlpha,
                )
                assertTrue(WcagContrast.contrastRatio(halfOpacity.clockInkArgb, protectedClockBg) >= 9.51)
                assertTrue(WcagContrast.contrastRatio(halfOpacity.secondaryInkArgb, protectedTextBg) >= 5.20)
            }
        }
    }

    @Test
    fun `non-finite brightness and overlay opacity inputs fall back safely without NaN propagation`() {
        val resolved = ScenePaletteResolver.resolve(
            minuteOfDay = 480,
            settings = AppearanceSettings(
                backgroundStyle = BackgroundStyle.WALLPAPER_PHOTO,
                wallpaperBrightness = Float.NaN,
                wallpaperOverlayOpacity = Float.POSITIVE_INFINITY,
            ),
            wallpaperSample = null,
        )
        assertTrue(resolved.wallpaperBrightness.isFinite())
        assertTrue(resolved.wallpaperOverlayOpacity.isFinite())
        assertEquals(0f, resolved.wallpaperBrightness, 0.0001f)
        assertEquals(0.50f, resolved.wallpaperOverlayOpacity, 0.0001f)
        assertTrue(resolved.scrimAlpha.isFinite() && resolved.scrimAlpha <= 0.55f)
        assertTrue(resolved.cardAlpha.isFinite() && resolved.cardAlpha in 0.85f..0.99f)
    }

    @Test
    fun `boundary transitions interpolate clockGlowAlpha and orbClockMaxAlpha smoothly without midpoint dip`() {
        val settings = AppearanceSettings(
            sceneMode = SceneMode.AUTO,
            lightIntensity = LightIntensity.MEDIUM,
            backgroundStyle = BackgroundStyle.BEPPU_BAY,
        )
        for (boundary in boundaries) {
            val prevMinute = boundary - 15
            val midMinute = boundary
            val nextMinute = boundary + 15
            val pFrom = ScenePaletteResolver.resolve(prevMinute, settings)
            val pMid = ScenePaletteResolver.resolve(midMinute, settings)
            val pTo = ScenePaletteResolver.resolve(nextMinute, settings)

            val minGlow = minOf(pFrom.clockGlowAlpha, pTo.clockGlowAlpha) - 0.001f
            val maxGlow = maxOf(pFrom.clockGlowAlpha, pTo.clockGlowAlpha) + 0.001f
            assertTrue(
                "Boundary $boundary midpoint clockGlowAlpha=${pMid.clockGlowAlpha} dropped/jumped outside [$minGlow, $maxGlow]",
                pMid.clockGlowAlpha in minGlow..maxGlow,
            )

            val minOrb = minOf(pFrom.orbClockMaxAlpha, pTo.orbClockMaxAlpha) - 0.001f
            val maxOrb = maxOf(pFrom.orbClockMaxAlpha, pTo.orbClockMaxAlpha) + 0.001f
            assertTrue(
                "Boundary $boundary midpoint orbClockMaxAlpha=${pMid.orbClockMaxAlpha} dropped/jumped outside [$minOrb, $maxOrb]",
                pMid.orbClockMaxAlpha in minOrb..maxOrb,
            )
        }
    }

    private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
}
