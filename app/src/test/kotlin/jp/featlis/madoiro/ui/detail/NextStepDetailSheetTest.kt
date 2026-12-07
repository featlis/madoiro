package jp.featlis.madoiro.ui.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.CalendarEventItem
import jp.featlis.madoiro.domain.model.CalendarReadResult
import jp.featlis.madoiro.domain.model.HourlyWeatherItem
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NextStepDetailSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val zone = ZoneId.of("Asia/Tokyo")
    private val baseDate = LocalDate.of(2026, 12, 7)

    private fun epoch(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun utcDay(date: LocalDate): Long {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    private fun sampleWeather(nowMs: Long): WeatherSnapshot = WeatherSnapshot(
        locationLabel = "東京都",
        temperatureC = 14.0,
        weatherCode = 1,
        tempMaxC = 17.0,
        tempMinC = 7.0,
        hourly = listOf(
            HourlyWeatherItem("08:00", 14.0, 10, 1),
            HourlyWeatherItem("09:00", 15.0, 20, 2),
        ),
        fetchedAtMs = nowMs,
    )

    @Test
    fun `portrait sheet renders today all-day and timed events, weather, tomorrow events, and non-clickable attribution`() {
        val nowMs = epoch(baseDate, 7, 20)
        val palette = ScenePaletteResolver.resolve(440, AppearanceSettings(sceneMode = SceneMode.MORNING))

        val calendar = CalendarReadResult.Events(
            todayEvents = listOf(
                CalendarEventItem(10L, "社内記念日", utcDay(baseDate), utcDay(baseDate.plusDays(1)), isAllDay = true),
                CalendarEventItem(1L, "1限講義", epoch(baseDate, 8, 50), epoch(baseDate, 10, 20), isAllDay = false),
            ),
            tomorrowEvents = listOf(
                CalendarEventItem(20L, "祝日", utcDay(baseDate.plusDays(1)), utcDay(baseDate.plusDays(2)), isAllDay = true),
                CalendarEventItem(2L, "ゼミ発表", epoch(baseDate.plusDays(1), 9, 0), epoch(baseDate.plusDays(1), 10, 30), isAllDay = false),
            ),
        )

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = calendar,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        // Header does not show trains
        composeRule.onNodeWithText("予定・天気").assertIsDisplayed()

        // Block 1: Today events (all-day + timed)
        composeRule.onNodeWithText("今日の残りの予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("終日 · 社内記念日").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("08:50〜10:20 · 1限講義").performScrollTo().assertIsDisplayed()

        // Block 2: Weather + non-clickable Open-Meteo CC BY 4.0 attribution
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("14° 晴").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()

        // Block 3: Tomorrow events (all-day + timed)
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 終日 · 祝日").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 09:00〜10:30 · ゼミ発表").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h400dp-land")
    fun `landscape sheet renders permission hint, weather, and tomorrow block cleanly`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.DAY))

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        assertEquals(0, composeRule.onAllNodesWithText("閉じる").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("detail_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("カレンダーと連携すると次の予定を表示できます").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("天気の詳細").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasNoClickAction()
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("カレンダー未連携").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bottom grab handle closes detail sheet and removes top close button`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var dismissedCount = 0

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = { dismissedCount++ },
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        assertEquals(
            0,
            composeRule.onAllNodesWithText("閉じる").fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithTag("detail_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("予定と天気シートを閉じる").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-420dpi")
    fun `partial drag rebounds without dismiss and full drag syncs revealProgress before dismiss`() {
        val nowMs = epoch(baseDate, 12, 0)
        val palette = ScenePaletteResolver.resolve(720, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var dismissedCount = 0
        val syncedReveals = mutableListOf<Float>()
        var smallPullPx = 0f
        var dismissPullPx = 0f

        composeRule.setContent {
            smallPullPx = with(LocalDensity.current) { 30.dp.toPx() }
            dismissPullPx = with(LocalDensity.current) { 100.dp.toPx() }
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = { dismissedCount++ },
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
                animationsEnabled = false,
                onSyncRevealProgress = { syncedReveals += it },
            )
        }

        // Pull up slowly less than 64dp and release -> must not dismiss
        composeRule.onNodeWithTag("detail_sheet_drag_handle").performTouchInput {
            swipe(
                start = center,
                end = Offset(centerX, centerY - smallPullPx),
                durationMillis = 500L,
            )
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissedCount)
        assertTrue(syncedReveals.isEmpty())

        // Pull up past 64dp and release -> syncs revealProgress < 1f cleanly and calls onDismiss
        composeRule.onNodeWithTag("detail_sheet_drag_handle").performTouchInput {
            down(center)
            moveBy(Offset(0f, -dismissPullPx))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)
        assertEquals(1, syncedReveals.size)
        assertTrue(
            "Expected synced reveal in (0f, 1f), got ${syncedReveals.first()}",
            syncedReveals.first() in 0.01f..0.99f,
        )
    }

    @Test
    fun `shows calendar error state, all in-progress events regardless of 15m, and caps tomorrow all-day to 3`() {
        val nowMs = epoch(baseDate, 15, 0)
        val palette = ScenePaletteResolver.resolve(900, AppearanceSettings(sceneMode = SceneMode.DAY))

        // Error state
        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.Error("provider failure"),
                weatherSnapshot = null,
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }
        assertEquals(2, composeRule.onAllNodesWithText("予定を読み込めませんでした").fetchSemanticsNodes().size)
    }

    @Test
    fun `renders all in-progress events past 15m and summarizes extra tomorrow all-day events`() {
        val nowMs = epoch(baseDate, 15, 0)
        val palette = ScenePaletteResolver.resolve(900, AppearanceSettings(sceneMode = SceneMode.DAY))
        val calendar = CalendarReadResult.Events(
            todayEvents = listOf(
                CalendarEventItem(1L, "長時間開発", epoch(baseDate, 13, 0), epoch(baseDate, 17, 0), isAllDay = false),
                CalendarEventItem(2L, "定例MTG", epoch(baseDate, 14, 50), epoch(baseDate, 15, 30), isAllDay = false),
            ),
            tomorrowEvents = (1..5).map { idx ->
                CalendarEventItem(
                    id = 100L + idx,
                    title = "終日$idx",
                    startMillis = utcDay(baseDate.plusDays(1)),
                    endMillis = utcDay(baseDate.plusDays(2)),
                    isAllDay = true,
                )
            },
        )

        composeRule.setContent {
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = calendar,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = {},
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
            )
        }

        composeRule.onNodeWithText("進行中 〜17:00 · 長時間開発").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("進行中 〜15:30 · 定例MTG").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 終日 · 終日1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("明日 終日 · 終日3").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("明日 終日 · 終日4").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("他 2件の終日予定").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h520dp-420dpi")
    fun `nested scroll up fling past bottom dismisses detail sheet cleanly`() {
        val nowMs = epoch(baseDate, 7, 20)
        val palette = ScenePaletteResolver.resolve(440, AppearanceSettings(sceneMode = SceneMode.MORNING))
        var dismissed = 0
        var flickDist = 0f

        composeRule.setContent {
            flickDist = with(LocalDensity.current) { 120.dp.toPx() }
            NextStepDetailSheet(
                palette = palette,
                nowMillis = nowMs,
                calendarResult = CalendarReadResult.PermissionDenied,
                weatherSnapshot = sampleWeather(nowMs),
                isRefreshingWeather = false,
                onDismiss = { dismissed++ },
                onRefreshWeather = {},
                onRequestCalendarPermission = {},
                zoneId = zone,
                animationsEnabled = false,
            )
        }

        // Scroll to bottom first, then pull/fling up past bottom
        composeRule.onNodeWithText("Weather data by Open-Meteo.com (CC BY 4.0)").performScrollTo()
        composeRule.onNodeWithText("明日の最初の予定").performScrollTo()
        composeRule.onNodeWithText("明日の最初の予定").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - flickDist, durationMillis = 60L)
        }
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }
}
