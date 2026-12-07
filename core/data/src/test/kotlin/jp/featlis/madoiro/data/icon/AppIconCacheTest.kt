package jp.featlis.madoiro.data.icon

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconCacheTest {

    private fun testBitmap(width: Int = 64, height: Int = 64): Bitmap {
        // 64x64 ARGB_8888 = 16,384 bytes = 16 KB
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    }

    private fun key(
        pkg: String = "com.example.app",
        mono: Boolean = true,
        tint: Int = 0xFF336699.toInt(),
    ) = IconCacheKey(
        packageName = pkg,
        className = "$pkg.Main",
        userSerialNumber = 0L,
        densityDpi = 480,
        isMonochrome = mono,
        resolvedTintArgb = tint,
    )

    @Test
    fun `resolvedTintArgb isolates monochrome cache entries across scene and accent changes`() = runBlocking {
        val cache = AppIconCache(maxSizeKb = 128, loadDispatcher = Dispatchers.Unconfined)
        val morningKey = key(mono = true, tint = 0xFFC47A3A.toInt())
        val nightKey = key(mono = true, tint = 0xFF6B99E8.toInt())

        val loadCount = AtomicInteger(0)
        val bmpMorning = cache.getOrLoad(morningKey) {
            loadCount.incrementAndGet()
            testBitmap()
        }
        val bmpNight = cache.getOrLoad(nightKey) {
            loadCount.incrementAndGet()
            testBitmap()
        }
        // Cache hit on morningKey
        val bmpMorningHit = cache.getOrLoad(morningKey) {
            loadCount.incrementAndGet()
            testBitmap()
        }

        assertNotNull(bmpMorning)
        assertNotNull(bmpNight)
        assertEquals(bmpMorning, bmpMorningHit)
        assertEquals(2, loadCount.get())

        val metrics = cache.snapshotMetrics()
        assertEquals(1L, metrics.hits)
        assertEquals(2L, metrics.misses)
    }

    @Test
    fun `cache evicts least recently used entries past maxSizeKb and updates metrics`() = runBlocking {
        // Each 64x64 ARGB_8888 bitmap is 16 KB -> maxSizeKb=32 holds 2 bitmaps.
        val cache = AppIconCache(maxSizeKb = 32, loadDispatcher = Dispatchers.Unconfined)
        val k1 = key("com.a")
        val k2 = key("com.b")
        val k3 = key("com.c")

        cache.getOrLoad(k1) { testBitmap() }
        cache.getOrLoad(k2) { testBitmap() }
        cache.getOrLoad(k3) { testBitmap() }

        assertNull(cache.getIfCached(k1))
        assertNotNull(cache.getIfCached(k2))
        assertNotNull(cache.getIfCached(k3))

        val metrics = cache.snapshotMetrics()
        assertEquals(1L, metrics.evictions)
        assertEquals(32, metrics.usedKb)
        assertEquals(32, metrics.maxKb)
        assertEquals(2L, metrics.hits)
        assertEquals(3L, metrics.misses)
        assertEquals(0.4f, metrics.hitRate, 0.001f)
    }

    @Suppress("DEPRECATION")
    @Test
    fun `onTrimMemory trims 50 percent on LOW, 25 percent on UI_HIDDEN, and clears on CRITICAL`() = runBlocking {
        // 4 bitmaps * 16 KB = 64 KB
        val cache = AppIconCache(maxSizeKb = 64, loadDispatcher = Dispatchers.Unconfined)
        val keys = listOf(key("com.a"), key("com.b"), key("com.c"), key("com.d"))
        keys.forEach { k -> cache.getOrLoad(k) { testBitmap() } }
        assertEquals(64, cache.snapshotMetrics().usedKb)

        cache.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertTrue(cache.snapshotMetrics().usedKb <= 32)

        cache.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertTrue(cache.snapshotMetrics().usedKb <= 16)

        cache.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertEquals(0, cache.snapshotMetrics().usedKb)

        // Also verify TRIM_MEMORY_COMPLETE clears
        cache.getOrLoad(keys[0]) { testBitmap() }
        assertEquals(16, cache.snapshotMetrics().usedKb)
        cache.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        assertEquals(0, cache.snapshotMetrics().usedKb)
    }

    @Test
    fun `invalidatePackage removes all variants for package and deduplicates concurrent loads`() = runBlocking {
        var fakeClock = 100L
        val cache = AppIconCache(
            maxSizeKb = 128,
            loadDispatcher = Dispatchers.Unconfined,
            nowMs = {
                fakeClock += 5L
                fakeClock
            },
        )
        val monoKey = key("com.target", mono = true, tint = 0xFF112233.toInt())
        val colorKey = key("com.target", mono = false, tint = 0)
        val otherKey = key("com.other", mono = false, tint = 0)

        cache.getOrLoad(monoKey) { testBitmap() }
        cache.getOrLoad(colorKey) { testBitmap() }
        cache.getOrLoad(otherKey) { testBitmap() }

        cache.invalidatePackage("com.target")
        assertNull(cache.getIfCached(monoKey))
        assertNull(cache.getIfCached(colorKey))
        assertNotNull(cache.getIfCached(otherKey))

        val loaderCalls = AtomicInteger(0)
        val freshKey = key("com.concurrent")
        val results = (1..4).map {
            async {
                cache.getOrLoad(freshKey) {
                    loaderCalls.incrementAndGet()
                    testBitmap()
                }
            }
        }.awaitAll()
        assertEquals(4, results.size)
        assertEquals(1, loaderCalls.get())
        assertTrue(cache.snapshotMetrics().loadP95Ms >= cache.snapshotMetrics().loadP50Ms)
    }

    @Test
    fun `default cap is at most 8MB and evictUnusedVariants removes stale color and tint keys`() = runBlocking {
        val defaultCache = AppIconCache(loadDispatcher = Dispatchers.Unconfined)
        assertTrue(defaultCache.snapshotMetrics().maxKb <= AppIconCache.DEFAULT_MAX_CACHE_KB)
        assertEquals(8 * 1024, AppIconCache.DEFAULT_MAX_CACHE_KB)

        val cache = AppIconCache(maxSizeKb = 256, loadDispatcher = Dispatchers.Unconfined)
        val colorKey = key("com.a", mono = false, tint = 0)
        val oldTintKey = key("com.a", mono = true, tint = AppIconLoader.MONOCHROME_DARK_TINT_ARGB)
        val activeTintKey = key("com.a", mono = true, tint = AppIconLoader.MONOCHROME_LIGHT_TINT_ARGB)

        cache.getOrLoad(colorKey) { testBitmap() }
        cache.getOrLoad(oldTintKey) { testBitmap() }
        cache.getOrLoad(activeTintKey) { testBitmap() }

        cache.evictUnusedVariants(
            isMonochrome = true,
            resolvedTintArgb = AppIconLoader.MONOCHROME_LIGHT_TINT_ARGB,
        )

        assertNull(cache.getIfCached(colorKey))
        assertNull(cache.getIfCached(oldTintKey))
        assertNotNull(cache.getIfCached(activeTintKey))
    }

    @Test
    fun `cancelling one caller does not abort shared in-flight load for other waiters`() = runBlocking {
        val cache = AppIconCache(maxSizeKb = 128, loadDispatcher = Dispatchers.Default)
        val targetKey = key("com.shared")
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Bitmap?>()

        val waiter1 = launch {
            cache.getOrLoad(targetKey) {
                started.complete(Unit)
                gate.await()
            }
        }
        started.await()
        val waiter2 = async {
            cache.getOrLoad(targetKey) { testBitmap(32, 32) }
        }
        waiter1.cancel()
        val expected = testBitmap(64, 64)
        gate.complete(expected)

        val actual = waiter2.await()
        assertEquals(expected, actual)
    }

    @Test
    fun `stale load invalidated before completion is never inserted into LRU cache`() = runBlocking {
        val cache = AppIconCache(maxSizeKb = 128, loadDispatcher = Dispatchers.Default)
        val targetKey = key("com.stale")
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Bitmap?>()

        val waiter = async {
            cache.getOrLoad(targetKey) {
                started.complete(Unit)
                release.await()
            }
        }
        started.await()
        cache.invalidatePackage("com.stale")
        release.complete(testBitmap())
        waiter.await()

        assertNull(cache.getIfCached(targetKey))
    }

    @Test
    fun `negative cache suppresses failed retries within 30s and retries after expiry or invalidation`() = runBlocking {
        var now = 1_000L
        val calls = AtomicInteger(0)
        val cache = AppIconCache(
            maxSizeKb = 128,
            loadDispatcher = Dispatchers.Unconfined,
            nowMs = { now },
        )
        val targetKey = key("com.missing")

        assertNull(cache.getOrLoad(targetKey) { calls.incrementAndGet(); null })
        assertEquals(1, calls.get())

        now += 10_000L
        assertNull(cache.getOrLoad(targetKey) { calls.incrementAndGet(); testBitmap() })
        assertEquals(1, calls.get())

        now += AppIconCache.DEFAULT_NEGATIVE_CACHE_TTL_MS
        val recovered = cache.getOrLoad(targetKey) { calls.incrementAndGet(); testBitmap() }
        assertNotNull(recovered)
        assertEquals(2, calls.get())

        val secondMissing = key("com.missing2")
        assertNull(cache.getOrLoad(secondMissing) { calls.incrementAndGet(); null })
        assertEquals(3, calls.get())
        cache.invalidatePackage("com.missing2")
        assertNotNull(cache.getOrLoad(secondMissing) { calls.incrementAndGet(); testBitmap() })
        assertEquals(4, calls.get())
    }
}
