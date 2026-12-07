package jp.featlis.madoiro.data.icon

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class AppIconCache(
    maxSizeKb: Int? = null,
    private val loadDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4),
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val resolvedMaxKb: Int = maxSizeKb?.coerceAtLeast(1)
        ?: minOf(
            DEFAULT_MAX_CACHE_KB,
            (Runtime.getRuntime().maxMemory() / 1024L / 16L).toInt(),
        ).coerceAtLeast(1024)

    private val hits = AtomicLong(0L)
    private val misses = AtomicLong(0L)
    private val evictions = AtomicLong(0L)
    private val inFlight = ConcurrentHashMap<IconCacheKey, CompletableDeferred<Bitmap?>>()
    private val latencyLock = Any()
    private val recentLoadLatenciesMs = ArrayDeque<Long>(LATENCY_WINDOW_SIZE)

    private val lruCache = object : LruCache<IconCacheKey, Bitmap>(resolvedMaxKb) {
        override fun sizeOf(key: IconCacheKey, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }

        override fun entryRemoved(
            evicted: Boolean,
            key: IconCacheKey,
            oldValue: Bitmap,
            newValue: Bitmap?,
        ) {
            if (evicted) {
                evictions.incrementAndGet()
            }
        }
    }

    fun getIfCached(key: IconCacheKey): Bitmap? {
        val cached = lruCache.get(key)
        if (cached != null) {
            hits.incrementAndGet()
        }
        return cached
    }

    suspend fun getOrLoad(
        key: IconCacheKey,
        loader: suspend () -> Bitmap?,
    ): Bitmap? {
        val cached = lruCache.get(key)
        if (cached != null) {
            hits.incrementAndGet()
            return cached
        }

        val createdDeferred = CompletableDeferred<Bitmap?>()
        val existingDeferred = inFlight.putIfAbsent(key, createdDeferred)
        if (existingDeferred != null) {
            return existingDeferred.await()
        }

        misses.incrementAndGet()
        return try {
            val start = nowMs()
            val loaded = withContext(loadDispatcher) {
                loader()
            }
            val elapsed = (nowMs() - start).coerceAtLeast(0L)
            recordLatency(elapsed)
            if (loaded != null) {
                lruCache.put(key, loaded)
            }
            createdDeferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            createdDeferred.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(key, createdDeferred)
        }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                lruCache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                lruCache.trimToSize((lruCache.maxSize() / 4).coerceAtLeast(0))
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                lruCache.trimToSize((lruCache.maxSize() / 2).coerceAtLeast(0))
            }
        }
    }

    fun invalidatePackage(packageName: String) {
        val keys = lruCache.snapshot().keys.filter { it.packageName == packageName }
        keys.forEach { lruCache.remove(it) }
    }

    fun evictUnusedVariants(
        isMonochrome: Boolean,
        resolvedTintArgb: Int,
    ) {
        val keys = lruCache.snapshot().keys.filter { key ->
            key.isMonochrome != isMonochrome || (isMonochrome && key.resolvedTintArgb != resolvedTintArgb)
        }
        keys.forEach { lruCache.remove(it) }
    }

    fun snapshotMetrics(): IconCacheMetrics {
        val hitCount = hits.get()
        val missCount = misses.get()
        val total = hitCount + missCount
        val hitRate = if (total == 0L) 0f else hitCount.toFloat() / total.toFloat()
        val (p50, p95) = synchronized(latencyLock) {
            if (recentLoadLatenciesMs.isEmpty()) {
                0L to 0L
            } else {
                val sorted = recentLoadLatenciesMs.sorted()
                percentile(sorted, 0.50) to percentile(sorted, 0.95)
            }
        }
        return IconCacheMetrics(
            hits = hitCount,
            misses = missCount,
            evictions = evictions.get(),
            usedKb = lruCache.size(),
            maxKb = lruCache.maxSize(),
            hitRate = hitRate,
            loadP50Ms = p50,
            loadP95Ms = p95,
        )
    }

    private fun recordLatency(elapsedMs: Long) {
        synchronized(latencyLock) {
            if (recentLoadLatenciesMs.size >= LATENCY_WINDOW_SIZE) {
                recentLoadLatenciesMs.removeFirst()
            }
            recentLoadLatenciesMs.addLast(elapsedMs)
        }
    }

    private fun percentile(sorted: List<Long>, p: Double): Long {
        if (sorted.isEmpty()) return 0L
        val index = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    companion object {
        const val DEFAULT_MAX_CACHE_KB = 8 * 1024
        private const val LATENCY_WINDOW_SIZE = 128
    }
}
