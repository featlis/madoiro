package jp.featlis.madoiro.ui.home

import android.graphics.Rect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.DriftingLightOrbs
import jp.featlis.madoiro.ui.light.HorizonLightRibbon
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.MotionEnvironment
import jp.featlis.madoiro.ui.light.clockBacklightGlow
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import jp.featlis.madoiro.ui.theme.MadoiroTheme
import jp.featlis.madoiro.ui.theme.MadoiroTypographyTokens

@Composable
fun HomeScreen(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    appearanceSettings: AppearanceSettings,
    probeResult: QueriesProbeResult,
    isDebug: Boolean,
    motionEnvironment: MotionEnvironment,
    ambientController: AmbientStateController,
    isControlSheetOpen: Boolean,
    controlSheetTab: HomeControlTab,
    openedFromFavoritesGuide: Boolean,
    onOpenControlSheet: (HomeControlTab, Boolean) -> Unit,
    onCloseControlSheet: () -> Unit,
    onSelectSceneMode: (SceneMode) -> Unit,
    onSelectLightIntensity: (LightIntensity) -> Unit,
    onSelectLightMotion: (LightMotion) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectAccentPreference: (AccentPreference) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample, Rect?) -> Unit,
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
    modifier: Modifier = Modifier,
    onPrimaryFavoritesClick: (() -> Unit)? = null,
    onSearchBarClick: (() -> Unit)? = null,
) {
    val animationsEnabled = !motionEnvironment.isAnimatorDisabled
    val targetNonAmbientLight = if (ambientController.isAmbient) 0f else 1f
    val targetNonAmbientUi = if (ambientController.isAmbient) 0.16f else 1f

    val nonAmbientLightAlpha by animateFloatAsState(
        targetValue = targetNonAmbientLight,
        animationSpec = if (animationsEnabled) {
            tween(durationMillis = 220, easing = MadoiroMotionEasing)
        } else {
            snap()
        },
        label = "non_ambient_light_alpha",
    )
    val nonAmbientUiAlpha by animateFloatAsState(
        targetValue = targetNonAmbientUi,
        animationSpec = if (animationsEnabled) {
            tween(durationMillis = 220, easing = MadoiroMotionEasing)
        } else {
            snap()
        },
        label = "non_ambient_ui_alpha",
    )

    val layoutDirection = LocalLayoutDirection.current
    val gestureRightPadding = WindowInsets.systemGestures
        .asPaddingValues()
        .calculateRightPadding(layoutDirection)
    val rightRailWidth = maxOf(20.dp, gestureRightPadding)

    MadoiroTheme(palette = palette) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(ambientController) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val wasBlocked = ambientController.isInteractionBlocked()
                            if (wasBlocked) {
                                event.changes.forEach { it.consume() }
                                if (event.type == PointerEventType.Press && ambientController.isAmbient) {
                                    ambientController.wake()
                                }
                            } else if (event.type == PointerEventType.Press) {
                                ambientController.recordUserActivity()
                            }
                        }
                    }
                },
        ) {
            val isLandscape = maxWidth > maxHeight
            val availableHeight = maxHeight

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(ambientController, onOpenControlSheet) {
                        detectTapGestures(
                            onLongPress = {
                                if (!ambientController.isInteractionBlocked()) {
                                    onOpenControlSheet(HomeControlTab.APPEARANCE, false)
                                }
                            },
                        )
                    },
            ) {
                // Layer 1: Beppu Bay backdrop or Wallpaper wash + protective scrim (full screen)
                BeppuBayBackdrop(
                    palette = palette,
                    horizonYRatio = if (isLandscape) 0.46f else 0.42f,
                )

                // Layer 2: Drifting light orbs (vanish in ambient)
                DriftingLightOrbs(
                    palette = palette,
                    allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                    nonAmbientLightAlpha = nonAmbientLightAlpha,
                )
            }

            // Layer 3: Main UI inside safeDrawingPadding
            val favoritesAction = onPrimaryFavoritesClick ?: {
                onOpenControlSheet(HomeControlTab.DIAGNOSTICS, true)
            }
            val searchAction = onSearchBarClick ?: {
                onOpenControlSheet(HomeControlTab.DIAGNOSTICS, false)
            }

            if (isLandscape) {
                LandscapeHomeLayout(
                    palette = palette,
                    formattedTime = formattedTime,
                    formattedDate = formattedDate,
                    clockStyle = MadoiroTypographyTokens.clockLandscape(availableHeight),
                    isAmbient = ambientController.isAmbient,
                    allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                    animationsEnabled = animationsEnabled,
                    nonAmbientLightAlpha = nonAmbientLightAlpha,
                    nonAmbientUiAlpha = nonAmbientUiAlpha,
                    rightRailWidth = rightRailWidth,
                    onOpenControlSheet = {
                        if (!ambientController.isInteractionBlocked()) {
                            onOpenControlSheet(HomeControlTab.APPEARANCE, false)
                        }
                    },
                    onFavoritesCtaClick = {
                        if (!ambientController.isInteractionBlocked()) {
                            favoritesAction()
                        }
                    },
                    onSearchBarClick = {
                        if (!ambientController.isInteractionBlocked()) {
                            searchAction()
                        }
                    },
                )
            } else {
                PortraitHomeLayout(
                    palette = palette,
                    formattedTime = formattedTime,
                    formattedDate = formattedDate,
                    isAmbient = ambientController.isAmbient,
                    allowInfiniteAnimations = motionEnvironment.allowInfiniteAnimations,
                    animationsEnabled = animationsEnabled,
                    nonAmbientLightAlpha = nonAmbientLightAlpha,
                    nonAmbientUiAlpha = nonAmbientUiAlpha,
                    rightRailWidth = rightRailWidth,
                    onOpenControlSheet = {
                        if (!ambientController.isInteractionBlocked()) {
                            onOpenControlSheet(HomeControlTab.APPEARANCE, false)
                        }
                    },
                    onFavoritesCtaClick = {
                        if (!ambientController.isInteractionBlocked()) {
                            favoritesAction()
                        }
                    },
                    onSearchBarClick = {
                        if (!ambientController.isInteractionBlocked()) {
                            searchAction()
                        }
                    },
                )
            }

            if (isControlSheetOpen) {
                HomeControlSheet(
                    palette = palette,
                    formattedTime = formattedTime,
                    appearanceSettings = appearanceSettings,
                    probeResult = probeResult,
                    isDebug = isDebug,
                    initialTab = controlSheetTab,
                    openedFromFavoritesGuide = openedFromFavoritesGuide,
                    onDismiss = onCloseControlSheet,
                    onSelectSceneMode = onSelectSceneMode,
                    onSelectLightIntensity = onSelectLightIntensity,
                    onSelectLightMotion = onSelectLightMotion,
                    onSelectBackgroundStyle = onSelectBackgroundStyle,
                    onSelectAccentPreference = onSelectAccentPreference,
                    onEnterAmbientPreview = {
                        onCloseControlSheet()
                        ambientController.enterAmbientNow()
                    },
                    onRequestDefaultHome = onRequestDefaultHome,
                    onOpenHomeSettings = onOpenHomeSettings,
                    onRefreshProbe = onRefreshProbe,
                    onLaunchSampleApp = onLaunchSampleApp,
                    onOpenSafeMode = onOpenSafeMode,
                    onTriggerTestCrash = onTriggerTestCrash,
                )
            }
        }
    }
}

