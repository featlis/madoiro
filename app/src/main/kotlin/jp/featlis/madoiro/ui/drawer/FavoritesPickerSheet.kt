package jp.featlis.madoiro.ui.drawer

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.db.AppStateRepository
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.ui.light.FluentSurfaceVariant
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.light.fluentSurface
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesPickerSheet(
    apps: List<AppEntry>,
    initialSelectedKeys: List<AppKey>,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    onDismiss: () -> Unit,
    onSave: (List<AppKey>) -> Unit,
    maxFavorites: Int = AppStateRepository.DEFAULT_MAX_FAVORITES,
) {
    val effectiveLimit = maxFavorites.coerceIn(1, AppStateRepository.HARD_MAX_FAVORITES)
    val visibleApps = remember(apps) { apps.filter { !it.isHidden } }
    val selectedKeys = remember(effectiveLimit) {
        mutableStateListOf<AppKey>().apply {
            addAll(initialSelectedKeys.distinct().take(effectiveLimit))
        }
    }
    LaunchedEffect(initialSelectedKeys, effectiveLimit) {
        val next = initialSelectedKeys.distinct().take(effectiveLimit)
        if (selectedKeys.toList() != next) {
            selectedKeys.clear()
            selectedKeys.addAll(next)
        }
    }
    var limitNoticeVisible by remember { mutableStateOf(false) }

    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val dragOffsetY = remember { Animatable(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxSheetHeight = maxHeight * 0.88f
        val sheetShape = RoundedCornerShape(
            topStart = MadoiroShapeTokens.OuterCorner,
            topEnd = MadoiroShapeTokens.OuterCorner,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = maxSheetHeight)
                .graphicsLayer { translationY = dragOffsetY.value }
                .coloredGlowShadow(
                    glowColor = Color(palette.orbPrimaryArgb).copy(alpha = 0.24f),
                    cornerRadius = MadoiroShapeTokens.OuterCorner,
                    elevation = 12.dp,
                )
                .fluentSurface(
                    palette = palette,
                    shape = sheetShape,
                    variant = FluentSurfaceVariant.ACRYLIC_SHEET,
                ),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures {}
                    },
            )

            CompositionLocalProvider(LocalContentColor provides bodyInk) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BottomSheetPillDragHandle(
                        color = secondaryInk.copy(alpha = 0.42f),
                        dragOffsetY = dragOffsetY,
                        animationsEnabled = true,
                        contentDescription = "お気に入り選択シートを閉じる",
                        onDismiss = onDismiss,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "お気に入りを選ぶ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = bodyInk,
                        )
                        Text(
                            text = "選択中 ${selectedKeys.size} / $effectiveLimit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                        )
                    }

                    if (limitNoticeVisible) {
                        Text(
                            text = "お気に入りは最大${effectiveLimit}件まで登録できます",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                        )
                    }

                    if (visibleApps.isEmpty()) {
                        Text(
                            text = "選べるアプリがありません。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryInk,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .testTag("favorites_picker_list"),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = visibleApps,
                                key = { "${it.appKey.packageName}/${it.appKey.className}/${it.appKey.userSerialNumber}" },
                            ) { app ->
                                val isSelected = app.appKey in selectedKeys
                                val rowShape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(rowShape)
                                        .background(
                                            if (isSelected) accent.copy(alpha = 0.14f) else Color.Transparent,
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accent else secondaryInk.copy(alpha = 0.22f),
                                            shape = rowShape,
                                        )
                                        .clickable(role = Role.Checkbox) {
                                            if (isSelected) {
                                                selectedKeys.remove(app.appKey)
                                                limitNoticeVisible = false
                                            } else if (selectedKeys.size >= effectiveLimit) {
                                                limitNoticeVisible = true
                                            } else {
                                                selectedKeys.add(app.appKey)
                                                limitNoticeVisible = false
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AppIconTile(
                                        app = app,
                                        palette = palette,
                                        monochromeIcons = monochromeIcons,
                                        iconCache = iconCache,
                                        iconLoader = iconLoader,
                                        size = 44.dp,
                                    )
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                        color = bodyInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isSelected) {
                                        Text(
                                            text = "✓",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = accent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(text = "キャンセル", fontWeight = FontWeight.Medium)
                        }
                        Button(
                            onClick = { onSave(selectedKeys.toList()) },
                            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = onAccent,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(text = "保存", fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(modifier = Modifier.heightIn(min = 4.dp))
                }
            }
        }
    }
}
