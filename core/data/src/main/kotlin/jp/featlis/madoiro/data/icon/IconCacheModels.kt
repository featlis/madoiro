package jp.featlis.madoiro.data.icon

data class IconCacheKey(
    val packageName: String,
    val className: String,
    val userSerialNumber: Long,
    val densityDpi: Int,
    val isMonochrome: Boolean,
    val resolvedTintArgb: Int,
)

data class IconCacheMetrics(
    val hits: Long,
    val misses: Long,
    val evictions: Long,
    val usedKb: Int,
    val maxKb: Int,
    val hitRate: Float,
    val loadP50Ms: Long,
    val loadP95Ms: Long,
)