@Composable
private fun PortraitHomeLayout(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    isAmbient: Boolean,
    allowInfiniteAnimations: Boolean,
    animationsEnabled: Boolean,
    nonAmbientLightAlpha: Float,
    nonAmbientUiAlpha: Float,
    rightRailWidth: Dp,
    onOpenControlSheet: () -> Unit,
    onFavoritesCtaClick: () -> Unit,
    onSearchBarClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 20.dp, end = rightRailWidth, top = 16.dp, bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            ClockAndDateBlock(
                palette = palette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                clockStyle = MadoiroTypographyTokens.ClockPortrait,
                nonAmbientLightAlpha = nonAmbientLightAlpha,
                modifier = Modifier.weight(1f),
            )
            TuneSheetButton(
                palette = palette,
                isAmbient = isAmbient,
                animationsEnabled = animationsEnabled,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
                onClick = onOpenControlSheet,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        HorizonLightRibbon(
            palette = palette,
            isAmbient = isAmbient,
            allowInfiniteAnimations = allowInfiniteAnimations,
        )

        Spacer(modifier = Modifier.height(6.dp))

        NextStepLine(
            palette = palette,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
        )

        Spacer(modifier = Modifier.weight(1f))

        EmptyFavoritesGuideCard(
            palette = palette,
            isAmbient = isAmbient,
            animationsEnabled = animationsEnabled,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            onChooseApps = onFavoritesCtaClick,
        )

        Spacer(modifier = Modifier.height(12.dp))

        SearchEntryBar(
            palette = palette,
            isAmbient = isAmbient,
            animationsEnabled = animationsEnabled,
            nonAmbientUiAlpha = nonAmbientUiAlpha,
            onClick = onSearchBarClick,
        )
    }
}

