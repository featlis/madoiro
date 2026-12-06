package jp.featlis.madoiro.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.ui.light.LightRippleIndication
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionBottomSheet(
    app: AppEntry,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    animationsEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnterReorderMode: () -> Unit,
    onHideApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestUninstall: () -> Unit,
) {
    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetBgInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxSheetHeight = maxHeight * 0.85f
        val sheetShape = RoundedCornerShape(
            topStart = MadoiroShapeTokens.OuterCorner,
            topEnd = MadoiroShapeTokens.OuterCorner,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = maxSheetHeight)
                .background(color = cardBg, shape = sheetShape)
                .border(
                    width = 1.dp,
                    color = secondaryInk.copy(alpha = 0.18f),
                    shape = sheetShape,
                ),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = sheetBgInteraction,
                        indication = null,
                        onClick = {},
                    ),
            )

            CompositionLocalProvider(LocalContentColor provides bodyInk) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        BottomSheetDefaults.DragHandle(color = secondaryInk.copy(alpha = 0.4f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = bodyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = app.appKey.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = secondaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    HorizontalDivider(color = secondaryInk.copy(alpha = 0.16f))

                    ActionSheetRow(
                        label = if (app.isFavorite) "お気に入りから外す" else "お気に入りに追加",
                        ink = bodyInk,
                        accent = accent,
                        animationsEnabled = animationsEnabled,
                        onClick = onToggleFavorite,
                    )

                    if (app.isFavorite) {
                        ActionSheetRow(
                            label = "お気に入りの順序を並び替える",
                            ink = bodyInk,
                            accent = accent,
                            animationsEnabled = animationsEnabled,
                            onClick = onEnterReorderMode,
                        )
                    }

                    ActionSheetRow(
                        label = "非表示にする",
                        ink = bodyInk,
                        accent = accent,
                        animationsEnabled = animationsEnabled,
                        onClick = onHideApp,
                    )

                    ActionSheetRow(
                        label = "アプリ情報",
                        ink = bodyInk,
                        accent = accent,
                        animationsEnabled = animationsEnabled,
                        onClick = onOpenAppInfo,
                    )

                    ActionSheetRow(
                        label = if (!app.isSystemApp) "アンインストール" else "アプリ情報（無効化）",
                        ink = if (!app.isSystemApp) accent else bodyInk,
                        accent = accent,
                        animationsEnabled = animationsEnabled,
                        onClick = onRequestUninstall,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ActionSheetRow(
    label: String,
    ink: Color,
    accent: Color,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
    val interactionSource = remember { MutableInteractionSource() }
    val ripple = remember(accent, animationsEnabled) {
        LightRippleIndication(
            color = accent,
            bounded = true,
            animationsEnabled = animationsEnabled,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = ink,
        )
    }
}
