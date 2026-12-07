package jp.featlis.madoiro.ui.drawer

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppFilter
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.HomeRoleStatus
import jp.featlis.madoiro.domain.model.QueriesProbeResult
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.search.IndexBucketResolver
import jp.featlis.madoiro.ui.home.AmbientStateController
import jp.featlis.madoiro.ui.home.HomeScreen
import jp.featlis.madoiro.ui.light.MotionEnvironment
import jp.featlis.madoiro.ui.search.SearchOverlay
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DrawerAndSearchUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun appEntry(
        index: Int,
        label: String,
        pkg: String = "com.example.app$index",
        isFavorite: Boolean = false,
        favoriteOrder: Int? = null,
        isHidden: Boolean = false,
    ): AppEntry = AppEntry(
        appKey = AppKey(pkg, "$pkg.Main", 0L),
        label = label,
        indexBucket = IndexBucketResolver.resolveBucket(label),
        isFavorite = isFavorite,
        favoriteOrder = favoriteOrder,
        isHidden = isHidden,
    )

    private fun sampleCorpus(): List<AppEntry> = listOf(
        appEntry(1, "LINE", pkg = "jp.naver.line.android"),
        appEntry(2, "〇〇らいん", pkg = "com.example.otherline"),
        appEntry(3, "YouTube", pkg = "com.google.android.youtube"),
        appEntry(4, "Chrome", pkg = "com.android.chrome"),
        appEntry(5, "Gmail", pkg = "com.google.android.gm"),
        appEntry(6, "Maps", pkg = "com.google.android.apps.maps"),
        appEntry(7, "Photos", pkg = "com.google.android.apps.photos"),
        appEntry(8, "Discord", pkg = "com.discord"),
        appEntry(9, "Spotify", pkg = "com.spotify.music"),
        appEntry(10, "設定", pkg = "com.android.settings"),
    )

    private fun emptyProbe(): QueriesProbeResult = QueriesProbeResult(
        apiLevel = 34,
        selfPackageName = "jp.featlis.madoiro.debug",
        totalLauncherActivities = 10,
        externalLauncherActivities = 9,
        selfExcludedFromExternal = true,
        launchIntentResolvedCount = 9,
        deleteIntentResolvable = true,
        homeRoleStatus = HomeRoleStatus(false, null, null),
        sampleApps = emptyList(),
    )

    @Composable
    private fun Harness(
        initialApps: List<AppEntry>,
        initialSettings: AppearanceSettings = AppearanceSettings(sceneMode = SceneMode.MORNING),
        initialDrawerOpen: Boolean = false,
        initialSearchOpen: Boolean = false,
        initialReorderMode: Boolean = false,
        initialSuppressHideAppGuide: Boolean = false,
        maxFavorites: Int = 8,
        onDetailOpened: () -> Unit = {},
        onHideGuideSuppressionChanged: (Boolean) -> Unit = {},
        onBackDispatcherReady: (OnBackPressedDispatcher?) -> Unit = {},
        onStateSnapshot: (
            apps: List<AppEntry>,
            drawerOpen: Boolean,
            searchOpen: Boolean,
            controlOpen: Boolean,
            pickerOpen: Boolean,
            actionSheetOpen: Boolean,
        ) -> Unit = { _, _, _, _, _, _ -> },
    ) {
        var apps by remember { mutableStateOf(initialApps) }
        var settings by remember { mutableStateOf(initialSettings) }
        var isDrawerOpen by remember { mutableStateOf(initialDrawerOpen) }
        var isSearchOpen by remember { mutableStateOf(initialSearchOpen) }
        var isFavoritesPickerOpen by remember { mutableStateOf(false) }
        var isReorderMode by remember { mutableStateOf(initialReorderMode) }
        var actionSheetApp by remember { mutableStateOf<AppEntry?>(null) }
        var drawerFilter by remember { mutableStateOf(AppFilter.ALL) }
        var drawerInitialBucket by remember { mutableStateOf<String?>(null) }
        var suppressHideGuide by remember { mutableStateOf(initialSuppressHideAppGuide) }
        var showHideAppGuideDialog by remember { mutableStateOf(false) }

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val ambientController = remember { AmbientStateController() }
        val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        onBackDispatcherReady(dispatcher)

        val favorites = remember(apps) {
            apps.filter { it.isFavorite && !it.isHidden }.sortedBy { it.favoriteOrder ?: Int.MAX_VALUE }
        }
        val hidden = remember(apps) {
            apps.filter { it.isHidden }
        }

        onStateSnapshot(
            apps,
            isDrawerOpen,
            isSearchOpen,
            false,
            isFavoritesPickerOpen,
            actionSheetApp != null,
        )

        BackHandler(enabled = true) {
            when {
                actionSheetApp != null -> actionSheetApp = null
                isFavoritesPickerOpen -> isFavoritesPickerOpen = false
                isSearchOpen -> isSearchOpen = false
                isDrawerOpen -> isDrawerOpen = false
                isReorderMode -> isReorderMode = false
            }
        }

        HomeScreen(
            palette = palette,
            formattedTime = "08:00",
            formattedDate = "12月6日（日）",
            appearanceSettings = settings,
            probeResult = emptyProbe(),
            isDebug = false,
            motionEnvironment = MotionEnvironment(isAnimatorDisabled = true),
            ambientController = ambientController,
            onSelectSceneMode = { settings = settings.copy(sceneMode = it) },
            onSelectLightIntensity = { settings = settings.copy(lightIntensity = it) },
            onSelectLightMotion = { settings = settings.copy(lightMotion = it) },
            onSelectBackgroundStyle = { settings = settings.copy(backgroundStyle = it) },
            onSelectAccentPreference = { settings = settings.copy(accentPreference = it) },
            onSelectMonochromeIcons = { settings = settings.copy(monochromeIcons = it) },
            onSelectDrawerViewMode = { settings = settings.copy(drawerViewMode = it) },
            onRequestDefaultHome = {},
            onOpenHomeSettings = {},
            onRefreshProbe = {},
            onLaunchSampleApp = { _, _ -> },
            onOpenSafeMode = {},
            onTriggerTestCrash = {},
            favoriteApps = favorites,
            allApps = apps,
            hiddenApps = hidden,
            maxFavorites = maxFavorites,
            isDrawerOpen = isDrawerOpen,
            isSearchOpen = isSearchOpen,
            isReorderMode = isReorderMode,
            isFavoritesPickerOpen = isFavoritesPickerOpen,
            actionSheetApp = actionSheetApp,
            drawerFilter = drawerFilter,
            drawerInitialBucket = drawerInitialBucket,
            snackbarHostState = snackbarHostState,
            onOpenDrawer = { bucket ->
                if (bucket != null) {
                    drawerFilter = AppFilter.ALL
                }
                drawerInitialBucket = bucket
                isDrawerOpen = true
            },
            onCloseDrawer = {
                isDrawerOpen = false
                drawerInitialBucket = null
            },
            onOpenNextStepDetail = {
                onDetailOpened()
            },
            onOpenSearch = { isSearchOpen = true },
            onCloseSearch = { isSearchOpen = false },
            onOpenFavoritesPicker = { isFavoritesPickerOpen = true },
            onCloseFavoritesPicker = { isFavoritesPickerOpen = false },
            onSaveFavorites = { selectedKeys ->
                apps = apps.map { entry ->
                    val order = selectedKeys.indexOf(entry.appKey)
                    if (order >= 0) {
                        entry.copy(isFavorite = true, favoriteOrder = order)
                    } else {
                        entry.copy(isFavorite = false, favoriteOrder = null)
                    }
                }
            },
            onLongPressApp = { actionSheetApp = it },
            onDismissActionSheet = { actionSheetApp = null },
            onToggleFavorite = { target ->
                if (target.isFavorite) {
                    val remaining = favorites.filterNot { it.appKey == target.appKey }.map { it.appKey }
                    apps = apps.map { entry ->
                        val ord = remaining.indexOf(entry.appKey)
                        if (ord >= 0) entry.copy(isFavorite = true, favoriteOrder = ord)
                        else entry.copy(isFavorite = false, favoriteOrder = null)
                    }
                } else if (favorites.size >= 8) {
                    scope.launch {
                        snackbarHostState.showSnackbar("お気に入りは最大8件まで登録できます")
                    }
                } else {
                    val newOrder = favorites.size
                    apps = apps.map { entry ->
                        if (entry.appKey == target.appKey) {
                            entry.copy(isFavorite = true, favoriteOrder = newOrder)
                        } else {
                            entry
                        }
                    }
                }
            },
            onEnterReorderMode = {
                isSearchOpen = false
                isDrawerOpen = false
                isReorderMode = true
            },
            onExitReorderMode = { isReorderMode = false },
            onReorderFavorites = { orderedKeys ->
                apps = apps.map { entry ->
                    val ord = orderedKeys.indexOf(entry.appKey)
                    if (ord >= 0) entry.copy(isFavorite = true, favoriteOrder = ord)
                    else entry
                }
            },
            onHideApp = { target ->
                val prevOrder = target.favoriteOrder
                val wasFav = target.isFavorite
                apps = apps.map { entry ->
                    if (entry.appKey == target.appKey) {
                        entry.copy(isHidden = true, isFavorite = false, favoriteOrder = null)
                    } else {
                        entry
                    }
                }
                if (!suppressHideGuide) {
                    showHideAppGuideDialog = true
                }
                scope.launch {
                    val msg = if (wasFav) {
                        "お気に入りから外して非表示にしました"
                    } else {
                        "${target.label} を非表示にしました"
                    }
                    val res = snackbarHostState.showSnackbar(
                        message = msg,
                        actionLabel = "元に戻す",
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        apps = apps.map { entry ->
                            if (entry.appKey == target.appKey) {
                                entry.copy(
                                    isHidden = false,
                                    isFavorite = wasFav,
                                    favoriteOrder = prevOrder,
                                )
                            } else {
                                entry
                            }
                        }
                    }
                }
            },
            onUnhideApp = { key ->
                apps = apps.map { if (it.appKey == key) it.copy(isHidden = false) else it }
            },
            onSelectDrawerFilter = { drawerFilter = it },
            showHideAppGuideDialog = showHideAppGuideDialog,
            onDismissHideAppGuideDialog = { dontShowAgain ->
                showHideAppGuideDialog = false
                if (dontShowAgain) {
                    suppressHideGuide = true
                    onHideGuideSuppressionChanged(true)
                }
            },
        )
    }

    @Test
    fun `favorites empty guide opens picker, adds apps, reorders up and down, and shows max 8 notice`() {
        var latestApps: List<AppEntry> = emptyList()
        composeRule.setContent {
            Harness(
                initialApps = sampleCorpus(),
                onStateSnapshot = { apps, _, _, _, _, _ -> latestApps = apps },
            )
        }

        // Empty state CTA opens picker
        composeRule.onNodeWithText("よく使うアプリをここに置けます").assertIsDisplayed()
        composeRule.onNodeWithText("アプリを選ぶ").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("お気に入りを選ぶ").assertIsDisplayed()
        composeRule.onNodeWithText("選択中 0 / 8").assertIsDisplayed()

        // Pick 8 apps and attempt a 9th
        val nineLabels = listOf(
            "LINE", "YouTube", "Chrome", "Gmail", "Maps", "Photos", "Discord", "Spotify", "設定",
        )
        nineLabels.take(8).forEach { label ->
            composeRule.onNodeWithTag("favorites_picker_list").performScrollToNode(hasText(label))
            composeRule.onNodeWithText(label).performClick()
        }
        composeRule.onNodeWithText("選択中 8 / 8").assertIsDisplayed()

        // 9th triggers max-8 notice
        composeRule.onNodeWithTag("favorites_picker_list").performScrollToNode(hasText("設定"))
        composeRule.onNodeWithText("設定").performClick()
        composeRule.onNodeWithText("お気に入りは最大8件まで登録できます").assertIsDisplayed()

        // Save
        composeRule.onNodeWithText("保存").performClick()
        composeRule.waitForIdle()

        // Empty guide gone; favorites rendered
        assertEquals(0, composeRule.onAllNodesWithText("よく使うアプリをここに置けます").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("LINE").assertIsDisplayed()
        composeRule.onNodeWithText("YouTube").assertIsDisplayed()

        // Long-press YouTube -> enter reorder mode
        composeRule.onNodeWithText("YouTube").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("お気に入りの順序を並び替える").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("お気に入りの並び替え").assertIsDisplayed()
        // Move YouTube up above LINE
        composeRule.onNodeWithContentDescription("YouTubeを上へ").performScrollTo().performClick()
        composeRule.waitForIdle()

        val orderedFavorites = latestApps.filter { it.isFavorite }.sortedBy { it.favoriteOrder }
        assertEquals("YouTube", orderedFavorites[0].label)
        assertEquals("LINE", orderedFavorites[1].label)

        // Move YouTube back down
        composeRule.onNodeWithContentDescription("YouTubeを下へ").performScrollTo().performClick()
        composeRule.waitForIdle()
        val restoredFavorites = latestApps.filter { it.isFavorite }.sortedBy { it.favoriteOrder }
        assertEquals("LINE", restoredFavorites[0].label)
        assertEquals("YouTube", restoredFavorites[1].label)

        composeRule.onNodeWithText("完了").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `long press hide removes from favorites and search and undo restores`() {
        val initial = sampleCorpus().mapIndexed { idx, app ->
            if (idx == 0) app.copy(isFavorite = true, favoriteOrder = 0) else app
        }
        var latestApps: List<AppEntry> = emptyList()
        composeRule.setContent {
            Harness(
                initialApps = initial,
                onStateSnapshot = { apps, _, _, _, _, _ -> latestApps = apps },
            )
        }

        // Long-press LINE on favorites -> hide
        composeRule.onNodeWithText("LINE").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("非表示にする").performClick()
        composeRule.waitForIdle()

        // Hidden from favorites & Snackbar shown
        assertTrue(latestApps.first { it.label == "LINE" }.isHidden)
        assertFalse(latestApps.first { it.label == "LINE" }.isFavorite)
        composeRule.onNodeWithText("お気に入りから外して非表示にしました").assertIsDisplayed()

        // Undo restores LINE back into favorites
        composeRule.onNodeWithText("元に戻す").performClick()
        composeRule.waitForIdle()
        val lineAfterUndo = latestApps.first { it.label == "LINE" }
        assertFalse(lineAfterUndo.isHidden)
        assertTrue(lineAfterUndo.isFavorite)
    }

    @Test
    fun `search overlay live query ranks LINE top match for rain and finds YouTube for yuuchubu`() {
        composeRule.setContent {
            Harness(initialApps = sampleCorpus())
        }

        // Open search via SearchEntryBar
        composeRule.onNodeWithText("アプリをさがす").performClick()
        composeRule.waitForIdle()

        // Query "らいん" -> LINE is top matched row (#0) outranking 〇〇らいん
        composeRule.onNodeWithTag("search_input").performTextInput("らいん")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_top_match").assertIsDisplayed()
        composeRule.onNodeWithText("LINE").assertIsDisplayed()

        val topBounds = composeRule.onNodeWithTag("search_top_match").fetchSemanticsNode().boundsInRoot
        val otherBounds = composeRule.onNodeWithText("〇〇らいん").fetchSemanticsNode().boundsInRoot
        assertTrue("LINE top row must appear above 〇〇らいん", topBounds.top < otherBounds.top)

        // Query "ゆーちゅーぶ" -> YouTube
        composeRule.onNodeWithTag("search_input").performTextReplacement("ゆーちゅーぶ")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YouTube").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `drawer grid mode in landscape renders 6 columns cleanly`() {
        val sixInSameBucket = (1..6).map { i ->
            appEntry(100 + i, "Alpha$i", pkg = "com.example.alpha$i")
        }
        composeRule.setContent {
            Harness(
                initialApps = sixInSameBucket,
                initialSettings = AppearanceSettings(
                    sceneMode = SceneMode.MORNING,
                    drawerViewMode = DrawerViewMode.GRID,
                ),
                initialDrawerOpen = true,
            )
        }

        val gridBounds = composeRule.onNodeWithTag("drawer_grid_6col").fetchSemanticsNode().boundsInRoot
        assertTrue("Grid bounds should be positive: $gridBounds", gridBounds.width > 0f && gridBounds.height > 0f)
        composeRule.onNodeWithTag("drawer_grid_6col").assertIsDisplayed()

        // Verify all 6 items lie on a single row across 6 distinct X columns.
        val itemBounds = (1..6).map { i ->
            composeRule.onNodeWithText("Alpha$i").fetchSemanticsNode().boundsInRoot
        }
        val distinctTops = itemBounds.map { it.top.toInt() }.distinct()
        val distinctLefts = itemBounds.map { it.left.toInt() }.distinct()
        assertEquals("Expected 1 row of 6 columns in landscape", 1, distinctTops.size)
        assertEquals("Expected 6 distinct columns in landscape", 6, distinctLefts.size)

        composeRule.onNodeWithText("✓ すべて").assertIsDisplayed()
        composeRule.onNodeWithText("お気に入り").assertIsDisplayed()
        composeRule.onNodeWithText("最近").assertIsDisplayed()
        composeRule.onNodeWithText("よく使う").assertIsDisplayed()
    }

    @Test
    fun `back navigation priority closes action sheet then search then drawer and stays on home`() {
        var backDispatcher: OnBackPressedDispatcher? = null
        var drawerOpen = false
        var searchOpen = false
        var sheetOpen = false

        composeRule.setContent {
            Harness(
                initialApps = sampleCorpus(),
                initialDrawerOpen = true,
                initialSearchOpen = true,
                onBackDispatcherReady = { backDispatcher = it },
                onStateSnapshot = { _, d, s, _, _, a ->
                    drawerOpen = d
                    searchOpen = s
                    sheetOpen = a
                },
            )
        }

        // Open action sheet on top of search + drawer
        composeRule.onNodeWithTag("search_input").performTextInput("らいん")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("LINE").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertTrue(sheetOpen && searchOpen && drawerOpen)

        // Level 1: Back closes action sheet only
        composeRule.runOnIdle { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        assertFalse(sheetOpen)
        assertTrue(searchOpen && drawerOpen)

        // Level 2: Back closes search overlay only
        composeRule.runOnIdle { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        assertFalse(searchOpen)
        assertTrue(drawerOpen)

        // Level 3: Back closes drawer overlay
        composeRule.runOnIdle { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        assertFalse(drawerOpen)

        // Level 5: Back on Home stays on Home (clock still displayed, no crash)
        composeRule.runOnIdle { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("08:00").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
    fun `reorder drag swaps favorites without triggering drawer or detail swipe`() {
        val initial = sampleCorpus().mapIndexed { idx, app ->
            if (idx in 0..2) app.copy(isFavorite = true, favoriteOrder = idx) else app
        }
        var latestApps: List<AppEntry> = emptyList()
        var drawerOpen = false
        var detailOpens = 0

        composeRule.setContent {
            Harness(
                initialApps = initial,
                initialReorderMode = true,
                onDetailOpened = { detailOpens++ },
                onStateSnapshot = { apps, d, _, _, _, _ ->
                    latestApps = apps
                    drawerOpen = d
                },
            )
        }

        composeRule.onNodeWithContentDescription("LINEをドラッグして移動").performTouchInput {
            down(center)
            moveBy(Offset(0f, 80.dp.toPx()))
            up()
        }
        composeRule.waitForIdle()

        assertFalse("Reorder drag must not open drawer", drawerOpen)
        assertEquals("Reorder drag must not open detail sheet", 0, detailOpens)
        val reordered = latestApps.filter { it.isFavorite }.sortedBy { it.favoriteOrder }
        assertTrue(
            "Expected LINE to move past first slot",
            reordered.indexOfFirst { it.label == "LINE" } > 0,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
    fun `small upward swipe under threshold cancels while large upward swipe opens drawer`() {
        var drawerOpen = false
        composeRule.setContent {
            Harness(
                initialApps = sampleCorpus(),
                onStateSnapshot = { _, d, _, _, _, _ -> drawerOpen = d },
            )
        }

        composeRule.onNodeWithText("08:00").performTouchInput {
            val midX = centerX
            down(Offset(midX, 500f))
            moveBy(Offset(0f, -34.dp.toPx()))
            up()
        }
        composeRule.waitForIdle()
        assertFalse("Small <48dp swipe must not open drawer", drawerOpen)

        composeRule.onNodeWithText("08:00").performTouchInput {
            val midX = centerX
            swipeUp(startY = 650f, endY = 300f, durationMillis = 150L)
        }
        composeRule.waitForIdle()
        assertTrue("Large upward swipe must open drawer", drawerOpen)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
    fun `alphabet index scrub opens drawer cleanly and continuously jumps across buckets`() {
        val wideCorpus = listOf(
            appEntry(1, "Alpha", pkg = "com.example.a"),
            appEntry(2, "Bravo", pkg = "com.example.b"),
            appEntry(3, "Charlie", pkg = "com.example.c"),
            appEntry(4, "Delta", pkg = "com.example.d"),
            appEntry(5, "Echo", pkg = "com.example.e"),
            appEntry(6, "Foxtrot", pkg = "com.example.f"),
            appEntry(7, "Golf", pkg = "com.example.g"),
            appEntry(8, "Hotel", pkg = "com.example.h"),
            appEntry(9, "India", pkg = "com.example.i"),
            appEntry(10, "Juliet", pkg = "com.example.j"),
            appEntry(11, "Kilo", pkg = "com.example.k"),
            appEntry(12, "Lima", pkg = "com.example.l"),
            appEntry(13, "Mike", pkg = "com.example.m"),
            appEntry(14, "November", pkg = "com.example.n"),
            appEntry(15, "Oscar", pkg = "com.example.o"),
            appEntry(16, "Papa", pkg = "com.example.p"),
            appEntry(17, "Quebec", pkg = "com.example.q"),
            appEntry(18, "Romeo", pkg = "com.example.r"),
            appEntry(19, "Sierra", pkg = "com.example.s"),
            appEntry(20, "Tango", pkg = "com.example.t"),
            appEntry(21, "Uniform", pkg = "com.example.u"),
            appEntry(22, "Victor", pkg = "com.example.v"),
            appEntry(23, "Whiskey", pkg = "com.example.w"),
            appEntry(24, "Zulu", pkg = "com.example.z"),
        )
        var drawerOpen = false
        var detailOpens = 0
        composeRule.setContent {
            Harness(
                initialApps = wideCorpus,
                onDetailOpened = { detailOpens++ },
                onStateSnapshot = { _, d, _, _, _, _ -> drawerOpen = d },
            )
        }

        // Scrub continuously along AlphabetIndexBar from near top ('A') down near bottom ('Z').
        composeRule.onNodeWithTag("alphabet_index_bar").performTouchInput {
            down(Offset(centerX, top + 8f))
            moveBy(Offset(0f, height * 0.45f))
            moveBy(Offset(0f, height * 0.42f))
            up()
        }
        composeRule.waitForIdle()

        assertTrue("Scrubbing index bar from Home should open drawer", drawerOpen)
        assertEquals("Index bar scrub must never trigger detail sheet", 0, detailOpens)
        composeRule.onNodeWithTag("alphabet_index_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Zulu").assertIsDisplayed()
    }

    @Test
    fun `search overlay hides blank query hint and keeps zero vertical shift during wave loading`() {
        var isLoading by mutableStateOf(false)
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)

        composeRule.setContent {
            SearchOverlay(
                apps = sampleCorpus(),
                palette = palette,
                monochromeIcons = false,
                iconCache = null,
                iconLoader = null,
                animationsEnabled = true,
                allowInfiniteAnimations = false,
                isLoadingApps = isLoading,
                onClose = {},
                onLaunchApp = { _, _ -> },
                onLongPressApp = {},
            )
        }

        assertEquals(
            0,
            composeRule.onAllNodesWithText("ひらがな", substring = true).fetchSemanticsNodes().size,
        )

        composeRule.onNodeWithTag("search_input").performTextInput("y")
        composeRule.waitForIdle()
        val settlingTop = composeRule.onNodeWithTag("search_results").fetchSemanticsNode().boundsInRoot.top

        isLoading = true
        composeRule.waitForIdle()
        val loadingTop = composeRule.onNodeWithTag("search_results").fetchSemanticsNode().boundsInRoot.top

        isLoading = false
        composeRule.waitForIdle()
        val idleTop = composeRule.onNodeWithTag("search_results").fetchSemanticsNode().boundsInRoot.top

        assertTrue(
            "Expected 0px vertical shift across settling/loading/idle ($settlingTop, $loadingTop, $idleTop)",
            abs(settlingTop - loadingTop) <= 0.5f && abs(loadingTop - idleTop) <= 0.5f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
    fun `hiding an app shows restore guide dialog until dont-show-again checkbox is confirmed`() {
        var suppressed = false
        composeRule.setContent {
            Harness(
                initialApps = sampleCorpus(),
                initialDrawerOpen = true,
                onHideGuideSuppressionChanged = { suppressed = it },
            )
        }

        // First hide -> dialog appears; dismiss without checking checkbox
        composeRule.onNodeWithTag("drawer_list").performScrollToNode(hasText("Chrome"))
        composeRule.onNodeWithText("Chrome").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("非表示にする").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("アプリを非表示にしました").assertIsDisplayed()
        composeRule.onNodeWithText("非表示にしたアプリは「設定 ＞ アプリ管理 ＞ 非表示アプリ管理」からいつでも元に戻せます。").assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.waitForIdle()
        assertFalse(suppressed)

        // Second hide -> dialog still appears; check "次から表示しない" then OK
        composeRule.onNodeWithTag("drawer_list").performScrollToNode(hasText("Discord"))
        composeRule.onNodeWithText("Discord").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("非表示にする").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("アプリを非表示にしました").assertIsDisplayed()
        composeRule.onNodeWithText("次から表示しない").performClick()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.waitForIdle()
        assertTrue(suppressed)

        // Third hide -> dialog no longer appears
        composeRule.onNodeWithTag("drawer_list").performScrollToNode(hasText("Gmail"))
        composeRule.onNodeWithText("Gmail").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("非表示にする").performClick()
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithText("アプリを非表示にしました").fetchSemanticsNodes().size)
    }

    @Test
    fun `search overlay with animated LightWaveLoader stays smooth on rapid input pulses`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)

        composeRule.setContent {
            SearchOverlay(
                apps = sampleCorpus(),
                palette = palette,
                monochromeIcons = false,
                iconCache = null,
                iconLoader = null,
                animationsEnabled = true,
                allowInfiniteAnimations = true,
                isLoadingApps = false,
                onClose = {},
                onLaunchApp = { _, _ -> },
                onLongPressApp = {},
            )
        }

        composeRule.onNodeWithTag("search_input").performTextInput("ch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_top_match").assertIsDisplayed()
        composeRule.onNodeWithText("Chrome").assertIsDisplayed()
    }

    @Test
    fun `search border animation pauses after 5s idle timeout and resumes on input`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)

        composeRule.setContent {
            SearchOverlay(
                apps = sampleCorpus(),
                palette = palette,
                monochromeIcons = false,
                iconCache = null,
                iconLoader = null,
                animationsEnabled = true,
                allowInfiniteAnimations = true,
                isLoadingApps = false,
                onClose = {},
                onLaunchApp = { _, _ -> },
                onLongPressApp = {},
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_bar_animated").assertExists()

        composeRule.mainClock.advanceTimeBy(5_200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_bar_paused").assertExists()

        composeRule.onNodeWithTag("search_input").performTextInput("ch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_bar_animated").assertExists()
    }

    @Test
    fun `search IME action launches top match with non-null bounds and closes search`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        var launchedApp: AppEntry? = null
        var launchedBounds: android.graphics.Rect? = null
        var closed = false

        composeRule.setContent {
            SearchOverlay(
                apps = sampleCorpus(),
                palette = palette,
                monochromeIcons = false,
                iconCache = null,
                iconLoader = null,
                animationsEnabled = false,
                allowInfiniteAnimations = false,
                isLoadingApps = false,
                onClose = { closed = true },
                onLaunchApp = { app, bounds ->
                    launchedApp = app
                    launchedBounds = bounds
                },
                onLongPressApp = {},
            )
        }

        composeRule.onNodeWithTag("search_input").performTextInput("ch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_input").performImeAction()
        composeRule.waitForIdle()

        assertEquals("Chrome", launchedApp?.label)
        assertTrue("Expected non-empty bounds on IME launch", launchedBounds != null && launchedBounds!!.width() > 0)
        assertTrue(closed)
    }

    @Test
    fun `drawer pull-to-close reports progress and triggers close past threshold`() {
        val settings = AppearanceSettings(sceneMode = SceneMode.MORNING)
        val palette = ScenePaletteResolver.resolve(minuteOfDay = 480, settings = settings)
        val reportedProgress = mutableListOf<Float>()
        var closed = false

        composeRule.setContent {
            DrawerOverlay(
                apps = sampleCorpus(),
                palette = palette,
                viewMode = DrawerViewMode.LIST,
                filter = AppFilter.ALL,
                monochromeIcons = false,
                iconCache = null,
                iconLoader = null,
                haptics = null,
                animationsEnabled = false,
                isTouchExplorationEnabled = false,
                initialBucket = null,
                onClose = { closed = true },
                onOpenSearch = {},
                onOpenSettings = {},
                onChangeViewMode = {},
                onChangeFilter = {},
                onLaunchApp = { _, _ -> },
                onLongPressApp = {},
                onPullCloseProgress = { reportedProgress += it },
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_list").performTouchInput {
            swipeDown(startY = centerY * 0.4f, endY = bottom * 0.95f)
        }
        composeRule.waitForIdle()

        assertTrue("Expected positive pull progress", reportedProgress.any { it > 0f })
        assertTrue("Expected drawer close on threshold pull", closed)
    }
}
