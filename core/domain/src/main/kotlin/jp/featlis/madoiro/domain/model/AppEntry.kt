package jp.featlis.madoiro.domain.model

data class AppEntry(
    val appKey: AppKey,
    val label: String,
    val readingHint: String? = null,
    val indexBucket: String = "#",
    val isSystemApp: Boolean = false,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int? = null,
    val isHidden: Boolean = false,
    val launchCount: Int = 0,
    val lastLaunchedAtMs: Long = 0L,
) {
    init {
        require(launchCount >= 0) { "launchCount must be non-negative" }
        require(lastLaunchedAtMs >= 0L) { "lastLaunchedAtMs must be non-negative" }
        require(favoriteOrder == null || favoriteOrder >= 0) { "favoriteOrder must be non-negative" }
    }
}
