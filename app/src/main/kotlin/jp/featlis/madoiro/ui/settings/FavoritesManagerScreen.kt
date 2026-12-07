package jp.featlis.madoiro.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.data.db.AppStateRepository
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.ui.drawer.AppIconTile
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

@Composable
fun FavoritesManagerScreen(
    palette: ResolvedScenePalette,
    favoriteApps: List<AppEntry>,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    onOpenFavoritesPicker: () -> Unit,
    onReorderFavorites: (List<AppKey>) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    maxFavorites: Int = AppStateRepository.DEFAULT_MAX_FAVORITES,
    homeFavoritesViewMode: HomeFavoritesViewMode = HomeFavoritesViewMode.LIST,
    onSelectHomeFavoritesViewMode: (HomeFavoritesViewMode) -> Unit = {},
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${favoriteApps.size} / $maxFavorites 件",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            Button(
                onClick = onOpenFavoritesPicker,
                shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(text = "アプリを選ぶ", fontWeight = FontWeight.Medium)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                HomeFavoritesViewMode.LIST to "名前付き",
                HomeFavoritesViewMode.ICON_ONLY to "アイコンのみ",
            ).forEach { (mode, label) ->
                val isSelected = mode == homeFavoritesViewMode
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectHomeFavoritesViewMode(mode) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else secondaryInk.copy(alpha = 0.28f),
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = bodyInk,
                        selectedContainerColor = accent.copy(alpha = 0.16f),
                        selectedLabelColor = bodyInk,
                    ),
                    label = {
                        Text(
                            text = if (isSelected) "✓ $label" else label,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (favoriteApps.isEmpty()) {
                item(key = "empty_favorites") {
                    Surface(
                        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                        color = cardBg,
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.20f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "お気に入りはまだ登録されていません",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryInk,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = favoriteApps,
                    key = { _, app -> "${app.appKey.packageName}_${app.appKey.className}_${app.appKey.userSerialNumber}" },
                ) { index, app ->
                    FavoriteManagerRow(
                        app = app,
                        palette = palette,
                        monochromeIcons = monochromeIcons,
                        iconCache = iconCache,
                        iconLoader = iconLoader,
                        canMoveUp = index > 0,
                        canMoveDown = index < favoriteApps.lastIndex,
                        onMoveUp = {
                            if (index > 0) {
                                val keys = favoriteApps.map { it.appKey }.toMutableList()
                                val moved = keys.removeAt(index)
                                keys.add(index - 1, moved)
                                onReorderFavorites(keys)
                            }
                        },
                        onMoveDown = {
                            if (index < favoriteApps.lastIndex) {
                                val keys = favoriteApps.map { it.appKey }.toMutableList()
                                val moved = keys.removeAt(index)
                                keys.add(index + 1, moved)
                                onReorderFavorites(keys)
                            }
                        },
                        onRemove = { onToggleFavorite(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteManagerRow(
    app: AppEntry,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(cardBg)
            .border(1.dp, secondaryInk.copy(alpha = 0.20f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIconTile(
            app = app,
            palette = palette,
            monochromeIcons = monochromeIcons,
            iconCache = iconCache,
            iconLoader = iconLoader,
            size = 40.dp,
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = bodyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ManagerRowActionButton(
            label = "上へ",
            contentDescription = "${app.label}を上へ",
            enabled = canMoveUp,
            accent = accent,
            secondaryInk = secondaryInk,
            onClick = onMoveUp,
        )
        ManagerRowActionButton(
            label = "下へ",
            contentDescription = "${app.label}を下へ",
            enabled = canMoveDown,
            accent = accent,
            secondaryInk = secondaryInk,
            onClick = onMoveDown,
        )
        ManagerRowActionButton(
            label = "解除",
            contentDescription = "${app.label}を解除",
            enabled = true,
            accent = secondaryInk,
            secondaryInk = secondaryInk,
            onClick = onRemove,
        )
    }
}

@Composable
private fun ManagerRowActionButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    accent: Color,
    secondaryInk: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (enabled) accent.copy(alpha = 0.55f) else secondaryInk.copy(alpha = 0.20f),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (enabled) accent else secondaryInk.copy(alpha = 0.40f),
        )
    }
}
