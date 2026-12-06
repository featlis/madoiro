package jp.featlis.madoiro.ui.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.LaunchableAppSample
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DefaultLauncherGuideScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProbe(isDefaultHome: Boolean): QueriesProbeResult {
        return QueriesProbeResult(
            apiLevel = 34,
            selfPackageName = "jp.featlis.madoiro.debug",
            totalLauncherActivities = 42,
            externalLauncherActivities = 41,
            selfExcludedFromExternal = true,
            launchIntentResolvedCount = 41,
            deleteIntentResolvable = true,
            homeRoleStatus = HomeRoleStatus(
                isDefaultHome = isDefaultHome,
                currentDefaultPackage = if (isDefaultHome) {
                    "jp.featlis.madoiro.debug"
                } else {
                    "com.google.android.apps.nexuslauncher"
                },
                currentDefaultActivity = "LauncherActivity",
            ),
            sampleApps = listOf(
                LaunchableAppSample(
                    appKey = AppKey("com.example.mail", "com.example.mail.Main", 0L),
                    label = "Mail",
                ),
            ),
        )
    }

    @Test
    fun `non default home shows set default button and invokes callback`() {
        var requestClicked = false

        composeRule.setContent {
            DefaultLauncherGuideScreen(
                probeResult = sampleProbe(isDefaultHome = false),
                isDebug = false,
                onRequestDefaultHome = { requestClicked = true },
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = {},
            )
        }

        composeRule.onNodeWithText("Madoiro をホームに設定する")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue(requestClicked)
    }

    @Test
    fun `default home shows rollback button and invokes home settings callback`() {
        var openSettingsClicked = false

        composeRule.setContent {
            DefaultLauncherGuideScreen(
                probeResult = sampleProbe(isDefaultHome = true),
                isDebug = false,
                onRequestDefaultHome = {},
                onOpenHomeSettings = { openSettingsClicked = true },
                onRefreshProbe = {},
                onLaunchSampleApp = {},
            )
        }

        composeRule.onNodeWithText("標準ホームアプリへ戻す（設定を開く）")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue(openSettingsClicked)
    }

    @Test
    fun `queries probe summary and refresh callback work`() {
        var refreshCount = 0
        var launchedSample: LaunchableAppSample? = null

        composeRule.setContent {
            DefaultLauncherGuideScreen(
                probeResult = sampleProbe(isDefaultHome = false),
                isDebug = false,
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = { refreshCount++ },
                onLaunchSampleApp = { launchedSample = it },
            )
        }

        composeRule.onNodeWithText("API 34").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("なし（<queries> のみ）").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("41 件（総計 42 件）").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("再計測")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, refreshCount)

        composeRule.onNodeWithText("Mail")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("com.example.mail", launchedSample?.appKey?.packageName)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape configuration renders both default home and queries probe cards`() {
        composeRule.setContent {
            DefaultLauncherGuideScreen(
                probeResult = sampleProbe(isDefaultHome = false),
                isDebug = true,
                onRequestDefaultHome = {},
                onOpenHomeSettings = {},
                onRefreshProbe = {},
                onLaunchSampleApp = {},
            )
        }

        composeRule.onNodeWithText("Madoiro をホームに設定する").assertIsDisplayed()
        composeRule.onNodeWithText("Step 0 <queries> 実測診断").assertIsDisplayed()
        composeRule.onNodeWithText("デバッグ用 セーフモード検証")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
