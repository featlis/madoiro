package jp.featlis.madoiro.domain.context

import jp.featlis.madoiro.domain.model.DirectionDecisionSource
import jp.featlis.madoiro.domain.model.TrainDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class TrainDirectionResolverTest {

    @Test
    fun `near Takajo at 08-00 resolves TAKAJO_TO_BEPPU via location`() {
        val decision = TrainDirectionResolver.resolve(
            minuteOfDay = 8 * 60,
            manualDirection = null,
            currentLat = 33.2414,
            currentLon = 131.6552,
        )
        assertEquals(TrainDirection.TAKAJO_TO_BEPPU, decision.direction)
        assertEquals(DirectionDecisionSource.LOCATION_NEAR_TAKAJO, decision.source)
    }

    @Test
    fun `near Beppu at 18-00 resolves BEPPU_TO_TAKAJO via location`() {
        val decision = TrainDirectionResolver.resolve(
            minuteOfDay = 18 * 60,
            manualDirection = null,
            currentLat = 33.2795,
            currentLon = 131.5008,
        )
        assertEquals(TrainDirection.BEPPU_TO_TAKAJO, decision.direction)
        assertEquals(DirectionDecisionSource.LOCATION_NEAR_BEPPU, decision.source)
    }

    @Test
    fun `far from both or null location falls back to 16-30 time rule`() {
        val tokyoBeforeSwitch = TrainDirectionResolver.resolve(
            minuteOfDay = 16 * 60 + 29,
            manualDirection = null,
            currentLat = 35.68,
            currentLon = 139.76,
        )
        assertEquals(TrainDirection.BEPPU_TO_TAKAJO, tokyoBeforeSwitch.direction)
        assertEquals(DirectionDecisionSource.TIME_FALLBACK, tokyoBeforeSwitch.source)

        val tokyoAtSwitch = TrainDirectionResolver.resolve(
            minuteOfDay = 16 * 60 + 30,
            manualDirection = null,
            currentLat = 35.68,
            currentLon = 139.76,
        )
        assertEquals(TrainDirection.TAKAJO_TO_BEPPU, tokyoAtSwitch.direction)
        assertEquals(DirectionDecisionSource.TIME_FALLBACK, tokyoAtSwitch.source)

        val nullEarlyMorning = TrainDirectionResolver.resolve(
            minuteOfDay = 4 * 60 + 29,
            manualDirection = null,
            currentLat = null,
            currentLon = null,
        )
        assertEquals(TrainDirection.TAKAJO_TO_BEPPU, nullEarlyMorning.direction)
        assertEquals(DirectionDecisionSource.TIME_FALLBACK, nullEarlyMorning.source)

        val nullMorning = TrainDirectionResolver.resolve(
            minuteOfDay = 4 * 60 + 30,
            manualDirection = null,
            currentLat = null,
            currentLon = null,
        )
        assertEquals(TrainDirection.BEPPU_TO_TAKAJO, nullMorning.direction)
        assertEquals(DirectionDecisionSource.TIME_FALLBACK, nullMorning.source)
    }

    @Test
    fun `manual override beats location and time`() {
        val decision = TrainDirectionResolver.resolve(
            minuteOfDay = 8 * 60,
            manualDirection = TrainDirection.BEPPU_TO_TAKAJO,
            currentLat = 33.2414,
            currentLon = 131.6552,
        )
        assertEquals(TrainDirection.BEPPU_TO_TAKAJO, decision.direction)
        assertEquals(DirectionDecisionSource.MANUAL, decision.source)
    }
}
