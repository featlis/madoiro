package jp.featlis.madoiro.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientStateControllerTest {

    @Test
    fun `ambient lifecycle debounce and idle timeout behave consistently`() {
        var nowMs = 1_000L
        val controller = AmbientStateController(
            idleTimeoutMs = 20_000L,
            wakeDebounceMs = 150L,
            clockMs = { nowMs },
        )

        assertFalse(controller.isAmbient)
        assertFalse(controller.isInteractionBlocked(nowMs))

        nowMs += 19_000L
        assertFalse(controller.checkIdleTimeout(allowAutoAmbient = true, hasOpenOverlay = false, nowMs = nowMs))
        controller.recordUserActivity(nowMs)

        // Overlay open blocks auto-ambient even past timeout.
        nowMs += 25_000L
        assertFalse(controller.checkIdleTimeout(allowAutoAmbient = true, hasOpenOverlay = true, nowMs = nowMs))

        // Allowed and idle past timeout -> enters ambient.
        assertTrue(controller.checkIdleTimeout(allowAutoAmbient = true, hasOpenOverlay = false, nowMs = nowMs))
        assertTrue(controller.isAmbient)
        assertTrue(controller.isInteractionBlocked(nowMs))

        // Wake clears ambient and applies 150ms touch debounce.
        nowMs += 1_000L
        controller.wake(nowMs)
        assertFalse(controller.isAmbient)
        assertTrue(controller.isInteractionBlocked(nowMs + 50L))
        assertFalse(controller.isInteractionBlocked(nowMs + 160L))

        controller.enterAmbientNow()
        assertTrue(controller.isAmbient)
    }
}
