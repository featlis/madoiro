package jp.featlis.madoiro

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import jp.featlis.madoiro.ui.settings.SettingsSubScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityBackTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `back handler disables when non-default home has no overlay and enables for default home or overlays`() {
        var isDefaultHome by mutableStateOf(false)
        var showDefaultHomeGuide by mutableStateOf(false)
        var showHideAppGuideDialog by mutableStateOf(false)
        var hasActionSheet by mutableStateOf(false)
        var isFavoritesPickerOpen by mutableStateOf(false)
        var isNextStepDetailOpen by mutableStateOf(false)
        var isSearchOpen by mutableStateOf(false)
        var isDrawerOpen by mutableStateOf(false)
        var isSettingsOpen by mutableStateOf(false)
        var settingsSubScreen by mutableStateOf(SettingsSubScreen.ROOT)
        var isReorderMode by mutableStateOf(false)
        var dispatcher: OnBackPressedDispatcher? = null
        val closedOrder = mutableListOf<String>()

        composeRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            val hasOverlay = showDefaultHomeGuide ||
                showHideAppGuideDialog ||
                hasActionSheet ||
                isFavoritesPickerOpen ||
                isNextStepDetailOpen ||
                isSearchOpen ||
                isDrawerOpen ||
                isSettingsOpen ||
                isReorderMode
            HomeBackHandler(
                isDefaultHome = isDefaultHome,
                hasOverlay = hasOverlay,
                showDefaultHomeGuide = showDefaultHomeGuide,
                showHideAppGuideDialog = showHideAppGuideDialog,
                hasActionSheet = hasActionSheet,
                isFavoritesPickerOpen = isFavoritesPickerOpen,
                isNextStepDetailOpen = isNextStepDetailOpen,
                isSearchOpen = isSearchOpen,
                isDrawerOpen = isDrawerOpen,
                isSettingsOpen = isSettingsOpen,
                settingsSubScreen = settingsSubScreen,
                isReorderMode = isReorderMode,
                onDismissHideAppGuideDialog = {
                    closedOrder += "hide_guide"
                    showHideAppGuideDialog = false
                },
                onDismissActionSheet = {
                    closedOrder += "action"
                    hasActionSheet = false
                },
                onCloseFavoritesPicker = {
                    closedOrder += "picker"
                    isFavoritesPickerOpen = false
                },
                onCloseNextStepDetail = {
                    closedOrder += "detail"
                    isNextStepDetailOpen = false
                },
                onCloseSearch = {
                    closedOrder += "search"
                    isSearchOpen = false
                },
                onCloseDrawer = {
                    closedOrder += "drawer"
                    isDrawerOpen = false
                },
                onNavigateSettingsRoot = {
                    closedOrder += "settings_sub"
                    settingsSubScreen = SettingsSubScreen.ROOT
                },
                onCloseSettings = {
                    closedOrder += "settings"
                    isSettingsOpen = false
                },
                onExitReorderMode = {
                    closedOrder += "reorder"
                    isReorderMode = false
                },
                onSkipDefaultHomeGuide = {
                    closedOrder += "home_guide"
                    showDefaultHomeGuide = false
                },
            )
        }

        val backDispatcher = dispatcher!!

        // Non-default home with no overlay or guide: Back passes through to system
        assertFalse(backDispatcher.hasEnabledCallbacks())

        // Default home with no overlay: Back is absorbed
        composeRule.runOnIdle { isDefaultHome = true }
        composeRule.waitForIdle()
        assertTrue(backDispatcher.hasEnabledCallbacks())
        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        assertTrue(closedOrder.isEmpty())

        // Non-default home with default home guide: Back skips guide then disables
        composeRule.runOnIdle {
            isDefaultHome = false
            showDefaultHomeGuide = true
        }
        composeRule.waitForIdle()
        assertTrue(backDispatcher.hasEnabledCallbacks())
        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(listOf("home_guide"), closedOrder)
        assertFalse(showDefaultHomeGuide)
        assertFalse(backDispatcher.hasEnabledCallbacks())

        // Verify strict overlay unwind priority
        closedOrder.clear()
        composeRule.runOnIdle {
            showHideAppGuideDialog = true
            hasActionSheet = true
            isFavoritesPickerOpen = true
            isNextStepDetailOpen = true
            isSearchOpen = true
            isDrawerOpen = true
            isSettingsOpen = true
            settingsSubScreen = SettingsSubScreen.FAVORITES_MANAGER
            isReorderMode = true
            showDefaultHomeGuide = true
        }
        composeRule.waitForIdle()
        repeat(10) {
            composeRule.runOnIdle { backDispatcher.onBackPressed() }
            composeRule.waitForIdle()
        }
        assertEquals(
            listOf(
                "hide_guide",
                "action",
                "picker",
                "detail",
                "search",
                "drawer",
                "settings_sub",
                "settings",
                "reorder",
                "home_guide",
            ),
            closedOrder,
        )
        assertFalse(backDispatcher.hasEnabledCallbacks())
    }
}
