package jp.featlis.madoiro.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.featlis.madoiro.data.haptics.MadoiroHaptics
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.abs

/**
 * Right-edge alphabet/gojuon index rail with Android system-gesture exclusion and TalkBack fallback.
 */
@Composable
fun AlphabetIndexBar(
    activeBuckets: List<String>,
    palette: ResolvedScenePalette,
    haptics: MadoiroHaptics?,
    isTouchExplorationEnabled: Boolean,
    onSelectBucket: (String) -> Unit,
    modifier: Modifier = Modifier,
    onScrubActiveChanged: (Boolean) -> Unit = {},
) {
    if (activeBuckets.isEmpty()) return

    val layoutDirection = LocalLayoutDirection.current
    val gestureRightPadding = WindowInsets.systemGestures
        .asPaddingValues()
        .calculateRightPadding(layoutDirection)
    val rightInset = maxOf(20.dp, gestureRightPadding)

    if (isTouchExplorationEnabled) {
        TalkBackBucketChipsRail(
            activeBuckets = activeBuckets,
            palette = palette,
            haptics = haptics,
            rightInset = rightInset,
            onSelectBucket = onSelectBucket,
            modifier = modifier,
        )
        return
    }

    var scrubbedBucket by remember { mutableStateOf<String?>(null) }
    val latestBuckets by rememberUpdatedState(activeBuckets)
    val latestOnSelectBucket by rememberUpdatedState(onSelectBucket)
    val latestOnScrubActiveChanged by rememberUpdatedState(onScrubActiveChanged)
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val exclusionBandHeightPx = with(density) { 200.dp.toPx() }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .padding(end = rightInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val currentBubble = scrubbedBucket
        if (currentBubble != null) {
            ThirdColorIndexBubble(
                letter = currentBubble,
                palette = palette,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .width(48.dp)
                .fillMaxHeight()
                .testTag("alphabet_index_bar")
                .systemGestureExclusion { coords ->
                    val h = coords.size.height.toFloat()
                    val w = coords.size.width.toFloat()
                    val railWidth = with(density) { 24.dp.toPx() }.coerceAtMost(w)
                    val band = exclusionBandHeightPx.coerceAtMost(h)
                    val top = ((h - band) / 2f).coerceAtLeast(0f)
                    Rect(
                        left = (w - railWidth).coerceAtLeast(0f),
                        top = top,
                        right = w,
                        bottom = top + band,
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        var decided = false
                        var scrubbing = false
                        var lastBucket: String? = null

                        fun bucketAtY(y: Float): String? {
                            val currentBuckets = latestBuckets
                            if (currentBuckets.isEmpty()) return null
                            val heightPx = size.height.coerceAtLeast(1)
                            val fraction = (y / heightPx.toFloat()).coerceIn(0f, 0.9999f)
                            val idx = (fraction * currentBuckets.size).toInt()
                                .coerceIn(0, currentBuckets.lastIndex)
                            return currentBuckets[idx]
                        }

                        latestOnScrubActiveChanged(true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    if (scrubbing) {
                                        change.consume()
                                        haptics?.indexCommit()
                                    } else if (!decided) {
                                        change.consume()
                                        val tappedBucket = bucketAtY(change.position.y)
                                        if (tappedBucket != null) {
                                            haptics?.indexCommit()
                                            latestOnSelectBucket(tappedBucket)
                                        }
                                    }
                                    break
                                }

                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y

                                if (!decided) {
                                    if (dx < -touchSlop && abs(dx) > abs(dy) * 1.5f) {
                                        // Yield only on an explicit leftward swipe away from the right edge.
                                        break
                                    } else if (abs(dy) > touchSlop * 0.4f) {
                                        decided = true
                                        scrubbing = true
                                    }
                                }

                                if (scrubbing) {
                                    change.consume()
                                    val bucket = bucketAtY(change.position.y)
                                    if (bucket != null && bucket != lastBucket) {
                                        lastBucket = bucket
                                        scrubbedBucket = bucket
                                        haptics?.indexTick()
                                        latestOnSelectBucket(bucket)
                                    }
                                }
                            }
                        } finally {
                            scrubbedBucket = null
                            latestOnScrubActiveChanged(false)
                        }
                    }
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            val isCompactHeight = maxHeight < 420.dp
            val displayedBuckets = remember(activeBuckets, isCompactHeight) {
                if (!isCompactHeight || activeBuckets.size <= 12) {
                    activeBuckets
                } else {
                    val step = (activeBuckets.size / 10).coerceAtLeast(2)
                    activeBuckets.filterIndexed { index, _ ->
                        index == 0 || index == activeBuckets.lastIndex || index % step == 0
                    }
                }
            }
            val highlightedDisplayBucket = remember(scrubbedBucket, activeBuckets, displayedBuckets) {
                val active = scrubbedBucket ?: return@remember null
                if (active in displayedBuckets) return@remember active
                val activeIdx = activeBuckets.indexOf(active)
                if (activeIdx < 0) return@remember null
                displayedBuckets.lastOrNull { activeBuckets.indexOf(it) <= activeIdx } ?: displayedBuckets.firstOrNull()
            }

            Column(
                modifier = Modifier
                    .width(24.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                displayedBuckets.forEach { bucket ->
                    val isSelected = bucket == highlightedDisplayBucket
                    Text(
                        text = bucket,
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color = if (isSelected) {
                            Color(palette.accentArgb)
                        } else {
                            Color(palette.secondaryInkArgb)
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThirdColorIndexBubble(
    letter: String,
    palette: ResolvedScenePalette,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
    val ribbonBrush = Brush.horizontalGradient(
        palette.horizonRibbonColorsArgb.map { Color(it).copy(alpha = 0.85f) },
    )
    Box(
        modifier = Modifier
            .size(56.dp)
            .coloredGlowShadow(
                glowColor = Color(palette.accentArgb).copy(alpha = 0.35f),
                cornerRadius = MadoiroShapeTokens.CardCorner,
                elevation = 8.dp,
            )
            .clip(shape)
            .background(Color(palette.cardSurfaceArgb))
            .background(Color(palette.matchedRowLayer1Argb))
            .background(Color(palette.matchedRowLayer2Argb))
            .border(width = 1.5.dp, brush = ribbonBrush, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
            color = Color(palette.bodyInkArgb),
        )
    }
}

@Composable
private fun TalkBackBucketChipsRail(
    activeBuckets: List<String>,
    palette: ResolvedScenePalette,
    haptics: MadoiroHaptics?,
    rightInset: androidx.compose.ui.unit.Dp,
    onSelectBucket: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val borderColor = Color(palette.secondaryInkArgb).copy(alpha = 0.25f)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(end = rightInset)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.End,
    ) {
        activeBuckets.forEach { bucket ->
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(shape)
                    .background(cardBg)
                    .border(1.dp, borderColor, shape)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            haptics?.indexCommit()
                            onSelectBucket(bucket)
                        },
                    )
                    .semantics {
                        contentDescription = "$bucket 行へ移動"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = bucket,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = Color(palette.bodyInkArgb),
                )
            }
        }
    }
}
