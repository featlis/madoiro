package jp.featlis.madoiro.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

private val MorningPaper = Color(0xFFF6F2E8)
private val CardSurface = Color(0xFFFFFDF8)
private val PrimaryInk = Color(0xFF182420)
private val SecondaryInk = Color(0xFF22302A)
private val MorningAccent = Color(0xFF9A5A28)
private val SoftOutline = Color(0xFFD5CCB8)
private val SubtleChipSurface = Color(0xFFECE6D8)

@Composable
fun DefaultLauncherGuideScreen(
    probeResult: QueriesProbeResult,
    isDebug: Boolean,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSafeMode: () -> Unit = {},
    onTriggerTestCrash: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MorningPaper,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            val isLandscape = maxWidth > maxHeight
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ScreenHeader()
                        DefaultHomeStatusCard(
                            probeResult = probeResult,
                            onRequestDefaultHome = onRequestDefaultHome,
                            onOpenHomeSettings = onOpenHomeSettings,
                        )
                        if (isDebug) {
                            DebugSafeModeCard(
                                onOpenSafeMode = onOpenSafeMode,
                                onTriggerTestCrash = onTriggerTestCrash,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        QueriesProbeCard(
                            probeResult = probeResult,
                            onRefreshProbe = onRefreshProbe,
                            onLaunchSampleApp = onLaunchSampleApp,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ScreenHeader()
                    DefaultHomeStatusCard(
                        probeResult = probeResult,
                        onRequestDefaultHome = onRequestDefaultHome,
                        onOpenHomeSettings = onOpenHomeSettings,
                    )
                    QueriesProbeCard(
                        probeResult = probeResult,
                        onRefreshProbe = onRefreshProbe,
                        onLaunchSampleApp = onLaunchSampleApp,
                    )
                    if (isDebug) {
                        DebugSafeModeCard(
                            onOpenSafeMode = onOpenSafeMode,
                            onTriggerTestCrash = onTriggerTestCrash,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Madoiro（窓色）",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
            color = PrimaryInk,
        )
        Text(
            text = "Phase 1 Step 0 — ホーム設定と可視性・復旧基盤の確認",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryInk,
        )
    }
}

@Composable
private fun DefaultHomeStatusCard(
    probeResult: QueriesProbeResult,
    onRequestDefaultHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
) {
    val homeStatus = probeResult.homeRoleStatus
    val resolvedPackageText = homeStatus.currentDefaultPackage ?: "未設定（システム選択）"

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SoftOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "標準ホームアプリの状態",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = PrimaryInk,
            )
            Text(
                text = if (homeStatus.isDefaultHome) {
                    "現在のホーム: Madoiro（有効）"
                } else {
                    "現在のホーム: $resolvedPackageText"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryInk,
            )
            Text(
                text = "元のホームアプリは端末に残るため、Android の「ホームアプリ」設定からいつでも元に戻せます。",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryInk,
            )

            if (homeStatus.isDefaultHome) {
                OutlinedButton(
                    onClick = onOpenHomeSettings,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MorningAccent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MorningAccent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "標準ホームアプリへ戻す（設定を開く）",
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else {
                Button(
                    onClick = onRequestDefaultHome,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MorningAccent,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Madoiro をホームに設定する",
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun QueriesProbeCard(
    probeResult: QueriesProbeResult,
    onRefreshProbe: () -> Unit,
    onLaunchSampleApp: (LaunchableAppSample) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SoftOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Step 0 <queries> 実測診断",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = PrimaryInk,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubtleChipSurface, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MetricLine("API レベル", "API ${probeResult.apiLevel}")
                MetricLine("QUERY_ALL_PACKAGES", "なし（<queries> のみ）")
                MetricLine(
                    "外部ランチャー対象",
                    "${probeResult.externalLauncherActivities} 件（総計 ${probeResult.totalLauncherActivities} 件）",
                )
                MetricLine(
                    "自身を外部一覧から除外",
                    if (probeResult.selfExcludedFromExternal) "はい（除外済み）" else "いいえ",
                )
                MetricLine(
                    "getLaunchIntentForPackage 解決数",
                    "${probeResult.launchIntentResolvedCount} 件",
                )
                MetricLine(
                    "ACTION_DELETE 解決可否",
                    if (probeResult.deleteIntentResolvable) "解決可能" else "解決不可",
                )
            }

            OutlinedButton(
                onClick = onRefreshProbe,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SoftOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(text = "再計測")
            }

            Text(
                text = "起動確認サンプル（最大 5 件・タップで起動）",
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryInk,
            )

            if (probeResult.sampleApps.isEmpty()) {
                Text(
                    text = "検出された外部アプリはありません。",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryInk,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    probeResult.sampleApps.forEach { sample ->
                        OutlinedButton(
                            onClick = { onLaunchSampleApp(sample) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SoftOutline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MorningPaper,
                                contentColor = PrimaryInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = sample.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryInk,
                                )
                                Text(
                                    text = sample.appKey.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = SecondaryInk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricLine(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryInk,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = PrimaryInk,
        )
    }
}

@Composable
private fun DebugSafeModeCard(
    onOpenSafeMode: () -> Unit,
    onTriggerTestCrash: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SoftOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "デバッグ用 セーフモード検証",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = PrimaryInk,
            )
            OutlinedButton(
                onClick = onOpenSafeMode,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SoftOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(text = "セーフモード画面を開く")
            }
            OutlinedButton(
                onClick = onTriggerTestCrash,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MorningAccent),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MorningAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(text = "テスト用クラッシュを発生させる")
            }
        }
    }
}

/**
 * Design 3 first-launch overlay guiding the user to set Madoiro as the default home app.
 */
@Composable
fun FirstLaunchHomeGuideOverlay(
    palette: ResolvedScenePalette,
    onRequestDefaultHome: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardColor = Color(palette.cardSurfaceArgb).copy(alpha = maxOf(palette.cardAlpha, 0.92f))
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val scrimInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(palette.scrimArgb).copy(alpha = 0.56f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = {},
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isLandscape = maxWidth > maxHeight
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
            color = cardColor,
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.24f)),
            modifier = Modifier
                .widthIn(max = if (isLandscape) 600.dp else 480.dp)
                .fillMaxWidth()
                .testTag("first_launch_home_guide"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Madoiro（窓色）を標準ホームに設定",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                Text(
                    text = "ホームボタンやホームジェスチャーですぐに開けるようになります。時間帯に寄り添う窓とよく使うアプリをすぐに使えます。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = bodyInk,
                )
                Text(
                    text = "元のホームアプリは消えず、設定からいつでも戻せます",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onSkip,
                            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("guide_skip_default_home"),
                        ) {
                            Text(
                                text = "今はスキップして使う",
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Button(
                            onClick = onRequestDefaultHome,
                            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("guide_set_default_home"),
                        ) {
                            Text(
                                text = "Madoiro を標準ホームに設定する",
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onRequestDefaultHome,
                        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("guide_set_default_home"),
                    ) {
                        Text(
                            text = "Madoiro を標準ホームに設定する",
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    OutlinedButton(
                        onClick = onSkip,
                        shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("guide_skip_default_home"),
                    ) {
                        Text(
                            text = "今はスキップして使う",
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
