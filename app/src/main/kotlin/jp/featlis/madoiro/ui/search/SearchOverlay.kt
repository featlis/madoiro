package jp.featlis.madoiro.ui.search

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import jp.featlis.madoiro.domain.model.MatchedAppResult
import jp.featlis.madoiro.domain.search.FuzzyAppMatcher
import jp.featlis.madoiro.ui.drawer.AppIconTile
import jp.featlis.madoiro.ui.light.BeppuBayBackdrop
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.light.LightWaveLoader
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.theme.MadoiroIcons
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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
    var query by remember { mutableStateOf("") }
    var isSettling by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(query, animationsEnabled) {
        if (animationsEnabled && query.isNotBlank()) {
            isSettling = true
            delay(120L)
            isSettling = false
        } else {
            isSettling = false
        }
    }

    val results = remember(query, apps) {
        FuzzyAppMatcher.search(query = query, apps = apps, includeHidden = false)
    }

    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val hintInk = Color(palette.hintInkArgb)
    val accent = Color(palette.accentArgb)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val ribbonBrush = Brush.horizontalGradient(
        palette.horizonRibbonColorsArgb.map { Color(it).copy(alpha = 0.85f) },
    )
    val backdropInteraction = remember { MutableInteractionSource() }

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
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = {},
                ),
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
                    .coloredGlowShadow(
                        glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.28f),
                        cornerRadius = MadoiroShapeTokens.OuterCorner,
                        elevation = 8.dp,
                    )
                    .clip(searchShape)
                    .background(cardColor, searchShape)
                    .border(width = 1.5.dp, brush = ribbonBrush, shape = searchShape)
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
                        onValueChange = { query = it },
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
                                    onLaunchApp(top.app, null)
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
                            .clickable(role = Role.Button) { query = "" }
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

            if (isLoadingApps || isSettling) {
                LightWaveLoader(
                    palette = palette,
                    allowInfiniteAnimations = allowInfiniteAnimations,
                )
            }

            when {
                query.isBlank() -> {
                    Text(
                        text = "ひらがな・カタカナ・ローマ字・英語でさがせます（例: らいん / youtube / rain）",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryInk,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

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
    onLaunch: (Rect?) -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val ribbonBrush = Brush.horizontalGradient(
        palette.horizonRibbonColorsArgb.map { Color(it).copy(alpha = 0.88f) },
    )
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(palette.accentArgb, animationsEnabled) {
        LightRippleIndication(
            color = Color(palette.accentArgb),
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }
    var rowBounds by remember { mutableStateOf<Rect?>(null) }

    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            rowBounds = Rect(
                b.left.roundToInt(),
                b.top.roundToInt(),
                b.right.roundToInt(),
                b.bottom.roundToInt(),
            )
        }
        .then(
            if (isTopMatch) {
                Modifier
                    .testTag("search_top_match")
                    .coloredGlowShadow(
                        glowColor = Color(palette.accentArgb).copy(alpha = 0.30f),
                        cornerRadius = MadoiroShapeTokens.CardCorner,
                        elevation = 8.dp,
                    )
                    .clip(shape)
                    .background(cardColor)
                    .background(Color(palette.matchedRowLayer1Argb))
                    .background(Color(palette.matchedRowLayer2Argb))
                    .border(width = 1.5.dp, brush = ribbonBrush, shape = shape)
            } else {
                Modifier
                    .clip(shape)
                    .background(cardColor)
                    .border(width = 1.dp, color = secondaryInk.copy(alpha = 0.22f), shape = shape)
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