@Composable
private fun LandscapeHomeLayout(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    clockStyle: TextStyle,
    isAmbient: Boolean,
    allowInfiniteAnimations: Boolean,
    animationsEnabled: Boolean,
    nonAmbientLightAlpha: Float,
    nonAmbientUiAlpha: Float,
    rightRailWidth: Dp,
    onOpenControlSheet: () -> Unit,
    onFavoritesCtaClick: () -> Unit,
    onSearchBarClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 20.dp, end = rightRailWidth, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            ClockAndDateBlock(
                palette = palette,
                formattedTime = formattedTime,
                formattedDate = formattedDate,
                clockStyle = clockStyle,
                nonAmbientLightAlpha = nonAmbientLightAlpha,
            )

            Spacer(modifier = Modifier.height(12.dp))

            HorizonLightRibbon(
                palette = palette,
                isAmbient = isAmbient,
                allowInfiniteAnimations = allowInfiniteAnimations,
            )

            Spacer(modifier = Modifier.height(6.dp))

            NextStepLine(
                palette = palette,
                nonAmbientUiAlpha = nonAmbientUiAlpha,
            )
        }

        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TuneSheetButton(
                    palette = palette,
                    isAmbient = isAmbient,
                    animationsEnabled = animationsEnabled,
                    nonAmbientUiAlpha = nonAmbientUiAlpha,
                    onClick = onOpenControlSheet,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EmptyFavoritesGuideCard(
                        palette = palette,
                        isAmbient = isAmbient,
                        animationsEnabled = animationsEnabled,
                        nonAmbientUiAlpha = nonAmbientUiAlpha,
                        onChooseApps = onFavoritesCtaClick,
                    )

                    SearchEntryBar(
                        palette = palette,
                        isAmbient = isAmbient,
                        animationsEnabled = animationsEnabled,
                        nonAmbientUiAlpha = nonAmbientUiAlpha,
                        onClick = onSearchBarClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockAndDateBlock(
    palette: ResolvedScenePalette,
    formattedTime: String,
    formattedDate: String,
    clockStyle: TextStyle,
    nonAmbientLightAlpha: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clockBacklightGlow(
            palette = palette,
            nonAmbientLightAlpha = nonAmbientLightAlpha,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = formattedTime,
            style = clockStyle,
            color = Color(palette.clockInkArgb),
            maxLines = 1,
        )
        Text(
            text = formattedDate,
            style = MadoiroTypographyTokens.DateHeader,
            color = Color(palette.secondaryInkArgb),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TuneSheetButton(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    Box(
        modifier = Modifier
            .alpha(nonAmbientUiAlpha)
            .size(48.dp)
            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
            .clickable(
                enabled = !isAmbient,
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "見た目と診断を開く"
                if (isAmbient) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MadoiroIcons.TuneIcon,
            contentDescription = null,
            tint = Color(palette.secondaryInkArgb),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun NextStepLine(
    palette: ResolvedScenePalette,
    nonAmbientUiAlpha: Float,
) {
    Text(
        text = "次の一手 · Step 4 で予定・電車と連携",
        style = MaterialTheme.typography.bodySmall,
        color = Color(palette.secondaryInkArgb),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.alpha(nonAmbientUiAlpha),
    )
}

@Composable
private fun EmptyFavoritesGuideCard(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onChooseApps: () -> Unit,
) {
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val borderColor = Color(palette.secondaryInkArgb).copy(alpha = 0.22f)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)

    val buttonInteraction = remember { MutableInteractionSource() }
    val buttonRipple = remember(onAccent, animationsEnabled) {
        LightRippleIndication(
            color = onAccent,
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    Surface(
        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha)
            .coloredGlowShadow(
                glowColor = accent.copy(alpha = 0.24f),
                cornerRadius = MadoiroShapeTokens.CardCorner,
                elevation = 8.dp,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "よく使うアプリをここに置けます",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            Text(
                text = "1タップで開くアプリを5件ほど並べるのがおすすめです",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Normal,
                color = secondaryInk,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                color = accent,
                contentColor = onAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(MadoiroShapeTokens.CardCorner))
                    .clickable(
                        enabled = !isAmbient,
                        interactionSource = buttonInteraction,
                        indication = buttonRipple,
                        role = Role.Button,
                        onClick = onChooseApps,
                    )
                    .semantics {
                        if (isAmbient) disabled()
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.PlusIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "アプリを選ぶ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchEntryBar(
    palette: ResolvedScenePalette,
    isAmbient: Boolean,
    animationsEnabled: Boolean,
    nonAmbientUiAlpha: Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val hintInk = Color(palette.hintInkArgb)
    val ribbonBrush = Brush.horizontalGradient(
        palette.horizonRibbonColorsArgb.map { Color(it).copy(alpha = 0.80f) },
    )
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.orbPrimaryArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.orbPrimaryArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(nonAmbientUiAlpha)
            .heightIn(min = 48.dp)
            .coloredGlowShadow(
                glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.26f),
                cornerRadius = MadoiroShapeTokens.OuterCorner,
                elevation = 8.dp,
            )
            .clip(shape)
            .background(cardColor, shape)
            .border(width = 1.5.dp, brush = ribbonBrush, shape = shape)
            .clickable(
                enabled = !isAmbient,
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (isAmbient) disabled()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MadoiroIcons.SearchIcon,
            contentDescription = null,
            tint = hintInk,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = "アプリをさがす",
            style = MaterialTheme.typography.bodyMedium,
            color = hintInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
