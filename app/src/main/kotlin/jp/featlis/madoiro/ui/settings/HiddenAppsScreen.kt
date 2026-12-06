package jp.featlis.madoiro.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

@Composable
fun HiddenAppsScreen(
    palette: ResolvedScenePalette,
    hiddenApps: List<AppEntry>,
    onUnhideApp: (AppKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "再表示したアプリは一覧に戻ります（お気に入りには自動復帰しません）。",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryInk,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hiddenApps.isEmpty()) {
                item(key = "empty_hidden") {
                    Surface(
                        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                        color = cardBg,
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.20f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "非表示にしたアプリはありません",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryInk,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(
                    items = hiddenApps,
                    key = { "${it.appKey.packageName}_${it.appKey.className}_${it.appKey.userSerialNumber}" },
                ) { app ->
                    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(shape)
                            .background(cardBg)
                            .border(1.dp, secondaryInk.copy(alpha = 0.20f), shape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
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
                        OutlinedButton(
                            onClick = { onUnhideApp(app.appKey) },
                            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                            border = BorderStroke(1.dp, accent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = "${app.label}を再表示"
                                },
                        ) {
                            Text(text = "再表示", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
