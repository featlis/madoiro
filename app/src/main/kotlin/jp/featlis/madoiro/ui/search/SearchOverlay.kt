package jp.featlis.madoiro.ui.search

import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.fluentSurface
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.MatchedAppResult
import jp.featlis.madoiro.domain.search.FuzzyAppMatcher
import jp.featlis.madoiro.ui.drawer.AppIconTile
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.LightWaveLoader
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.light.flowingLightBorder
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal const val SEARCH_BORDER_IDLE_TIMEOUT_MS = 5_000L

@Composable
fun SearchOverlay(
    apps: List<AppEntry>,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    animationsEnabled: Boolean,
    allowInfiniteAnimations: Boolean,
    onClose: () -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    isLoadingApps: Boolean = false,
    showBackdrop: Boolean = true,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var inputPulseCounter by remember { mutableIntStateOf(0) }
    var topMatchBounds by remember { mutableStateOf<Rect?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val searchIndex = remember(apps) {
        FuzzyAppMatcher.buildIndex(apps)
    }

    val results = remember(query, searchIndex) {
        FuzzyAppMatcher.search(query = query, index = searchIndex, includeHidden = false)
    }

    val topMatchKey = results.firstOrNull()?.app?.appKey
    val topMatchConvergence = remember { Animatable(1f) }
    LaunchedEffect(topMatchKey, animationsEnabled, palette.lightMotion) {
        if (topMatchKey != null && animationsEnabled && palette.lightMotion != LightMotion.OFF) {
            topMatchConvergence.snapTo(0.22f)
            topMatchConvergence.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = MadoiroMotionEasing),
            )
        } else {
            topMatchConvergence.snapTo(1f)
        }
    }

    var isBorderIdlePaused by remember { mutableStateOf(false) }
    LaunchedEffect(inputPulseCounter, query, allowInfiniteAnimations, palette.lightMotion) {
        isBorderIdlePaused = false
        if (allowInfiniteAnimations && palette.lightMotion == LightMotion.DRIFT) {
            delay(SEARCH_BORDER_IDLE_TIMEOUT_MS)
            isBorderIdlePaused = true
        }
    }
    val isSearchLightAnimated = allowInfiniteAnimations &&
        palette.lightMotion == LightMotion.DRIFT &&
        !isBorderIdlePaused
    val searchBorderPhaseProvider: () -> Float
    if (isSearchLightAnimated) {
        val searchTransition = rememberInfiniteTransition(label = "madoiro_search_light")
        val borderState = searchTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "search_input_border_phase",
        )
        searchBorderPhaseProvider = remember(borderState) { { borderState.value } }
    } else {
        searchBorderPhaseProvider = remember { { 0.2f } }
    }

    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val hintInk = Color(palette.hintInkArgb)
    val accent = Color(palette.accentArgb)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val spectrumColors = remember(palette.lightSpectrumArgb) {
        palette.lightSpectrumArgb.map { Color(it) }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val isLandscape = maxWidth > maxHeight

        if (showBackdrop) {
            BeppuBayBackdrop(
                palette = palette,
                horizonYRatio = if (isLandscape) 0.46f else 0.42f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(palette.scrimArgb).copy(alpha = if (showBackdrop) 0.36f else 0.50f))
                .pointerInput(Unit) {
                    detectTapGestures {}
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Search input bar
            val searchShape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(if (isSearchLightAnimated) "search_bar_animated" else "search_bar_paused")
                    .coloredGlowShadow(
                        glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.34f),
                        cornerRadius = MadoiroShapeTokens.OuterCorner,
                        elevation = 10.dp,
                    )
                    .fluentSurface(
                        palette = palette,
                        shape = searchShape,
                        variant = FluentSurfaceVariant.ACRYLIC_CARD,
                    )
                    .flowingLightBorder(
                        colors = spectrumColors,
                        phaseProvider = searchBorderPhaseProvider,
                        cornerRadius = MadoiroShapeTokens.OuterCorner,
                        strokeWidth = 1.5.dp,
                        alpha = if (palette.lightMotion == LightMotion.OFF) 0.50f else 0.90f,
                        isAnimated = isSearchLightAnimated,
                    )
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                        .clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = "検索を閉じる" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MadoiroIcons.CloseIcon,
                        contentDescription = null,
                        tint = bodyInk,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "アプリをさがす",
                            style = MaterialTheme.typography.bodyLarge,
                            color = hintInk,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            inputPulseCounter++
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = bodyInk,
                            fontWeight = FontWeight.Normal,
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                results.firstOrNull()?.let { top ->
                                    onLaunchApp(top.app, topMatchBounds)
                                    onClose()
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("search_input"),
                    )
                }

                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                            .clickable(role = Role.Button) {
                                query = ""
                                inputPulseCounter++
                            }
                            .semantics { contentDescription = "検索文字を消去" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.CloseIcon,
                            contentDescription = null,
                            tint = secondaryInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MadoiroIcons.SearchIcon,
                            contentDescription = null,
                            tint = hintInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            LightWaveLoader(
                palette = palette,
                allowInfiniteAnimations = allowInfiniteAnimations,
                isActive = isLoadingApps,
                inputPulseCounter = inputPulseCounter,
            )

            when {
                query.isBlank() -> Unit

                results.isEmpty() -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "「$query」に一致するアプリはありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("search_results"),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = results,
                            key = { _, item ->
                                "${item.app.appKey.packageName}/${item.app.appKey.className}/${item.app.appKey.userSerialNumber}"
                            },
                        ) { index, result ->
                            MatchedAppRow(
                                result = result,
                                isTopMatch = index == 0,
                                palette = palette,
                                monochromeIcons = monochromeIcons,
                                iconCache = iconCache,
                                iconLoader = iconLoader,
                                animationsEnabled = animationsEnabled,
                                isBorderAnimated = isSearchLightAnimated,
                                borderPhaseProvider = searchBorderPhaseProvider,
                                topMatchConvergenceProvider = { topMatchConvergence.value },
                                onBoundsChanged = { bounds ->
                                    if (index == 0 && bounds != topMatchBounds) {
                                        topMatchBounds = bounds
                                    }
                                },
                                onLaunch = { bounds ->
                                    onLaunchApp(result.app, bounds)
                                    onClose()
                                },
                                onLongPress = { onLongPressApp(result.app) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatchedAppRow(
    result: MatchedAppResult,
    isTopMatch: Boolean,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    animationsEnabled: Boolean,
    isBorderAnimated: Boolean,
    borderPhaseProvider: () -> Float,
    topMatchConvergenceProvider: () -> Float,
    onBoundsChanged: (Rect?) -> Unit,
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val spectrumColors = remember(palette.lightSpectrumArgb) {
        palette.lightSpectrumArgb.map { Color(it) }
    }
    val convergenceBrush = remember(palette.orbPrimaryArgb, palette.accentArgb) {
        Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                Color(palette.orbPrimaryArgb).copy(alpha = 0.22f),
                Color(palette.accentArgb).copy(alpha = 0.28f),
                Color.Transparent,
            ),
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
            cornerRadius = MadoiroShapeTokens.CardCorner,
        )
    }
    val convergenceCoreColor = Color(palette.orbPrimaryCoreArgb)
    val convergenceAccentColor = Color(palette.accentArgb)
    val convergenceBlend = if (palette.isLight) BlendMode.SrcOver else BlendMode.Screen
    var rowBounds by remember { mutableStateOf<Rect?>(null) }

    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            val next = Rect(
                b.left.roundToInt(),
                b.top.roundToInt(),
                b.right.roundToInt(),
                b.bottom.roundToInt(),
            )
            if (next != rowBounds) {
                rowBounds = next
                onBoundsChanged(next)
            }
        }
        .then(
            if (isTopMatch) {
                Modifier
                    .testTag("search_top_match")
                    .coloredGlowShadow(
                        glowColor = convergenceAccentColor.copy(alpha = 0.36f),
                        cornerRadius = MadoiroShapeTokens.CardCorner,
                        elevation = 10.dp,
                    )
                    .fluentSurface(
                        palette = palette,
                        shape = shape,
                        variant = FluentSurfaceVariant.ACRYLIC_CARD,
                    )
                    .clip(shape)
                    .background(Color(palette.matchedRowLayer1Argb))
                    .background(Color(palette.matchedRowLayer2Argb))
                    .drawBehind {
                        val pulse = topMatchConvergenceProvider().coerceIn(0f, 1f)
                        val progress = ((pulse - 0.22f) / 0.78f).coerceIn(0f, 1f)
                        val waveAlpha = if (pulse < 0.99f) 0.68f * (1f - progress) else 0f
                        if (waveAlpha > 0.01f && size.width > 0f && size.height > 0f) {
                            val focalPoint = Offset(
                                x = size.width * (0.14f + 0.36f * progress),
                                y = size.height * 0.5f,
                            )
                            val burstRadius = maxOf(size.width, size.height) * (0.28f + 0.85f * progress)
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    0.0f to Color.White.copy(alpha = (waveAlpha * 0.65f).coerceIn(0f, 0.90f)),
                                    0.32f to convergenceCoreColor.copy(alpha = (waveAlpha * 0.52f).coerceIn(0f, 0.85f)),
                                    0.68f to convergenceAccentColor.copy(alpha = (waveAlpha * 0.25f).coerceIn(0f, 0.60f)),
                                    1.0f to Color.Transparent,
                                    center = focalPoint,
                                    radius = burstRadius,
                                ),
                                cornerRadius = CornerRadius(
                                    MadoiroShapeTokens.CardCorner.toPx(),
                                    MadoiroShapeTokens.CardCorner.toPx(),
                                ),
                                blendMode = convergenceBlend,
                            )
                            drawRoundRect(
                                brush = convergenceBrush,
                                alpha = waveAlpha * 0.6f,
                                cornerRadius = CornerRadius(
                                    MadoiroShapeTokens.CardCorner.toPx(),
                                    MadoiroShapeTokens.CardCorner.toPx(),
                                ),
                            )
                        }
                    }
                    .flowingLightBorder(
                        colors = spectrumColors,
                        phaseProvider = borderPhaseProvider,
                        cornerRadius = MadoiroShapeTokens.CardCorner,
                        strokeWidth = 1.6.dp,
                        alpha = if (palette.lightMotion == LightMotion.OFF) 0.55f else 0.94f,
                        isAnimated = isBorderAnimated,
                    )
            } else {
                Modifier
                    .fluentSurface(
                        palette = palette,
                        shape = shape,
                        variant = FluentSurfaceVariant.ACRYLIC_CARD,
                    )
                    .clip(shape)
            },
        )
        .combinedClickable(
            interactionSource = interactionSource,
            indication = ripple,
            role = Role.Button,
            onClick = { onLaunch(rowBounds) },
            onLongClick = onLongPress,
        )
        .padding(horizontal = 12.dp, vertical = 10.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIconTile(
            app = result.app,
            palette = palette,
            monochromeIcons = monochromeIcons,
            iconCache = iconCache,
            iconLoader = iconLoader,
            size = 44.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            // Primary text on two-layer third-color matched row MUST use bodyInk (CR >= 5.43).
            Text(
                text = result.app.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
