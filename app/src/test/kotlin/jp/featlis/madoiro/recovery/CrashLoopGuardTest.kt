package jp.featlis.madoiro.recovery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLoopGuardTest {

    private class InMemoryCrashStateStore : CrashStateStore {
        private var state = CrashLoopState()

        override fun read(): CrashLoopState = state

        override fun write(state: CrashLoopState) {
            this.state = state
        }

        override fun clear() {
            state = CrashLoopState()
        }
    }

    @Test
    fun `first and second crashes within window do not enter safe mode`() {
        var now = 1_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 2_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `third crash within 15 seconds triggers safe mode`() {
        var now = 10_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 3_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 3_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertTrue(policy.recordCrash(now))

        now += 500L
        assertTrue(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `three crashes spanning more than 15 seconds do not trigger safe mode`() {
        var now = 1_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 8_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        // First crash at 1_000L is now > 15_000ms old.
        now += 8_000L // 17_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `markStable clears crash history`() {
        var now = 5_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        now += 5_500L
        policy.markStable()

        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `markPaused prevents normal backgrounding before 5s from counting as crash`() {
        var now = 2_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        repeat(4) {
            assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
            now += 1_000L
            policy.markPaused()
            now += 1_000L
        }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `ungraceful death without exception handler triggers safe mode on third occurrence`() {
        var now = 1_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        // Launch 1 dies silently before onPause / markStable
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        now += 2_000L

        // Launch 2 detects 1st ungraceful death, dies silently
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        now += 2_000L

        // Launch 3 detects 2nd ungraceful death, dies silently
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        now += 2_000L

        // Launch 4 detects 3rd ungraceful death within 15s -> enters SafeMode
        assertTrue(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `clearAll resets crash state completely`() {
        var now = 1_000L
        val store = InMemoryCrashStateStore()
        val policy = CrashLoopPolicy(store) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertTrue(policy.recordCrash(now))
        assertTrue(policy.recordLaunchAndShouldEnterSafeMode())

        policy.clearAll()

        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `clock rollback resets future crash timestamps instead of falsely triggering safe mode`() {
        var now = 50_000L
        val policy = CrashLoopPolicy(InMemoryCrashStateStore()) { now }

        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        now += 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))

        // Simulated reboot / clock rollback
        now = 1_000L
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
        assertFalse(policy.recordCrash(now))
        assertFalse(policy.recordLaunchAndShouldEnterSafeMode())
    }

    @Test
    fun `truncateUtf8ToMaxBytes caps crash log at 32KB without breaking multi-byte UTF-8 sequences`() {
        val hugeJapaneseLog = "あ".repeat(15_000) // ~45 KB > 32 KB
        val truncated = CrashLoopGuard.truncateUtf8ToMaxBytes(hugeJapaneseLog, CrashLoopGuard.MAX_LOG_BYTES)
        assertTrue("Expected <= 32768 bytes, was ${truncated.size}", truncated.size <= CrashLoopGuard.MAX_LOG_BYTES)
        val decoded = String(truncated, Charsets.UTF_8)
        assertFalse("Expected valid UTF-8 without replacement chars", decoded.contains('\uFFFD'))
        assertTrue(decoded.isNotEmpty())
    }
}
