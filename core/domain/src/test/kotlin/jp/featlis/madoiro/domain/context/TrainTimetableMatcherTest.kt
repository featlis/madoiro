package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainTimetableMatcherTest {

    private fun direct(dep: String, arr: String, dest: String, id: Long = 1L): TrainSchedule = TrainSchedule(
        id = id,
        direction = TrainDirection.BEPPU_TO_TAKAJO,
        dayType = TrainDayType.WEEKDAY,
        departureMinutes = TrainTimeFormatter.parseHhMm(dep),
        arrivalMinutes = TrainTimeFormatter.parseHhMm(arr),
        destination = dest,
        requiresTransferAtOita = false,
        origin = TrainOrigin.PRESET,
        presetKey = "P:$dep",
    )

    private fun transfer(dep: String, id: Long = 100L): TrainSchedule = TrainSchedule(
        id = id,
        direction = TrainDirection.BEPPU_TO_TAKAJO,
        dayType = TrainDayType.WEEKDAY,
        departureMinutes = TrainTimeFormatter.parseHhMm(dep),
        arrivalMinutes = null,
        destination = "大分",
        requiresTransferAtOita = true,
        transferNote = "大分駅乗換",
        origin = TrainOrigin.PRESET,
        presetKey = "T:$dep",
    )

    private val morningSampleSchedules = listOf(
        direct("07:06", "07:36", "幸崎", id = 1),
        transfer("07:21", id = 2),
        direct("07:33", "07:56", "臼杵", id = 3),
        transfer("07:48", id = 4),
        transfer("07:58", id = 5),
        direct("08:52", "09:27", "佐伯", id = 6),
    )

    @Test
    fun `matches real morning direct schedules at 07-00 and 07-20`() {
        val at0700 = TrainTimetableMatcher.upcomingTrains(
            allSchedules = morningSampleSchedules,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            nowMinuteOfDay = 7 * 60,
        )
        val cand0700 = TrainTimetableMatcher.pickHomeCandidate(
            upcoming = at0700,
            nowMinuteOfDay = 7 * 60,
            transferMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
        )
        assertNotNull(cand0700)
        assertEquals(7 * 60 + 6, cand0700!!.departureMinutes)
        assertEquals(30, cand0700.arrivalMinutes!! - cand0700.departureMinutes)
        assertEquals("幸崎", cand0700.destination)

        val at0720 = TrainTimetableMatcher.upcomingTrains(
            allSchedules = morningSampleSchedules,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            nowMinuteOfDay = 7 * 60 + 20,
        )
        // Direct 07:33 is only 13m away (<= 45m), so 07:21 Oita transfer is NOT preferred over 07:33 direct
        val cand0720 = TrainTimetableMatcher.pickHomeCandidate(
            upcoming = at0720,
            nowMinuteOfDay = 7 * 60 + 20,
            transferMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
        )
        assertNotNull(cand0720)
        assertEquals(7 * 60 + 33, cand0720!!.departureMinutes)
        assertEquals(23, cand0720.arrivalMinutes!! - cand0720.departureMinutes)
        assertEquals("臼杵", cand0720.destination)
    }

    @Test
    fun `at 07-45 direct gap of 67m selects 07-48 Oita transfer in DIRECT_GAP_ONLY vs 08-52 in DETAIL_SHEET_ONLY`() {
        val now0745 = 7 * 60 + 45
        val upcoming = TrainTimetableMatcher.upcomingTrains(
            allSchedules = morningSampleSchedules,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            nowMinuteOfDay = now0745,
        )

        val gapModeCandidate = TrainTimetableMatcher.pickHomeCandidate(
            upcoming = upcoming,
            nowMinuteOfDay = now0745,
            transferMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
        )
        assertNotNull(gapModeCandidate)
        assertTrue(gapModeCandidate!!.requiresTransferAtOita)
        assertEquals(7 * 60 + 48, gapModeCandidate.departureMinutes)

        val detailOnlyCandidate = TrainTimetableMatcher.pickHomeCandidate(
            upcoming = upcoming,
            nowMinuteOfDay = now0745,
            transferMode = OitaTransferDisplayMode.DETAIL_SHEET_ONLY,
        )
        assertNotNull(detailOnlyCandidate)
        assertEquals(8 * 60 + 52, detailOnlyCandidate!!.departureMinutes)
        assertEquals(35, detailOnlyCandidate.arrivalMinutes!! - detailOnlyCandidate.departureMinutes)
        assertEquals("佐伯", detailOnlyCandidate.destination)
    }

    @Test
    fun `user-added schedule overrides preset on same minute and soft-delete hides preset`() {
        val userOverride = TrainSchedule(
            id = 200L,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            departureMinutes = TrainTimeFormatter.parseHhMm("07:33"),
            arrivalMinutes = TrainTimeFormatter.parseHhMm("07:55"),
            destination = "大分（快速）",
            trainType = "快速",
            origin = TrainOrigin.USER_ADDED,
        )
        val softDeleted0706 = morningSampleSchedules.first().copy(isDeleted = true)
        val mergedList = listOf(softDeleted0706) + morningSampleSchedules.drop(1) + userOverride

        val upcoming = TrainTimetableMatcher.upcomingTrains(
            allSchedules = mergedList,
            direction = TrainDirection.BEPPU_TO_TAKAJO,
            dayType = TrainDayType.WEEKDAY,
            nowMinuteOfDay = 7 * 60,
            directOnly = true,
            limit = 5,
        )

        // 07:06 is hidden by soft delete; 07:33 is replaced by USER_ADDED
        assertEquals(listOf(7 * 60 + 33, 8 * 60 + 52), upcoming.map { it.departureMinutes })
        assertEquals("大分（快速）", upcoming.first().destination)
        assertEquals(TrainOrigin.USER_ADDED, upcoming.first().origin)
    }
}
